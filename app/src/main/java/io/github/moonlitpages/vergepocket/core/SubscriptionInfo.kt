package io.github.moonlitpages.vergepocket.core

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * Values parsed from the optional `subscription-userinfo` response header
 * (`upload=…; download=…; total=…; expire=…`, bytes / epoch seconds). Only
 * numbers are stored; the subscription URL/token never enters this model.
 */
@Serializable
data class SubscriptionUserInfo(
    val upload: Long? = null,
    val download: Long? = null,
    val total: Long? = null,
    val expire: Long? = null,
    val updatedAt: Long = 0L,
)

object SubscriptionInfoFormat {
    fun parse(header: String?): SubscriptionUserInfo? {
        if (header.isNullOrBlank()) return null
        val values = header.split(';', ',').mapNotNull { part ->
            val index = part.indexOf('=')
            if (index <= 0) null else {
                val key = part.substring(0, index).trim().lowercase(Locale.ROOT)
                val raw = part.substring(index + 1).trim()
                key to (raw.toLongOrNull()?.takeIf { it >= 0L })
            }
        }.toMap()
        val upload = values["upload"]
        val download = values["download"]
        val total = values["total"]?.takeIf { it > 0L }
        val expire = values["expire"]?.takeIf { it > 0L }
        if (upload == null && download == null && total == null && expire == null) return null
        return SubscriptionUserInfo(
            upload = upload,
            download = download,
            total = total,
            expire = expire,
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun bytes(value: Long): String {
        val units = listOf("B", "KB", "MB", "GB", "TB")
        var amount = value.toDouble()
        var index = 0
        while (amount >= 1024.0 && index < units.lastIndex) {
            amount /= 1024.0
            index++
        }
        return if (index == 0) "$value ${units[0]}" else String.format(Locale.ROOT, "%.2f %s", amount, units[index])
    }

    fun summary(info: SubscriptionUserInfo): String {
        val parts = mutableListOf<String>()
        val upload = info.upload
        val download = info.download
        if (upload != null || download != null) {
            val used = (upload ?: 0L) + (download ?: 0L)
            val total = info.total
            parts += if (total != null) {
                "已用 ${bytes(used)} / ${bytes(total)}（剩余 ${bytes((total - used).coerceAtLeast(0L))}）"
            } else {
                "已用 ${bytes(used)}"
            }
        } else if (info.total != null) {
            parts += "总流量 ${bytes(info.total)}"
        }
        info.expire?.let { epochSeconds ->
            val date = Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault()).toLocalDate()
            parts += "到期 $date"
        }
        return parts.joinToString(" · ")
    }
}
