package de.simon.dankelmann.bluetoothlespam.Helpers

/**
 * Passive parser for Apple Continuity BLE messages.
 *
 * Apple devices advertise manufacturer-specific data under company id 0x004C (76).
 * The payload after the 2-byte company id is a sequence of TLV records:
 *   type: 1 byte | length: 1 byte | value: `length` bytes
 *
 * The "Nearby Info" message (type 0x10) carries a reverse-engineered 1-byte
 * status field (+ 1 wifi byte + auth tag bytes) that reflects coarse device
 * state such as "Home screen", "Lock screen", "Incoming call", etc.
 *
 * Parsing improvements are informed by the apple_bleee_modern research
 * (https://github.com/meeseeksmaster/apple_bleee_modern), including robust
 * TLV handling, known Continuity type labels, and detection of malformed /
 * unclassified zero-tag padding payloads.
 *
 * NOTE:
 *  - The [PHONE_STATES] mapping below is transcribed from the apple_bleee
 *    project (https://github.com/hexway/apple_bleee, GPL-3.0). Those semantics
 *    are reverse-engineered, undocumented, and may change across iOS versions.
 *  - This parser only reads fields Apple *already broadcasts in cleartext*.
 *    It performs NO deanonymization, does NOT recover phone numbers, and does
 *    NOT reverse any hashes. Unknown status bytes map to [UNKNOWN_STATE].
 *  - This file is intentionally free of Android imports so it can be unit-tested
 *    on the JVM.
 */
object AppleContinuityParser {

    /** Apple Bluetooth company identifier (little-endian "4c 00" on the wire). */
    const val APPLE_COMPANY_ID = 0x004C // 76

    /** Apple Continuity "Nearby Info" message type. */
    const val NEARBY_INFO_TYPE = 0x10

    /** Apple Continuity "Proximity Pairing" message type (AirPods/Beats). */
    const val PROXIMITY_PAIRING_TYPE = 0x07

    const val UNKNOWN_STATE = "Unknown"

    /**
     * Known Apple/Beats proximity-pairing device model codes (bytes 1-2 of the
     * 0x07 payload, big-endian as UShort). Sourced from CAPod (GPL-3.0).
     */
    val PROXIMITY_DEVICE_MODELS: Map<Int, String> = mapOf(
        0x0220 to "AirPods 1",
        0x0F20 to "AirPods 2",
        0x1320 to "AirPods 3",
        0x1920 to "AirPods 4",
        0x1B20 to "AirPods 4 (ANC)",
        0x3020 to "AirPods 5 (Wireless Charging Case)",
        0x3620 to "AirPods 5",
        0x0E20 to "AirPods Pro",
        0x1420 to "AirPods Pro 2",
        0x2420 to "AirPods Pro 2 (USB-C)",
        0x2720 to "AirPods Pro 3",
        0x0A20 to "AirPods Max",
        0x1F20 to "AirPods Max (USB-C)",
        0x2D20 to "AirPods Max 2",
        0x0320 to "Powerbeats 3",
        0x0D20 to "Powerbeats 4",
        0x0B20 to "Powerbeats Pro",
        0x1D20 to "Powerbeats Pro 2",
        0x0620 to "Beats Solo 3",
        0x0C20 to "Beats Solo Pro",
        0x2520 to "Beats Solo 4",
        0x2620 to "Beats Solo Buds",
        0x0920 to "Beats Studio 3",
        0x1120 to "Beats Studio Buds",
        0x1620 to "Beats Studio Buds+",
        0x1720 to "Beats Studio Pro",
        0x0520 to "Beats X",
        0x1020 to "Beats Flex",
        0x1220 to "Beats Fit Pro",
        0x3820 to "Beats 360",
    )

    /**
     * Known Apple Continuity/BLE advertisement type labels.
     * Names describe advertisement formats/categories, not confirmed device actions.
     * Labels informed by apple_bleee_modern / Continuity research.
     */
    val KNOWN_TYPES: Map<Int, String> = mapOf(
        0x02 to "iBeacon",
        0x03 to "AirPrint",
        0x05 to "AirDrop",
        0x06 to "HomeKit",
        0x07 to "AirPods",
        0x08 to "Siri",
        0x09 to "AirPlay",
        0x0B to "Watch",
        0x0C to "Handoff",
        0x0D to "WiFiSettings",
        0x0E to "Hotspot",
        0x0F to "WiFiJoin",
        0x10 to "Nearby",
        0x12 to "Find My",
        0x16 to "Peer-to-peer/AWDL (tentative)"
    )

    /**
     * Reverse-engineered mapping of the Nearby Info status byte -> human label.
     * Transcribed from apple_bleee `phone_states` (GPL-3.0). Lowercase hex keys
     * there are simply the two hex chars of the single status byte; here keys are
     * the byte value. Apple itself notes these are not officially documented.
     */
    val PHONE_STATES: Map<Int, String> = mapOf(
        0x01 to "Disabled",
        0x03 to "Idle",
        0x05 to "Music",
        0x07 to "Lock screen",
        0x09 to "Video",
        0x0a to "Home screen",
        0x0b to "Home screen",
        0x0d to "Driving",
        0x0e to "Incoming call",
        0x11 to "Home screen",
        0x13 to "Off",
        0x17 to "Lock screen",
        0x18 to "Off",
        0x1a to "Off",
        0x1b to "Home screen",
        0x1c to "Home screen",
        0x23 to "Off",
        0x47 to "Lock screen",
        0x4b to "Home screen",
        0x4e to "Outgoing call",
        0x57 to "Lock screen",
        0x5a to "Off",
        0x5b to "Home screen",
        0x5e to "Outgoing call",
        0x67 to "Lock screen",
        0x6b to "Home screen",
        0x6e to "Incoming call"
    )

    /** A single Apple Continuity TLV record (type, length is implicit from [value]). */
    data class Tlv(
        val tag: Int,
        val value: ByteArray
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Tlv) return false
            return tag == other.tag && value.contentEquals(other.value)
        }

        override fun hashCode(): Int = 31 * tag + value.contentHashCode()
    }

    /** Result of parsing Apple manufacturer TLV data. */
    data class TlvParseResult(
        val tlvs: List<Tlv>,
        val warning: String?
    )

    /** Summary of an Apple Continuity payload, including type labels and warnings. */
    data class ContinuitySummary(
        val typeLabels: List<String>,
        val isUnclassified: Boolean,
        val warning: String?,
        val nearby: ByteArray?,
        val proximity: ByteArray? = null
    ) {
        val typesText: String
            get() = if (typeLabels.isEmpty()) "(none)" else typeLabels.joinToString(",")

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ContinuitySummary) return false
            return typeLabels == other.typeLabels &&
                isUnclassified == other.isUnclassified &&
                warning == other.warning &&
                ((nearby == null && other.nearby == null) || (nearby != null && other.nearby != null && nearby.contentEquals(other.nearby))) &&
                ((proximity == null && other.proximity == null) || (proximity != null && other.proximity != null && proximity.contentEquals(other.proximity)))
        }

        override fun hashCode(): Int {
            var result = typeLabels.hashCode()
            result = 31 * result + isUnclassified.hashCode()
            result = 31 * result + (warning?.hashCode() ?: 0)
            result = 31 * result + (nearby?.contentHashCode() ?: 0)
            result = 31 * result + (proximity?.contentHashCode() ?: 0)
            return result
        }
    }

    /**
     * Parsed Apple Nearby Info message. [state] is a human-readable label;
     * the raw bytes are kept so callers can inspect unknown values.
     */
    data class AppleNearbyInfo(
        val rawStatus: Int,
        val rawWifiByte: Int,
        val authTag: List<Int>,
        val state: String,
        val isKnownState: Boolean,
        val isOnHomeScreen: Boolean,
        val isOnLockScreen: Boolean,
        val isScreenOff: Boolean,
        val isIncomingCall: Boolean,
        val isOutgoingCall: Boolean,
        val isCalling: Boolean,
        val isDisabled: Boolean,
        val isIdle: Boolean
    )

    /**
     * Parsed Apple Continuity "Proximity Pairing" (type 0x07) message.
     * Extracts model identification and coarse public battery/case state.
     * Based on CAPod (GPL-3.0) and public Continuity research.
     */
    data class AppleProximityInfo(
        val modelCode: Int,
        val modelName: String,
        val isKnownModel: Boolean,
        val isAirPods: Boolean,
        val isBeats: Boolean,
        val deviceFamily: String,
        val generation: String?,
        val leftBatteryPercent: Int?,
        val rightBatteryPercent: Int?,
        val caseBatteryPercent: Int?,
        val isLeftCharging: Boolean,
        val isRightCharging: Boolean,
        val isCaseCharging: Boolean,
        val lidState: String,
        val isLeftInEar: Boolean,
        val isRightInEar: Boolean,
        val colorCode: Int?
    )

    /**
     * Parse a byte-tag/byte-length/value stream, preserving repeated tags.
     *
     * Unknown TLVs are retained, and malformed/truncated data is reported rather
     * than crashing or treating untrusted bytes as valid state information.
     */
    fun parseTlvs(data: ByteArray): TlvParseResult {
        val out = mutableListOf<Tlv>()
        var position = 0
        while (position < data.size) {
            if (data.size - position < 2) {
                return TlvParseResult(out, "trailing single byte at offset $position")
            }
            val tag = data[position].toInt() and 0xFF
            val length = data[position + 1].toInt() and 0xFF
            position += 2
            if (length > data.size - position) {
                return TlvParseResult(
                    out,
                    "tag 0x%02X advertises length %d, but only %d bytes remain".format(
                        tag, length, data.size - position
                    )
                )
            }
            out.add(Tlv(tag, data.copyOfRange(position, position + length)))
            position += length
        }
        return TlvParseResult(out, null)
    }

    /**
     * Classify an Apple manufacturer payload (bytes after company id 0x004C).
     *
     * Detects suspicious zero-length 0x00 padding as unclassified payload instead
     * of treating it as valid Continuity messages. This mirrors the behavior of
     * apple_bleee_modern and avoids misclassifying malformed data.
     */
    fun classify(appleManufacturerData: ByteArray): ContinuitySummary {
        val parsed = parseTlvs(appleManufacturerData)
        var warning = parsed.warning

        val suspiciousPadding = parsed.tlvs.any { it.tag == 0x00 && it.value.isEmpty() }
        if (suspiciousPadding) {
            val paddingWarning = "unexpected zero-length 0x00 type; TLV framing may be inapplicable"
            warning = if (warning == null) paddingWarning else "$warning; $paddingWarning"
            return ContinuitySummary(
                typeLabels = listOf("Unclassified Apple payload"),
                isUnclassified = true,
                warning = warning,
                nearby = null
            )
        }

        val typeLabels = parsed.tlvs.map { tlv ->
            KNOWN_TYPES[tlv.tag] ?: "Unknown(0x%02X)".format(tlv.tag)
        }
        val nearby = parsed.tlvs.firstOrNull { it.tag == NEARBY_INFO_TYPE }?.value
        val proximity = parsed.tlvs.firstOrNull { it.tag == PROXIMITY_PAIRING_TYPE }?.value

        return ContinuitySummary(
            typeLabels = typeLabels,
            isUnclassified = false,
            warning = warning,
            nearby = nearby,
            proximity = proximity
        )
    }

    /**
     * Find a TLV message of [type] inside Apple manufacturer data
     * (the bytes after the 0x004C company id) and return its value bytes,
     * or null if not present / malformed / unclassified.
     */
    fun findMessage(data: ByteArray, type: Int): ByteArray? {
        val summary = classify(data)
        if (summary.isUnclassified) return null
        return summary.nearby.takeIf { type == NEARBY_INFO_TYPE }
            ?: parseTlvs(data).tlvs.firstOrNull { it.tag == type }?.value
    }

    /**
     * Parse the Apple "Nearby Info" (type 0x10) message from Apple manufacturer
     * data (bytes after company id 0x004C). Returns null if the message is
     * absent, too short, or the payload is unclassified/malformed.
     *
     * Layout (per apple_bleee, verified against its parser):
     *   byte 0   status (mapped via [PHONE_STATES])
     *   byte 1   wifi   (raw, reverse-engineered; not decoded here)
     *   byte 2.. authTag (typically 3 bytes; remainder passed through)
     */
    fun parseNearby(appleManufacturerData: ByteArray): AppleNearbyInfo? {
        val summary = classify(appleManufacturerData)
        if (summary.isUnclassified) return null
        val message = summary.nearby ?: return null
        if (message.size < 2) return null

        val rawStatus = message[0].toInt() and 0xFF
        val rawWifi = message[1].toInt() and 0xFF
        val authTag = message.drop(2).map { it.toInt() and 0xFF }

        val label = PHONE_STATES[rawStatus]
        val state = label ?: UNKNOWN_STATE
        val known = label != null

        val onHomeScreen = state == "Home screen"
        val onLockScreen = state == "Lock screen"
        val screenOff = state == "Off"
        val incomingCall = state == "Incoming call"
        val outgoingCall = state == "Outgoing call"

        return AppleNearbyInfo(
            rawStatus = rawStatus,
            rawWifiByte = rawWifi,
            authTag = authTag,
            state = state,
            isKnownState = known,
            isOnHomeScreen = onHomeScreen,
            isOnLockScreen = onLockScreen,
            isScreenOff = screenOff,
            isIncomingCall = incomingCall,
            isOutgoingCall = outgoingCall,
            isCalling = incomingCall || outgoingCall,
            isDisabled = state == "Disabled",
            isIdle = state == "Idle"
        )
    }

    /**
     * Convenience: parse Nearby Info from a full manufacturer-specific-data map
     * (as exposed by Android `ScanRecord.manufacturerSpecificData`, keyed by
     * company id). Returns null if Apple data or the Nearby message is absent.
     */
    fun parseNearby(manufacturerSpecificData: Map<Int, ByteArray>): AppleNearbyInfo? {
        val appleData = manufacturerSpecificData[APPLE_COMPANY_ID] ?: return null
        return parseNearby(appleData)
    }

    /**
     * Parse Apple "Proximity Pairing" (type 0x07) from Apple manufacturer data
     * (bytes after company id 0x004C). Returns null if absent/malformed.
     */
    fun parseProximityPairing(appleManufacturerData: ByteArray): AppleProximityInfo? {
        val summary = classify(appleManufacturerData)
        if (summary.isUnclassified) return null
        val message = summary.proximity ?: return null
        if (message.size < 9) return null
        if ((message[0].toInt() and 0xFF) != 0x01) return null

        val modelCode = ((message[1].toInt() and 0xFF) shl 8) or (message[2].toInt() and 0xFF)
        val modelName = PROXIMITY_DEVICE_MODELS[modelCode] ?: "Apple Device (0x%04X)".format(modelCode)
        val isAirPods = modelName.startsWith("AirPods")
        val isBeats = modelName.startsWith("Beats") || modelName.startsWith("Powerbeats")
        val deviceFamily = when {
            isAirPods -> "AirPods"
            isBeats -> "Beats"
            else -> "Apple Device"
        }
        val generation = when {
            isAirPods -> modelName.removePrefix("AirPods").trim().ifBlank { null }
            isBeats -> modelName.removePrefix("Beats ").removePrefix("Powerbeats ").trim().ifBlank { modelName }
            else -> null
        }

        val status = message[3].toInt() and 0xFF
        val podsBattery = message[4].toInt() and 0xFF
        val flagsAndCase = message[5].toInt() and 0xFF
        val lidRaw = message[6].toInt() and 0xFF
        val color = message[7].toInt() and 0xFF

        val primaryLeft = status and 0x20 != 0
        val flipped = !primaryLeft
        val isThisPodInCase = status and 0x40 != 0
        val isOnePodInCase = status and 0x10 != 0
        val areBothPodsInCase = status and 0x04 != 0

        fun nibbleToPercent(value: Int): Int? = when {
            value == 15 -> null
            value in 0..10 -> value * 10
            else -> 100
        }

        val leftNibble = if (flipped) (podsBattery shr 4) and 0x0F else podsBattery and 0x0F
        val rightNibble = if (flipped) podsBattery and 0x0F else (podsBattery shr 4) and 0x0F
        val caseNibble = flagsAndCase and 0x0F
        val flagsNibble = (flagsAndCase shr 4) and 0x0F

        val leftCharging = if (flipped) flagsNibble and 0x02 != 0 else flagsNibble and 0x01 != 0
        val rightCharging = if (flipped) flagsNibble and 0x01 != 0 else flagsNibble and 0x02 != 0
        val caseCharging = flagsNibble and 0x04 != 0

        val hasCaseContext = isThisPodInCase || isOnePodInCase || areBothPodsInCase
        val lidReliable = isThisPodInCase || areBothPodsInCase
        val lidState = when {
            !hasCaseContext -> "Not in case"
            !lidReliable -> "Unknown"
            ((lidRaw shr 3) and 0x01) == 0 -> "Open"
            else -> "Closed"
        }

        val xorFactor = primaryLeft xor isThisPodInCase
        val leftInEar = if (xorFactor) status and 0x08 != 0 else status and 0x02 != 0
        val rightInEar = if (xorFactor) status and 0x02 != 0 else status and 0x08 != 0

        return AppleProximityInfo(
            modelCode = modelCode,
            modelName = modelName,
            isKnownModel = PROXIMITY_DEVICE_MODELS.containsKey(modelCode),
            isAirPods = isAirPods,
            isBeats = isBeats,
            deviceFamily = deviceFamily,
            generation = generation,
            leftBatteryPercent = nibbleToPercent(leftNibble),
            rightBatteryPercent = nibbleToPercent(rightNibble),
            caseBatteryPercent = nibbleToPercent(caseNibble),
            isLeftCharging = leftCharging,
            isRightCharging = rightCharging,
            isCaseCharging = caseCharging,
            lidState = lidState,
            isLeftInEar = leftInEar,
            isRightInEar = rightInEar,
            colorCode = color
        )
    }

    fun parseProximityPairing(manufacturerSpecificData: Map<Int, ByteArray>): AppleProximityInfo? {
        val appleData = manufacturerSpecificData[APPLE_COMPANY_ID] ?: return null
        return parseProximityPairing(appleData)
    }
}
