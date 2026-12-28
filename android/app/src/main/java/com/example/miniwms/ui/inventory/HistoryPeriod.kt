// 履歴の日付を日本時間で受け取り、APIに渡すUTCの時刻に変換する。
package com.example.miniwms.ui.inventory

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

internal val warehouseTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Tokyo")

internal data class HistoryDate(val year: Int, val month: Int, val day: Int) {
    fun display(): String = String.format(Locale.ROOT, "%04d/%02d/%02d", year, month, day)

    fun midnight(): Calendar = GregorianCalendar(warehouseTimeZone).apply {
        clear()
        set(year, month - 1, day, 0, 0, 0)
    }
}

internal data class HistoryPeriod(val start: HistoryDate?, val end: HistoryDate?) {
    val isValid: Boolean
        get() = start == null || end == null || !start.midnight().after(end.midnight())

    fun fromUtc(): String? = start?.midnight()?.toApiTime()

    // APIのtoは含まない。終了日を一日分含めるため、その翌日0時を渡す。
    fun toUtcExclusive(): String? = end?.midnight()?.apply { add(Calendar.DAY_OF_MONTH, 1) }?.toApiTime()
}

private fun Calendar.toApiTime(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT)
    .apply { timeZone = TimeZone.getTimeZone("UTC") }
    .format(time)

internal fun historyTimestampInJapan(timestamp: String): String {
    val instant = runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT).parse(timestamp)
    }.getOrNull() ?: return timestamp

    return SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.ROOT)
        .apply { timeZone = warehouseTimeZone }
        .format(instant)
}
