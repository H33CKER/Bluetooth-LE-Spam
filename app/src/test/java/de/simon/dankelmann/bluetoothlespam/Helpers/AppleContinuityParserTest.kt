package de.simon.dankelmann.bluetoothlespam.Helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [AppleContinuityParser]. No Android runtime required.
 *
 * Sample packets are synthetic (constructed TLV bytes), NOT captured from a
 * real device; they verify our parsing/bounds logic and our transcription of
 * apple_bleee's reverse-engineered status mapping, not real-world iOS behavior.
 */
class AppleContinuityParserTest {

    private fun bytes(vararg v: Int): ByteArray = v.map { it.toByte() }.toByteArray()

    /** Build an Apple Nearby Info TLV: type=0x10 len=5 status wifi + 3-byte authTag. */
    private fun nearbyTlv(status: Int, wifi: Int = 0x1c, tag: List<Int> = listOf(0, 0, 0)): ByteArray =
        bytes(0x10, 0x05, status, wifi, tag[0], tag[1], tag[2])

    // --- TLV parsing -------------------------------------------------------

    @Test
    fun `findMessage locates nearby type among multiple records`() {
        // e.g. Nearby(0x10) + Handoff(0x0c) records in one Apple payload
        val data = nearbyTlv(0x0b) + bytes(0x0c, 0x02, 0x01, 0x02)
        val msg = AppleContinuityParser.findMessage(data, AppleContinuityParser.NEARBY_INFO_TYPE)
        assertNotNull(msg)
        assertEquals(5, msg!!.size)
        assertEquals(0x0b, msg[0].toInt() and 0xFF)
    }

    @Test
    fun `findMessage returns null when type absent`() {
        val data = bytes(0x0c, 0x02, 0x01, 0x02)
        assertNull(AppleContinuityParser.findMessage(data, AppleContinuityParser.NEARBY_INFO_TYPE))
    }

    @Test
    fun `findMessage returns null on truncated record`() {
        val data = bytes(0x10, 0x05, 0x0b, 0x1c) // claims len=5, only 2 bytes follow
        assertNull(AppleContinuityParser.findMessage(data, AppleContinuityParser.NEARBY_INFO_TYPE))
    }

    @Test
    fun `parseNearby returns null when message too short`() {
        // type + len but len=1 (only status, no wifi byte)
        val data = bytes(0x10, 0x01, 0x0b)
        assertNull(AppleContinuityParser.parseNearby(data))
    }

    @Test
    fun `parseNearby handles signed bytes correctly`() {
        // status byte 0x67 has bit7 clear; use 0x6e (incoming call) and 0xFF unknown
        val known = AppleContinuityParser.parseNearby(nearbyTlv(0x6e))!!
        assertEquals("Incoming call", known.state)
        val unknown = AppleContinuityParser.parseNearby(nearbyTlv(0xFF))!!
        assertEquals(0xFF, unknown.rawStatus)
        assertEquals(AppleContinuityParser.UNKNOWN_STATE, unknown.state)
        assertFalse(unknown.isKnownState)
    }

    // --- status mapping (transcribed from apple_bleee) --------------------

    @Test
    fun `home screen status variants map to Home screen`() {
        for (s in listOf(0x0a, 0x0b, 0x11, 0x1b, 0x1c, 0x4b, 0x5b, 0x6b)) {
            val info = AppleContinuityParser.parseNearby(nearbyTlv(s))!!
            assertEquals("status 0x%02x".format(s), "Home screen", info.state)
            assertTrue(info.isOnHomeScreen)
        }
    }

    @Test
    fun `lock screen status variants map to Lock screen`() {
        for (s in listOf(0x07, 0x17, 0x47, 0x57, 0x67)) {
            val info = AppleContinuityParser.parseNearby(nearbyTlv(s))!!
            assertEquals("status 0x%02x".format(s), "Lock screen", info.state)
            assertTrue(info.isOnLockScreen)
            assertFalse(info.isOnHomeScreen)
        }
    }

    @Test
    fun `call statuses distinguish incoming vs outgoing`() {
        val incoming4 = AppleContinuityParser.parseNearby(nearbyTlv(0x0e))!!
        assertTrue(incoming4.isIncomingCall); assertFalse(incoming4.isOutgoingCall); assertTrue(incoming4.isCalling)

        val outgoing4 = AppleContinuityParser.parseNearby(nearbyTlv(0x4e))!!
        assertTrue(outgoing4.isOutgoingCall); assertFalse(outgoing4.isIncomingCall); assertTrue(outgoing4.isCalling)

        val outgoing5 = AppleContinuityParser.parseNearby(nearbyTlv(0x5e))!!
        assertTrue(outgoing5.isOutgoingCall); assertTrue(outgoing5.isCalling)

        val incoming6 = AppleContinuityParser.parseNearby(nearbyTlv(0x6e))!!
        assertTrue(incoming6.isIncomingCall); assertTrue(incoming6.isCalling)
    }

    @Test
    fun `off variants map to screen off`() {
        for (s in listOf(0x13, 0x18, 0x1a, 0x23, 0x5a)) {
            val info = AppleContinuityParser.parseNearby(nearbyTlv(s))!!
            assertEquals("Off", info.state)
            assertTrue(info.isScreenOff)
        }
    }

    @Test
    fun `idle disabled music video driving map correctly`() {
        assertEquals("Idle", AppleContinuityParser.parseNearby(nearbyTlv(0x03))!!.state)
        assertEquals("Disabled", AppleContinuityParser.parseNearby(nearbyTlv(0x01))!!.state)
        assertEquals("Music", AppleContinuityParser.parseNearby(nearbyTlv(0x05))!!.state)
        assertEquals("Video", AppleContinuityParser.parseNearby(nearbyTlv(0x09))!!.state)
        assertEquals("Driving", AppleContinuityParser.parseNearby(nearbyTlv(0x0d))!!.state)
    }

    @Test
    fun `unknown status byte is Unknown and not known`() {
        val info = AppleContinuityParser.parseNearby(nearbyTlv(0x7e))!!
        assertEquals(AppleContinuityParser.UNKNOWN_STATE, info.state)
        assertFalse(info.isKnownState)
        assertEquals(0x7e, info.rawStatus)
    }

    @Test
    fun `authTag and wifi byte are passed through raw`() {
        val info = AppleContinuityParser.parseNearby(nearbyTlv(0x0b, wifi = 0x1a, tag = listOf(0xaa, 0xbb, 0xcc)))!!
        assertEquals(0x1a, info.rawWifiByte)
        assertEquals(listOf(0xaa, 0xbb, 0xcc), info.authTag)
    }

    // --- map variant -------------------------------------------------------

    @Test
    fun `parseNearby from manufacturer map uses Apple company id`() {
        val apple = mapOf(AppleContinuityParser.APPLE_COMPANY_ID to nearbyTlv(0x4e))
        val info = AppleContinuityParser.parseNearby(apple)
        assertNotNull(info)
        assertEquals("Outgoing call", info!!.state)

        val nonApple = mapOf(0x0006 to nearbyTlv(0x4e))
        assertNull(AppleContinuityParser.parseNearby(nonApple))
    }

    @Test
    fun `PHONE_STATES has 27 entries`() {
        assertEquals(27, AppleContinuityParser.PHONE_STATES.size)
    }

    // --- TLV parsing / classification (apple_bleee_modern improvements) ----

    @Test
    fun `parseTlvs parses valid records and preserves repeated tags`() {
        val parsed = AppleContinuityParser.parseTlvs(bytes(0x10, 0x04, 0x01, 0x1c, 0x00, 0x00, 0x07, 0x00))
        assertNull(parsed.warning)
        assertEquals(2, parsed.tlvs.size)
        assertEquals(0x10, parsed.tlvs[0].tag)
        assertEquals(0x07, parsed.tlvs[1].tag)

        val dup = AppleContinuityParser.parseTlvs(bytes(0x07, 0x00, 0x07, 0x00))
        assertNull(dup.warning)
        assertEquals(2, dup.tlvs.size)
    }

    @Test
    fun `parseTlvs reports truncated and trailing-byte payloads`() {
        val truncated = AppleContinuityParser.parseTlvs(bytes(0x10, 0x04, 0x01))
        assertEquals(0, truncated.tlvs.size)
        assertTrue(truncated.warning!!.contains("only 1 bytes remain"))

        val trailing = AppleContinuityParser.parseTlvs(bytes(0x10))
        assertEquals(0, trailing.tlvs.size)
        assertTrue(trailing.warning!!.contains("trailing single byte"))
    }

    @Test
    fun `classify labels known continuity types`() {
        val findMy = AppleContinuityParser.classify(bytes(0x12, 0x01, 0x00))
        assertEquals(listOf("Find My"), findMy.typeLabels)
        assertFalse(findMy.isUnclassified)

        val awdl = AppleContinuityParser.classify(bytes(0x16, 0x01, 0x00))
        assertEquals(1, awdl.typeLabels.size)
        assertTrue(awdl.typeLabels[0].contains("tentative"))
    }

    @Test
    fun `classify marks repeated zero-length tags as unclassified`() {
        val summary = AppleContinuityParser.classify(bytes(0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
        assertTrue(summary.isUnclassified)
        assertEquals(listOf("Unclassified Apple payload"), summary.typeLabels)
        assertTrue(summary.warning!!.contains("framing may be inapplicable"))
        assertNull(summary.nearby)
    }

    @Test
    fun `parseNearby rejects unclassified zero-padding payload`() {
        val payload = bytes(0x10, 0x04, 0x0b, 0x1c, 0x00, 0x00, 0x00, 0x00)
        val info = AppleContinuityParser.parseNearby(payload)
        assertNull(info)
    }

    @Test
    fun `classify preserves nearby bytes for valid payload`() {
        val summary = AppleContinuityParser.classify(nearbyTlv(0x0b, wifi = 0x1c))
        assertFalse(summary.isUnclassified)
        assertTrue(summary.typeLabels.contains("Nearby"))
        val nearby = requireNotNull(summary.nearby)
        assertEquals(0x0b, nearby[0].toInt() and 0xFF)
        assertEquals(0x1c, nearby[1].toInt() and 0xFF)
    }
}
