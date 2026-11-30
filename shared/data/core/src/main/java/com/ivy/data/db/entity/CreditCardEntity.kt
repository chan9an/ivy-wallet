package com.ivy.data.db.entity

import androidx.annotation.Keep
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ivy.base.kotlinxserilzation.KSerializerUUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * An optional credit card profile. All money fields are in the card's currency: [currency] if set,
 * otherwise the linked account's currency, otherwise the base currency.
 *
 * Every field except [name] has a default so backups written by older versions (or partial JSON) still import.
 */
@Suppress("DataClassDefaultValues")
@Keep
@Serializable
@Entity(tableName = "credit_cards")
data class CreditCardEntity(
    @SerialName("name")
    val name: String,
    /** `VISA`, `MASTERCARD`, `RUPAY`, `AMEX` or `OTHER`; unknown values are read as `OTHER`. */
    @SerialName("network")
    val network: String = "OTHER",
    /** The account whose transactions are this card's spends/payments. `null` = standalone card. */
    @SerialName("accountId")
    @Serializable(with = KSerializerUUID::class)
    val accountId: UUID? = null,
    @SerialName("currency")
    val currency: String? = null,
    @SerialName("creditLimit")
    val creditLimit: Double = 0.0,
    /** Personal "don't spend more than" cap, at most [creditLimit]. `null` = not set. */
    @SerialName("safeSpendCap")
    val safeSpendCap: Double? = null,
    /** The balance of the statement that closed on [statementEpochDay], entered manually. */
    @SerialName("statementBalance")
    val statementBalance: Double = 0.0,
    /** `LocalDate.toEpochDay()` of the statement [statementBalance] belongs to. `null` = not entered. */
    @SerialName("statementEpochDay")
    val statementEpochDay: Long? = null,
    /** 1-31; clamped to the month's length. */
    @SerialName("statementDay")
    val statementDay: Int = 1,
    /** 1-31; clamped to the month's length. */
    @SerialName("dueDay")
    val dueDay: Int = 1,
    @SerialName("remindersEnabled")
    val remindersEnabled: Boolean = true,
    @SerialName("color")
    val color: Int = 0,
    @SerialName("orderNum")
    val orderNum: Double = 0.0,
    /** Last 4 digits shown on the card face ("•• 4821"); `null` = not entered. Added in v132. */
    @SerialName("lastDigits")
    val lastDigits: String? = null,
    /** Card face in the deck: `OBSIDIAN`, `TITANIUM` or `GRAPHITE`; unknown values read as `OBSIDIAN`. v132. */
    @SerialName("face")
    @ColumnInfo(defaultValue = "'OBSIDIAN'")
    val face: String = "OBSIDIAN",
    /** Days before the due date of the first reminder (the second is on the due date). v132. */
    @SerialName("remindDaysBefore")
    @ColumnInfo(defaultValue = "3")
    val remindDaysBefore: Int = 3,
    /** Notify once per cycle when spend reaches this % of the safe cap; `null` = off. v132. */
    @SerialName("capNudgeAt")
    val capNudgeAt: Int? = null,

    @PrimaryKey
    @SerialName("id")
    @Serializable(with = KSerializerUUID::class)
    val id: UUID = UUID.randomUUID()
)
