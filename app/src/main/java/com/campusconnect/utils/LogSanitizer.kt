package com.campusconnect.utils

object LogSanitizer {
    private val SENSITIVE_KEY_REGEX = Regex(
        "(?i)(password|passwd|pwd|secret|token|cookie|set-cookie|authorization|sessionid|jsessionid|auth)"
    )
    private val SENSITIVE_PARAM_REGEX = Regex(
        "(?i)([?&](?:password|passwd|pwd|secret|token|auth|session)=)([^&\\s]+)"
    )

    fun sanitizeText(input: String): String {
        return input.replace(SENSITIVE_PARAM_REGEX, "$1[REDACTED]")
    }

    fun sanitizeMetadata(metadata: Map<String, String>): Map<String, String> {
        return metadata.entries.associate { (key, value) ->
            if (SENSITIVE_KEY_REGEX.containsMatchIn(key)) {
                key to "[REDACTED]"
            } else {
                key to sanitizeText(value)
            }
        }
    }
}
