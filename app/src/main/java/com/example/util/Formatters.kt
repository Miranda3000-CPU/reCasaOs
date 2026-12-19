package com.example.util

import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UrlValidationResult {
    data class Valid(
        val normalizedUrl: String,
        val isHttps: Boolean,
        val host: String
    ) : UrlValidationResult

    data class Invalid(val message: String) : UrlValidationResult
}

object Formatters {

    fun normalizeAndValidateUrl(rawInput: String): UrlValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Invalid("Informe o endereço do servidor (ex.: http://192.168.1.6).")
        }

        // Remove fragmentos de SPA (ex.: http://192.168.1.6/#/login -> http://192.168.1.6)
        val withoutFragment = trimmed.substringBefore("#").substringBefore("?").trim()
        if (withoutFragment.isEmpty()) {
            return UrlValidationResult.Invalid("Endereço de servidor inválido.")
        }

        // Se o usuário digitou apenas IP/domínio (ex.: 192.168.1.6), assume http://
        val withScheme = when {
            withoutFragment.startsWith("http://", ignoreCase = true) ||
                withoutFragment.startsWith("https://", ignoreCase = true) -> withoutFragment
            withoutFragment.contains("://") -> {
                return UrlValidationResult.Invalid("Use apenas protocolos http:// ou https://.")
            }
            else -> "http://$withoutFragment"
        }

        return try {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val host = uri.host
            if (scheme != "http" && scheme != "https") {
                return UrlValidationResult.Invalid("Use apenas protocolos http:// ou https://.")
            }
            if (host.isNullOrBlank()) {
                return UrlValidationResult.Invalid("Endereço de host inválido. Verifique o IP ou domínio.")
            }
            if (uri.port != -1 && uri.port !in 1..65535) {
                return UrlValidationResult.Invalid("Porta inválida. Use um valor entre 1 e 65535.")
            }
            val portSuffix = if (uri.port != -1) ":${uri.port}" else ""
            val cleanBase = "$scheme://$host$portSuffix/"
            UrlValidationResult.Valid(
                normalizedUrl = cleanBase,
                isHttps = scheme == "https",
                host = host
            )
        } catch (_: Exception) {
            UrlValidationResult.Invalid("Formato de URL inválido. Ex.: http://192.168.1.6")
        }
    }

    fun isPrivateLanHost(baseUrl: String): Boolean {
        return try {
            val host = URI(baseUrl).host?.lowercase(Locale.ROOT) ?: return false
            if (host == "localhost" || host == "127.0.0.1" || host.endsWith(".local")) return true
            val parts = host.split(".")
            if (parts.size != 4) return false
            val octets = parts.map { it.toIntOrNull() ?: return false }
            val a = octets[0]
            val b = octets[1]
            a == 10 ||
                (a == 192 && b == 168) ||
                (a == 172 && b in 16..31)
        } catch (_: Exception) {
            false
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var index = 0
        while (value >= 1024.0 && index < units.lastIndex) {
            value /= 1024.0
            index++
        }
        val localePt = Locale.forLanguageTag("pt-BR")
        return if (index <= 1) {
            String.format(localePt, "%.0f %s", value, units[index])
        } else {
            String.format(localePt, "%.1f %s", value, units[index])
        }
    }

    fun formatPercent(value: Double): String {
        val localePt = Locale.forLanguageTag("pt-BR")
        return String.format(localePt, "%.1f%%", value.coerceIn(0.0, 100.0))
    }

    fun formatClockTime(millis: Long): String {
        val formatter = SimpleDateFormat("HH:mm:ss", Locale.forLanguageTag("pt-BR"))
        return formatter.format(Date(millis))
    }

    fun displayHost(baseUrl: String): String {
        return baseUrl
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')
    }
}
