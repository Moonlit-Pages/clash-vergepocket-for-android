package io.github.moonlitpages.vergepocket.region

/** Result written by the tiny app_process system-locale helper. */
data class SystemLocaleResult(
    val before: String = "",
    val after: String = "",
    val error: String = "",
) {
    val ok: Boolean get() = error.isBlank() && after.isNotBlank()

    fun applied(tags: String): Boolean = ok && after.equals(tags, ignoreCase = true)

    companion object {
        fun parse(text: String): SystemLocaleResult {
            var before = ""
            var after = ""
            var error = ""
            text.lineSequence().forEach { line ->
                when {
                    line.startsWith("before=") -> before = line.removePrefix("before=").trim()
                    line.startsWith("after=") -> after = line.removePrefix("after=").trim()
                    line.startsWith("error=") -> error = line.removePrefix("error=").trim()
                    line.startsWith("cause=") && error.isNotBlank() ->
                        error = "$error; ${line.removePrefix("cause=").trim()}"
                }
            }
            return SystemLocaleResult(before, after, error)
        }
    }
}
