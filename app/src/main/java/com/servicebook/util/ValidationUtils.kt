package com.servicebook.util

object ValidationUtils {

    const val MIN_CAR_YEAR = 1950
    const val MAX_MILEAGE_KM = 2_000_000
    const val MAX_REMINDER_TARGET_KM = 2_500_000
    const val MAX_PRICE_RUB = 10_000_000
    const val MIN_INTERVAL_KM = 500
    const val MAX_INTERVAL_KM = 250_000
    const val MIN_INTERVAL_MONTHS = 1
    const val MAX_INTERVAL_MONTHS = 120
    const val MIN_DRIVER_AGE = 14
    const val MAX_DRIVER_AGE = 105

    fun maxAllowedCarYear(): Int = java.time.LocalDate.now().year + 1

    fun isMeaningfulText(input: String): Boolean {
        val trimmed = input.trim()
        return trimmed.isNotEmpty() && trimmed.any { it.isLetterOrDigit() }
    }

    fun isValidMileage(km: Int): Boolean = km in 1..MAX_MILEAGE_KM

    fun isValidPrice(price: Int): Boolean = price in 0..MAX_PRICE_RUB

    fun isValidIntervalKm(km: Int): Boolean = km in MIN_INTERVAL_KM..MAX_INTERVAL_KM

    fun isValidIntervalMonths(months: Int): Boolean = months in MIN_INTERVAL_MONTHS..MAX_INTERVAL_MONTHS

    /**
     * Filters input to Russian & Latin letters, spaces, and hyphens.
     */
    fun filterLettersOnly(input: String): String {
        return input.filter { it.isLetter() || it == ' ' || it == '-' }
    }

    /**
     * Filters input to digits only, with optional max length.
     */
    fun filterDigitsOnly(input: String, maxLength: Int? = null): String {
        val digits = input.filter { it.isDigit() }
        return if (maxLength != null && digits.length > maxLength) {
            digits.take(maxLength)
        } else {
            digits
        }
    }

    /**
     * Formats phone input into +7 (XXX) XXX-XX-XX mask.
     */
    fun formatPhone(rawInput: String): String {
        var digits = rawInput.filter { it.isDigit() }
        if (digits.startsWith("7") || digits.startsWith("8")) {
            digits = digits.drop(1)
        }
        if (digits.length > 10) {
            digits = digits.take(10)
        }

        if (digits.isEmpty()) {
            return "+7 "
        }

        val sb = StringBuilder("+7 (")
        for (i in digits.indices) {
            sb.append(digits[i])
            if (i == 2) sb.append(") ")
            else if (i == 5) sb.append("-")
            else if (i == 7) sb.append("-")
        }
        return sb.toString()
    }

    /**
     * Extracts pure 10 digits from a formatted phone string.
     */
    fun extractPhoneDigits(formattedPhone: String): String {
        var digits = formattedPhone.filter { it.isDigit() }
        if (digits.startsWith("7") || digits.startsWith("8")) {
            digits = digits.drop(1)
        }
        return digits.take(10)
    }

    /**
     * Validates Russian phone: must have exactly 10 digits after +7.
     */
    fun isValidPhone(phone: String): Boolean {
        return extractPhoneDigits(phone).length == 10
    }

    /**
     * Formats digits into DD.MM.YYYY mask.
     */
    fun formatDateInput(rawInput: String): String {
        val digits = rawInput.filter { it.isDigit() }.take(8)
        val sb = StringBuilder()
        for (i in digits.indices) {
            sb.append(digits[i])
            if (i == 1 || i == 3) {
                if (i < digits.length - 1) {
                    sb.append(".")
                }
            }
        }
        return sb.toString()
    }

    /**
     * Validates date DD.MM.YYYY:
     * - Day 01..31
     * - Month 01..12
     * - Year 1900..2035
     */
    fun isValidDate(dateString: String): Boolean {
        val parts = dateString.split(".")
        if (parts.size != 3) return false
        val day = parts[0].toIntOrNull() ?: return false
        val month = parts[1].toIntOrNull() ?: return false
        val year = parts[2].toIntOrNull() ?: return false

        if (month !in 1..12) return false
        if (day !in 1..31) return false
        if (year !in 1900..2035) return false

        val maxDays = when (month) {
            2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
        return day <= maxDays
    }

    fun isValidDateDigits(rawDigits: String): Boolean {
        if (rawDigits.length != 8) return false
        val day = rawDigits.substring(0, 2).toIntOrNull() ?: return false
        val month = rawDigits.substring(2, 4).toIntOrNull() ?: return false
        val year = rawDigits.substring(4, 8).toIntOrNull() ?: return false
        if (month !in 1..12) return false
        if (day !in 1..31) return false
        if (year !in 1900..2035) return false
        val maxDays = when (month) {
            2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
        return day <= maxDays
    }

    fun isValidPastOrTodayDate(
        dateString: String,
        today: java.time.LocalDate = java.time.LocalDate.now(),
        minYear: Int = MIN_CAR_YEAR
    ): Boolean {
        if (!isValidDate(dateString)) return false
        return try {
            val fmt = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")
            val parsed = java.time.LocalDate.parse(dateString.trim(), fmt)
            parsed.year >= minYear && !parsed.isAfter(today)
        } catch (_: Exception) {
            false
        }
    }

    fun isValidPastOrTodayDateDigits(
        rawDigits: String,
        today: java.time.LocalDate = java.time.LocalDate.now(),
        minYear: Int = MIN_CAR_YEAR
    ): Boolean {
        if (!isValidDateDigits(rawDigits)) return false
        return isValidPastOrTodayDate(formatDigitsToDate(rawDigits), today, minYear)
    }

    fun isValidBirthDateDigits(
        rawDigits: String,
        today: java.time.LocalDate = java.time.LocalDate.now()
    ): Boolean {
        if (!isValidDateDigits(rawDigits)) return false
        return try {
            val fmt = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")
            val birth = java.time.LocalDate.parse(formatDigitsToDate(rawDigits), fmt)
            val earliest = today.minusYears(MAX_DRIVER_AGE.toLong())
            val latest = today.minusYears(MIN_DRIVER_AGE.toLong())
            !birth.isBefore(earliest) && !birth.isAfter(latest)
        } catch (_: Exception) {
            false
        }
    }

    fun formatDigitsToDate(rawDigits: String): String {
        val d = rawDigits.filter { it.isDigit() }.take(8)
        if (d.length < 8) return d
        return "${d.substring(0, 2)}.${d.substring(2, 4)}.${d.substring(4, 8)}"
    }

    /**
     * Validates name / surname: length >= 2, at least 2 letters, only letters/spaces/hyphens.
     */
    fun isValidName(name: String): Boolean {
        val trimmed = name.trim()
        return trimmed.length >= 2 &&
            trimmed.count { it.isLetter() } >= 2 &&
            trimmed.all { it.isLetter() || it == ' ' || it == '-' }
    }

    /**
     * Parses and validates a car manufacturing year (1950..currentYear+1 inclusive).
     * Returns null if empty, non-numeric, or out of range.
     */
    fun parseValidCarYear(input: String): Int? {
        val trimmed = input.trim()
        if (trimmed.isEmpty() || !trimmed.all { it.isDigit() }) return null
        val year = trimmed.toIntOrNull() ?: return null
        return if (year in MIN_CAR_YEAR..maxAllowedCarYear()) year else null
    }

    fun isValidCarYear(input: String): Boolean {
        return parseValidCarYear(input) != null
    }

    /**
     * Formats the nearest maintenance due subtitle without duplicate prepositions.
     * Supports mileage-only, date-only, relative ("Через ..."), and combined deadlines.
     */
    fun formatMaintenanceDueSubtitle(
        targetMileage: Int,
        targetDate: String,
        formattedMileage: String
    ): String {
        val mileagePart = if (targetMileage > 0 && formattedMileage.isNotBlank()) {
            "На $formattedMileage км"
        } else {
            ""
        }

        val trimmedDate = targetDate.trim()
        val datePart = if (trimmedDate.isEmpty()) {
            ""
        } else {
            val lower = trimmedDate.lowercase()
            when {
                lower.startsWith("через ") -> {
                    if (mileagePart.isNotEmpty()) "через ${trimmedDate.drop(6)}" else trimmedDate
                }
                lower.startsWith("до ") -> {
                    if (mileagePart.isNotEmpty()) "до ${trimmedDate.drop(3)}" else trimmedDate
                }
                else -> {
                    if (mileagePart.isNotEmpty()) "до $trimmedDate" else "До $trimmedDate"
                }
            }
        }

        return when {
            mileagePart.isNotEmpty() && datePart.isNotEmpty() -> "$mileagePart · $datePart"
            mileagePart.isNotEmpty() -> mileagePart
            else -> datePart
        }
    }

    /**
     * Formats a stored calendar date (dd.MM.yyyy) as a friendly relative label
     * for recent items ("Сегодня", "Вчера", "2 дня назад" .. "6 дней назад"),
     * falling back to the exact calendar date dd.MM.yyyy for 7+ days ago.
     */
    fun formatRelativeDate(
        dateStr: String,
        today: java.time.LocalDate = java.time.LocalDate.now()
    ): String {
        val trimmed = dateStr.trim()
        if (!isValidDate(trimmed)) return trimmed
        return try {
            val fmt = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")
            val parsed = java.time.LocalDate.parse(trimmed, fmt)
            val days = java.time.temporal.ChronoUnit.DAYS.between(parsed, today)
            when {
                days == 0L -> "Сегодня"
                days == 1L -> "Вчера"
                days in 2L..4L -> "$days дня назад"
                days in 5L..6L -> "$days дней назад"
                else -> trimmed
            }
        } catch (_: Exception) {
            trimmed
        }
    }

    /**
     * Returns signed days from [today] to [dateStr] (dd.MM.yyyy):
     * > 0 means in the future, 0 means today, < 0 means overdue. Null if unparseable.
     */
    fun daysUntilDate(
        dateStr: String,
        today: java.time.LocalDate = java.time.LocalDate.now()
    ): Long? {
        val trimmed = dateStr.trim()
        if (!isValidDate(trimmed)) return null
        return try {
            val fmt = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")
            val parsed = java.time.LocalDate.parse(trimmed, fmt)
            java.time.temporal.ChronoUnit.DAYS.between(today, parsed)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Formats a future/current reminder target date into a concise human-readable hint.
     */
    fun formatReminderDateHint(
        dateStr: String,
        today: java.time.LocalDate = java.time.LocalDate.now()
    ): String {
        val trimmed = dateStr.trim()
        val days = daysUntilDate(trimmed, today) ?: return if (trimmed.isNotBlank()) "до $trimmed" else ""
        return when {
            days < 0L -> "просрочено на ${-days} дн."
            days == 0L -> "сегодня"
            days == 1L -> "завтра"
            days in 2L..4L -> "через $days дня"
            days in 5L..14L -> "через $days дней"
            else -> "до $trimmed"
        }
    }
}
