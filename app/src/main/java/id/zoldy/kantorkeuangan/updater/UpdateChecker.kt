package id.zoldy.kantorkeuangan.updater

import java.net.HttpURLConnection
import java.net.URL

class UpdateChecker(
    private val token: String,
    private val urlFactory: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection }
) {

    fun checkLatest(): ReleaseInfo? {
        if (token.isBlank()) return null

        val connection = try {
            urlFactory(API_URL)
        } catch (e: Exception) {
            return null
        }

        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.setRequestProperty("Authorization", "Bearer $token")

            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            ReleaseParser.parse(body)
        } catch (e: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val API_URL = "https://api.github.com/repos/alphacasss/keuangan-kantor/releases/latest"
    }
}
