package id.zoldy.kantorkeuangan.updater

object Version {
    private val TAG_REGEX = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)$")

    fun parseVersionCode(tag: String): Int {
        val match = TAG_REGEX.find(tag.trim()) ?: return -1
        val major = match.groupValues[1].toIntOrNull() ?: return -1
        val minor = match.groupValues[2].toIntOrNull() ?: return -1
        val patch = match.groupValues[3].toIntOrNull() ?: return -1
        return major * 10000 + minor * 100 + patch
    }

    fun isNewer(latest: Int, current: Int): Boolean = latest > current && latest > 0
}
