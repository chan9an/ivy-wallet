package com.ivy.creditcards

import com.ivy.legacy.utils.format
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal fun money(value: BigDecimal, currency: String): String =
    "${value.toDouble().format(currency)} $currency".trim()

internal fun LocalDate.short(): String = format(SHORT_DATE)

private val SHORT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
