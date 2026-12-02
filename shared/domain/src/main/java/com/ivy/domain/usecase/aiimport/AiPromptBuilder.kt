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

    /**
     * @param customInstructions the user's own extra instructions (see the prompt customizer); appended
     * after the rules and examples. Blank = nothing is added.
     */
    fun build(context: AiImportContext, customInstructions: String = ""): String = buildString {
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
        val cardIds = context.creditCards.map { it.id }.toSet()
        appendLine("## My accounts (use these exact names; bank, UPI, cash)")
        appendNames(context.accounts.filter { it.id !in cardIds }.map { it.label() })
        appendLine()
        appendLine(
            "## My credit cards (they are accounts too: when I paid with a card, " +
                "set \"account\" to the card's exact name)"
        )
        appendNames(context.creditCards.map { it.label() })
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
        customInstructions.trim().takeIf { it.isNotEmpty() }?.let {
            appendLine("## My extra instructions (follow them, but never change the JSON format above)")
            appendLine(it)
            appendLine()
        }
        append("My description of the day:")
    }

    private fun AiImportRef.label(): String = detail?.let { "${name.quoted()} ($it)" } ?: name.quoted()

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
        val thirdPerson = listOf("Riley", "Casey").first { it != knownPerson && it != newPerson }
        val date = context.now.toLocalDate()

        return """
            {
              "version": 1,
              "transactions": [
                {"type": "expense", "account": ${account.quoted()}, "amount": 12.5, "category": ${category.quoted()}, "title": "Lunch", "note": null, "dateTime": "${date}T13:00"},
                {"type": "income", "account": ${account.quoted()}, "amount": 2000, "category": null, "title": "Salary", "note": null, "dateTime": null},
                {"type": "transfer", "account": ${account.quoted()}, "toAccount": ${otherAccount.quoted()}, "amount": 100, "category": null, "title": "Top up", "note": null, "dateTime": null},
                {"type": "split", "account": ${account.quoted()}, "amount": 900, "category": ${category.quoted()}, "title": "Dinner", "note": null, "dateTime": null, "splits": [{"person": ${knownPerson.quoted()}, "amount": 300}, {"person": ${newPerson.quoted()}, "amount": 300}]},
                {"type": "split", "account": ${account.quoted()}, "amount": 1000, "category": ${category.quoted()}, "title": "Movie tickets", "note": null, "dateTime": null, "splits": [{"person": ${newPerson.quoted()}, "amount": 500}, {"person": ${thirdPerson.quoted()}, "amount": 500}]},
                {"type": "borrowed", "account": ${account.quoted()}, "amount": 60, "category": ${category.quoted()}, "title": "Taxi", "note": null, "dateTime": null, "person": ${knownPerson.quoted()}},
                {"type": "repayment", "account": ${account.quoted()}, "amount": 400, "title": "Paid me back", "note": null, "dateTime": null, "person": ${knownPerson.quoted()}}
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
            - "type": "expense" | "income" | "transfer" | "split" | "borrowed" | "repayment"
            - "account": exact name from my accounts (the account involved)
            - "toAccount": only for "transfer": exact name of the destination account
            - "amount": positive number, e.g. 12.5 (no currency symbols, no thousands separators)
            - "category": exact name from my categories, or null if none fits (omit it for "repayment")
            - "title": short title, or null
            - "note": extra details, or null. NEVER put names of people or how a bill was shared into "note" or "title" instead of "splits"/"person".
            - "dateTime": local time "yyyy-MM-ddTHH:mm" resolved from the Now above (e.g. "yesterday evening"), or null if I gave no time
            - "splits": only for "split": [{"person": "Name", "amount": 400}, ...]
            - "person": only for "borrowed" and "repayment": the other person

            ## Types
            - expense: I spent money from "account" only for myself.
            - income: money came into "account" (salary, gift, refund). If someone pays me back money I lent them, use "repayment" instead.
            - transfer: I moved money from "account" to "toAccount".
            - split: I paid for ONE OR MORE OTHER PEOPLE. "amount" is the full amount I paid from "account". "splits" lists ONLY my friends' shares (never me). My own share is the remainder, so the shares must add up to at most "amount".
            - borrowed: someone else paid for something of mine. "amount" is what they paid, "person" is who. "account" is the account I'd normally have paid from (it is NOT charged).
            - repayment: settling up. Either a person paid me back money I lent them, or I paid back money I owed them. "person" is who, "account" is the account the money arrived in or left from, "amount" is how much. The app works out the direction from what is owed. Do not use income/expense/transfer for this.

            ## Splitting rules (very important)
            - Whenever I paid on behalf of 1 or more other people, ALWAYS use "split" and put every person's exact name and share into "splits". This applies even if the person is not in my list of people, even if there is only one person, and even if my own share is 0. Never describe it in "note" or "title" and never log it as a plain "expense".
            - A group including me ("dinner for me, A and B, 900 total, split equally"): amount 900, splits A 300 and B 300. I am one of the equal shares, so my 300 is left over.
            - Only friends, none for me ("I paid 1000 for A and B", "paid for A and B, 500 each"): amount 1000, splits A 500 and B 500. My own share is 0, that's fine.
            - Different shares ("A owes 200, B owes 350, I paid 800"): amount 800, splits A 200 and B 350.
            - Money someone else paid for me is "borrowed", and money coming back to me or going back to them is "repayment".

            ## Names
            - Use account and category names exactly as listed. If nothing matches, write the name I used and the app will let me fix it.
            - For people, reuse the spelling from the list above when it's the same person. For new people use a clean first name (capitalized, no titles or nicknames like "bro").
            - Don't invent transactions. If something doesn't fit these types, leave it out.
        """.trimIndent()
    }
}
