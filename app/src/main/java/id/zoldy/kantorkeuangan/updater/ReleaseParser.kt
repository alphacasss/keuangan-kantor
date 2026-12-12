package id.zoldy.kantorkeuangan.updater

import org.json.JSONObject

object ReleaseParser {
    private val APK_ASSET = Regex("^Keuangan-Kantor-v.*\\.apk$")

    fun parse(json: String): ReleaseInfo? {
        return try {
            val root = JSONObject(json)
            val tag = root.optString("tag_name", "").trim()
            val code = Version.parseVersionCode(tag)
            if (code <= 0) return null

            val assets = root.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (APK_ASSET.matches(name)) {
                    // URL API menerima Authorization Bearer lalu redirect ke CDN;
                    // browser_download_url mengembalikan 404 untuk repo private dengan PAT.
                    val url = asset.optString("url", "").trim()
                        .ifEmpty { asset.optString("browser_download_url", "").trim() }
                    if (url.isNotEmpty()) {
                        apkUrl = url
                        break
                    }
                }
            }
            val url = apkUrl ?: return null
            if (url.isEmpty()) return null

            ReleaseInfo(
                tagName = tag,
                versionCode = code,
                apkUrl = url,
                releaseUrl = root.optString("html_url", "").trim(),
                notes = root.optString("body", "").trim()
            )
        } catch (e: Exception) {
            null
        }
    }
}
