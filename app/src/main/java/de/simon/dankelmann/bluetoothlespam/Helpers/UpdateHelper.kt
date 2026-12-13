package de.simon.dankelmann.bluetoothlespam.Helpers

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val latestVersion: String,
    val releaseName: String?,
    val releaseNotes: String?,
    val apkDownloadUrl: String,
    val htmlUrl: String?
)

object UpdateHelper {
    private const val GITHUB_API_LATEST = "https://api.github.com/repos/H33CKER/Bluetooth-LE-Spam/releases/latest"
    private const val TAG = "UpdateHelper"

    fun getCurrentVersionName(context: Context): String {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "0.0.0"
        } catch (e: Exception) {
            "0.0.0"
        }
    }

    /**
     * Fetch latest release info from GitHub. Returns null on failure.
     */
    fun fetchLatestRelease(): UpdateInfo? {
        return try {
            val url = URL(GITHUB_API_LATEST)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                connectTimeout = 15000
                readTimeout = 15000
            }
            val code = conn.responseCode
            if (code != 200) {
                conn.disconnect()
                return null
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val json = JSONObject(text)
            val tagName = json.optString("tag_name", "").trim()
            val name = json.optString("name", null)
            val body = json.optString("body", null)
            val htmlUrl = json.optString("html_url", null)
            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name", "")
                    if (assetName.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", null)
                        break
                    }
                }
            }
            if (tagName.isBlank() || apkUrl.isNullOrBlank()) {
                return null
            }
            UpdateInfo(
                latestVersion = tagName,
                releaseName = name,
                releaseNotes = body,
                apkDownloadUrl = apkUrl,
                htmlUrl = htmlUrl
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val latest = normalizeVersion(latestTag)
        val current = normalizeVersion(currentVersion)
        return compareVersions(latest, current) > 0
    }

    private fun normalizeVersion(v: String): String {
        var s = v.trim()
        if (s.startsWith("v", ignoreCase = true)) s = s.substring(1)
        return s
    }

    // Returns >0 if a>b, <0 if a<b, 0 if equal (simple numeric compare of dot parts, ignores pre-release suffix for simplicity)
    private fun compareVersions(a: String, b: String): Int {
        // split off pre-release
        val aMain = a.split("-", limit = 2)[0]
        val bMain = b.split("-", limit = 2)[0]
        val aParts = aMain.split(".").map { it.toIntOrNull() ?: 0 }
        val bParts = bMain.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(aParts.size, bParts.size)
        for (i in 0 until maxLen) {
            val av = aParts.getOrElse(i) { 0 }
            val bv = bParts.getOrElse(i) { 0 }
            if (av != bv) return av - bv
        }
        // if main equal, treat pre-release as older? e.g. 1.0.10-pre.1 vs 1.0.10 -> pre is older, so current pre means latest stable could be newer? keep simple: equal mains => 0
        return 0
    }

    fun downloadApk(context: Context, url: String, onProgress: ((Int) -> Unit)? = null): File? {
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20000
                readTimeout = 60000
                instanceFollowRedirects = true
            }
            conn.connect()
            if (conn.responseCode != 200) {
                conn.disconnect()
                return null
            }
            val total = conn.contentLength
            val input = BufferedInputStream(conn.inputStream)
            val outFile = File(context.cacheDir, "update_${System.currentTimeMillis()}.apk")
            val output = FileOutputStream(outFile)
            val data = ByteArray(8192)
            var count: Int
            var downloaded = 0L
            while (input.read(data).also { count = it } != -1) {
                output.write(data, 0, count)
                downloaded += count
                if (total > 0 && onProgress != null) {
                    onProgress(((downloaded * 100) / total).toInt())
                }
            }
            output.flush()
            output.close()
            input.close()
            conn.disconnect()
            outFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun installApk(context: Context, apkFile: File) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                context.packageName + ".provider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
