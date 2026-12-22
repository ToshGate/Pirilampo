package pt.pirilampo.app.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.math.BigDecimal
import java.time.LocalDate

/** Request bodies built from the forms, kept here so tests use exactly what the app sends. */
object Bodies {
    /** type: asset or liabilities. role: defaultAsset, sharedAsset, savingAsset, ccAsset, cashWalletAsset. */
    fun account(
        isNew: Boolean,
        name: String,
        type: String,
        role: String,
        liabilityType: String,
        opening: BigDecimal?,
        openingDate: String?,
        paymentDay: Int?,
        iban: String,
        notes: String,
        active: Boolean,
    ): JsonObject = buildJsonObject {
        put("name", name.trim())
        put("type", type)
        put("active", active)
        if (type == "asset") put("account_role", role)
        if (type == "liabilities") {
            put("liability_type", liabilityType)
            if (isNew) {
                // "debit": I owe this debt myself.
                put("liability_direction", "debit"); put("interest", "0"); put("interest_period", "monthly")
            }
        }
        if (opening != null) {
            put("opening_balance", Money.toApi(opening))
            put("opening_balance_date", openingDate ?: LocalDate.now().toString())
        }
        if (type == "asset" && role == "ccAsset") {
            put("credit_card_type", "monthlyFull")
            put("monthly_payment_date", LocalDate.now().withDayOfMonth((paymentDay ?: 1).coerceIn(1, 28)).toString())
        }
        put("iban", iban.trim())
        put("notes", notes)
        put("include_net_worth", true)
    }

    fun bill(name: String, min: BigDecimal, max: BigDecimal, date: LocalDate, frequency: String, isNew: Boolean): JsonObject = buildJsonObject {
        put("name", name.trim())
        put("amount_min", Money.toApi(min)); put("amount_max", Money.toApi(max))
        put("date", date.toString()); put("repeat_freq", frequency); put("active", true)
        if (isNew) put("skip", 0)
    }

    /** currencyCode: the account's currency (Firefly requires one for new piggy banks). */
    fun piggyBank(name: String, target: BigDecimal, accountId: String, currencyCode: String): JsonObject = buildJsonObject {
        put("name", name.trim()); put("target_amount", Money.toApi(target)); put("start_date", LocalDate.now().toString())
        put("transaction_currency_code", currencyCode); put("currency_code", currencyCode)
        // The spec names it "id", the 6.7 server validates "account_id": send both.
        putJsonArray("accounts") { add(buildJsonObject { put("account_id", accountId); put("id", accountId); put("current_amount", "0") }) }
    }
}
