package com.ivy.data.model

import com.ivy.data.model.sync.UniqueId
import java.util.UUID

/** Id of a row in the `credit_cards` table. */
@JvmInline
value class CreditCardId(override val value: UUID) : UniqueId
