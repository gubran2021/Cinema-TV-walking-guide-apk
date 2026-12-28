package com.example.util

import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException

/**
 * Formats network and API errors into clean, user-friendly Arabic messages without
 * exposing raw hostnames, URLs, IP addresses, or low-level socket details.
 */
object NetworkErrorFormatter {

    const val OFFLINE_MESSAGE = "لا يوجد اتصال بالإنترنت، يرجى التحقق من الشبكة وإعادة المحاولة"
    const val TIMEOUT_MESSAGE = "انتهت مهلة الاتصال، يرجى المحاولة مرة أخرى"
    const val SSL_MESSAGE = "تعذر إنشاء اتصال آمن بالخادم، يرجى المحاولة لاحقاً"

    private val HOST_OR_URL_REGEX = Regex(
        """(https?://\S+|www\.\S+|\b\d{1,3}(?:\.\d{1,3}){3}\b|\b[a-z0-9-]+(?:\.[a-z0-9-]+){1,}\b)""",
        RegexOption.IGNORE_CASE
    )

    private val NETWORK_KEYWORDS = listOf(
        "unable to resolve host",
        "no address associated with hostname",
        "unknownhostexception",
        "unknown host",
        "failed to connect",
        "network is unreachable",
        "connection refused",
        "connection reset",
        "connection aborted",
        "software caused connection abort",
        "broken pipe",
        "eai_nodata",
        "econnrefused",
        "enetunreach",
        "ehostunreach",
        "etimedout",
        "socketexception",
        "connectexception",
        "no route to host"
    )

    fun format(error: Throwable?, fallback: String): String {
        if (error == null) return fallback
        if (isOfflineError(error)) return OFFLINE_MESSAGE
        if (error is SocketTimeoutException || hasCause(error) { it is SocketTimeoutException }) {
            return TIMEOUT_MESSAGE
        }
        if (error is SSLException || hasCause(error) { it is SSLException }) {
            return SSL_MESSAGE
        }
        return sanitizeMessage(error.localizedMessage ?: error.message, fallback)
    }

    fun sanitizeMessage(rawMessage: String?, fallback: String): String {
        val text = rawMessage?.trim().orEmpty()
        if (text.isEmpty()) return fallback
        val lower = text.lowercase(Locale.ROOT)
        if (NETWORK_KEYWORDS.any { lower.contains(it) }) {
            return OFFLINE_MESSAGE
        }
        if (lower.contains("timeout") || lower.contains("timed out")) {
            return TIMEOUT_MESSAGE
        }
        if (lower.contains("app check") || lower.contains("unauthenticated") ||
            lower.contains("permission denied") || Regex("""\b403\b""").containsMatchIn(lower)
        ) {
            return "تعذر التحقق من خدمة الذكاء الاصطناعي (App Check)"
        }
        if (lower.contains("quota") || lower.contains("rate limit") ||
            lower.contains("resource_exhausted") || lower.contains("resource exhausted") ||
            Regex("""\b429\b""").containsMatchIn(lower)
        ) {
            return "تم بلوغ حد الاستخدام المؤقت للذكاء الاصطناعي، يرجى المحاولة بعد قليل"
        }
        if (lower.contains("javax.") || lower.contains("java.net.") ||
            lower.contains("okhttp") || lower.contains("hostname") ||
            HOST_OR_URL_REGEX.containsMatchIn(text)
        ) {
            return fallback
        }
        return text
    }

    private fun isOfflineError(error: Throwable): Boolean {
        if (hasCause(error) {
                it is UnknownHostException ||
                    it is ConnectException ||
                    it is NoRouteToHostException ||
                    it is SocketException
            }
        ) {
            return true
        }
        val lower = (error.message ?: error.localizedMessage).orEmpty().lowercase(Locale.ROOT)
        return NETWORK_KEYWORDS.any { lower.contains(it) }
    }

    private fun hasCause(error: Throwable, predicate: (Throwable) -> Boolean): Boolean {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 6) {
            if (predicate(current)) return true
            current = current.cause
            depth++
        }
        return false
    }
}
