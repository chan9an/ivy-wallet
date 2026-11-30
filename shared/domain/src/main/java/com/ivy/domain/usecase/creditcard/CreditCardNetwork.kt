package com.ivy.domain.usecase.creditcard

enum class CreditCardNetwork(val displayName: String) {
    VISA("Visa"),
    MASTERCARD("Mastercard"),
    RUPAY("RuPay"),
    AMEX("Amex"),
    OTHER("Other");

    companion object {
        /** Unknown or missing codes (e.g. from a newer backup) fall back to [OTHER]. */
        fun fromCode(code: String?): CreditCardNetwork =
            entries.firstOrNull { it.name.equals(code?.trim(), ignoreCase = true) } ?: OTHER
    }
}
