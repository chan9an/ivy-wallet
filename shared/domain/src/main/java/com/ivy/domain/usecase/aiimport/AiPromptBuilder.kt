package com.ivy.domain.usecase.aiimport

import kotlinx.serialization.json.JsonPrimitive
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * Builds the "copy this into ChatGPT/Gemini" prompt from live [AiImportContext] data,
 * so the AI always sees the user's current accounts, categories and known people.
 * The output contract is what [AiImportParser] accepts.
 */
class AiPromptBuilder @Inject constructor() {

    fun build(context: AiImportContext): String = buildString {
        appendLine(
            "You convert my informal description of my day's money activity into JSON " +
                "for my personal finance app."
        )
        appendLine()
        appendLine("## Context")
        appendLine("- Now: ${context.now.format(DATE_TIME)} (timezone ${context.zone.id})")
        if (context.baseCurrency.isNotBlank()) {
            appendLine("- Base currency: ${context.baseCurrency}")
        }
        appendLine("- Amounts are in the currency of the account used. Never convert currencies.")
        appendLine()
        appendLine("## My accounts (use these exact names)")
        appendNames(context.accounts.map { ref ->
            ref.detail?.let { "${ref.name.quoted()} ($it)" } ?: ref.name.quoted()
        })
        appendLine()
        appendLine("## My categories (use these exact names)")
        appendNames(context.categories.map { it.name.quoted() })
        appendLine()
        appendLine("## People I already track (reuse this exact spelling)")
        appendNames(context.people.map { it.quoted() })
        appendLine()
        appendLine(RULES)
        appendLine()
        appendLine("## Example (format only, do NOT copy these entries)")
        appendLine("```json")
        appendLine(example(context))
        appendLine("```")
        appendLine()
        append("My description of the day:")
    }

    private fun StringBuilder.appendNames(names: List<String>) {
        if (names.isEmpty()) {
            appendLine("(none)")
        } else {
            names.forEach { appendLine("- $it") }
        }
    }

    private fun example(context: AiImportContext): String {
        val account = context.accounts.getOrNull(0)?.name ?: "Cash"
        val otherAccount = context.accounts.getOrNull(1)?.name ?: "Bank"
        val category = context.categories.getOrNull(0)?.name ?: "Food"
        val knownPerson = context.people.getOrNull(0) ?: "Alex"
        val newPerson = if (knownPerson == "Jordan") "Sam" else "Jordan"
        val date = context.now.toLocalDate()

        return """
            {
              "version": 1,
              "transactions": [
                {"type": "expense", "account": ${account.quoted()}, "amount": 12.5, "category": ${category.quoted()}, "title": "Lunch", "note": null, "dateTime": "${date}T13:00"},
                {"type": "income", "account": ${account.quoted()}, "amount": 2000, "category": null, "title": "Salary", "note": null, "dateTime": null},
                {"type": "transfer", "account": ${account.quoted()}, "toAccount": ${otherAccount.quoted()}, "amount": 100, "category": null, "title": "Top up", "note": null, "dateTime": null},
                {"type": "split", "account": ${account.quoted()}, "amount": 1000, "category": ${category.quoted()}, "title": "Dinner", "note": null, "dateTime": null, "splits": [{"person": ${knownPerson.quoted()}, "amount": 300}, {"person": ${newPerson.quoted()}, "amount": 300}]},
                {"type": "borrowed", "account": ${account.quoted()}, "amount": 60, "category": ${category.quoted()}, "title": "Taxi", "note": null, "dateTime": null, "person": ${knownPerson.quoted()}}
              ]
            }
        """.trimIndent()
    }

    /** JSON-quoting also neutralizes names containing quotes or line breaks. */
    private fun String.quoted(): String = JsonPrimitive(this).toString()

    private companion object {
        val DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

        val RULES = """
            ## Output rules
            Reply with ONE JSON object inside a ```json code block and nothing else.
            Shape: {"version": 1, "transactions": [ ... ]}. Every transaction has these keys:
            - "type": "expense" | "income" | "transfer" | "split" | "borrowed"
            - "account": exact name from my accounts (the account involved)
            - "toAccount": only for "transfer": exact name of the destination account
            - "amount": positive number, e.g. 12.5 (no currency symbols, no thousands separators)
            - "category": exact name from my categories, or null if none fits
            - "title": short title, or null
            - "note": extra details, or null
            - "dateTime": local time "yyyy-MM-ddTHH:mm" resolved from the Now above (e.g. "yesterday evening"), or null if I gave no time
            - "splits": only for "split": [{"person": "Name", "amount": 400}, ...]
            - "person": only for "borrowed": who paid

            ## Types
            - expense: I spent money from "account".
            - income: money came into "account".
            - transfer: I moved money from "account" to "toAccount".
            - split: I paid the WHOLE bill from "account" for myself and friends. "amount" is the full amount I paid. "splits" lists ONLY my friends' shares (never me). My own share is the remainder, so the shares must add up to at most "amount".
            - borrowed: a friend paid for something of mine. "amount" is what they paid, "person" is who. "account" is the account I'd normally have paid from (it is NOT charged).

            ## Names
            - Use account and category names exactly as listed. If nothing matches, write the name I used and the app will let me fix it.
            - For people, reuse the spelling from the list above when it's the same person. For new people use a clean first name (capitalized, no titles or nicknames like "bro").
            - Don't invent transactions. If something doesn't fit these types, leave it out.
        """.trimIndent()
    }
}
