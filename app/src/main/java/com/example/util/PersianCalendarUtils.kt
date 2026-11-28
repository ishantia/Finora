package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class JalaliDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) {
    fun toYearMonthKey(): String = String.format(Locale.US, "%04d-%02d", year, month)

    fun formatFull(): String {
        val monthName = PersianCalendarUtils.monthName(month)
        return "${PersianCalendarUtils.toPersianDigits(day.toString())} $monthName ${PersianCalendarUtils.toPersianDigits(year.toString())}"
    }

    fun formatShort(): String {
        val monthName = PersianCalendarUtils.monthName(month)
        return "${PersianCalendarUtils.toPersianDigits(day.toString())} $monthName"
    }

    fun formatNumeric(): String {
        return PersianCalendarUtils.toPersianDigits(
            String.format(Locale.US, "%04d/%02d/%02d", year, month, day)
        )
    }
}

object PersianCalendarUtils {

    private val MONTH_NAMES = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun monthName(month: Int): String = MONTH_NAMES.getOrElse(month - 1) { MONTH_NAMES[0] }

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(PERSIAN_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0' + (ch - '۰')))
                in '٠'..'٩' -> sb.append(('0' + (ch - '٠')))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatAmount(amount: Long, currencySymbol: String = "", includeSign: Boolean = false): String {
        val symbols = DecimalFormatSymbols(Locale.US).apply { groupingSeparator = ',' }
        val formatter = DecimalFormat("#,###", symbols)
        val formattedAbs = toPersianDigits(formatter.format(abs(amount)))
        val prefix = when {
            amount < 0 -> "−"
            includeSign && amount > 0 -> "+"
            else -> ""
        }
        return if (currencySymbol.isNotBlank()) {
            "$prefix$formattedAbs $currencySymbol"
        } else {
            "$prefix$formattedAbs"
        }
    }

    fun formatCompactAmount(amount: Long): String {
        val absVal = abs(amount)
        val sign = if (amount < 0) "−" else ""
        return when {
            absVal >= 1_000_000_000L -> {
                val v = absVal / 1_000_000_000.0
                "$sign${toPersianDigits(String.format(Locale.US, "%.1f", v))} میلیارد"
            }
            absVal >= 1_000_000L -> {
                val v = absVal / 1_000_000.0
                val text = if (v % 1.0 == 0.0) String.format(Locale.US, "%.0f", v) else String.format(Locale.US, "%.1f", v)
                "$sign${toPersianDigits(text)} میلیون"
            }
            absVal >= 1_000L -> {
                val v = absVal / 1_000.0
                "$sign${toPersianDigits(String.format(Locale.US, "%.0f", v))} هزار"
            }
            else -> "$sign${toPersianDigits(absVal.toString())}"
        }
    }

    fun currentJalaliDate(nowMillis: Long = System.currentTimeMillis()): JalaliDate {
        return epochMillisToJalali(nowMillis)
    }

    fun currentYearMonthKey(nowMillis: Long = System.currentTimeMillis()): String {
        return currentJalaliDate(nowMillis).toYearMonthKey()
    }

    fun epochMillisToJalali(epochMillis: Long): JalaliDate {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val gy = cal.get(Calendar.YEAR)
        val gm = cal.get(Calendar.MONTH) + 1
        val gd = cal.get(Calendar.DAY_OF_MONTH)
        return gregorianToJalali(gy, gm, gd)
    }

    fun jalaliToEpochMillis(year: Int, month: Int, day: Int): Long {
        val (gy, gm, gd) = jalaliToGregorian(year, month, day)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, gy)
            set(Calendar.MONTH, gm - 1)
            set(Calendar.DAY_OF_MONTH, gd)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun formatYearMonthTitle(yearMonth: String): String {
        val parts = yearMonth.split("-")
        if (parts.size != 2) return toPersianDigits(yearMonth)
        val year = parts[0].toIntOrNull() ?: return toPersianDigits(yearMonth)
        val month = parts[1].toIntOrNull() ?: return toPersianDigits(yearMonth)
        return "${monthName(month)} ${toPersianDigits(year.toString())}"
    }

    fun formatYearMonthShort(yearMonth: String): String {
        val parts = yearMonth.split("-")
        if (parts.size != 2) return toPersianDigits(yearMonth)
        val month = parts[1].toIntOrNull() ?: return toPersianDigits(yearMonth)
        return monthName(month)
    }

    fun shiftYearMonth(yearMonth: String, deltaMonths: Int): String {
        val parts = yearMonth.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: currentJalaliDate().year
        val month = parts.getOrNull(1)?.toIntOrNull() ?: currentJalaliDate().month
        val total = (year * 12 + (month - 1)) + deltaMonths
        val newYear = total / 12
        val newMonth = (total % 12) + 1
        return String.format(Locale.US, "%04d-%02d", newYear, newMonth)
    }

    fun lastNMonths(endYearMonth: String, count: Int): List<String> {
        return ((count - 1) downTo 0).map { offset ->
            shiftYearMonth(endYearMonth, -offset)
        }
    }

    fun daysInJalaliMonth(year: Int, month: Int): Int {
        return when {
            month <= 6 -> 31
            month <= 11 -> 30
            else -> if (isJalaliLeapYear(year)) 30 else 29
        }
    }

    fun isJalaliLeapYear(year: Int): Boolean {
        val mod = ((year - (if (year > 0) 474 else 473)) % 2820 + 2820) % 2820 + 474
        return (((mod + 38) * 682) % 2816) < 682
    }

    fun relativeDayHeader(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val target = epochMillisToJalali(epochMillis)
        val today = epochMillisToJalali(nowMillis)
        val yesterday = epochMillisToJalali(nowMillis - 24L * 60L * 60L * 1000L)
        return when (target) {
            today -> "امروز • ${target.formatShort()}"
            yesterday -> "دیروز • ${target.formatShort()}"
            else -> target.formatFull()
        }
    }

    // Kazimierz M. Borkowski / JDF standard Gregorian <-> Jalali algorithm
    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jyIn: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jy = jyIn + 1595
        var days = -355668 + (365 * jy) + ((jy / 33) * 8) + (((jy % 33) + 3) / 4) + jd +
            if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val isLeap = (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
        val salA = intArrayOf(0, 31, if (isLeap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 1
        while (gm <= 12 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }
}
