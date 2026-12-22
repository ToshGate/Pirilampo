package pt.pirilampo.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// Firefly III API v1 (JSON:API). Only the fields the app uses; amounts are strings as the API sends them.

@Serializable
data class Item<T>(val id: String, val attributes: T)

@Serializable
data class One<T>(val data: Item<T>)

@Serializable
data class Many<T>(val data: List<Item<T>> = emptyList(), val meta: Meta? = null)

@Serializable
data class Meta(val pagination: Pagination? = null)

@Serializable
data class Pagination(val total: Int = 0, val count: Int = 0, val per_page: Int = 0, val current_page: Int = 1, val total_pages: Int = 1)

/** One page of results plus whether more pages exist. */
data class Page<T>(val items: List<Item<T>>, val page: Int, val totalPages: Int) {
    val hasMore: Boolean get() = page < totalPages
}

@Serializable
data class SumEntry(val currency_code: String = "", val currency_symbol: String = "", val currency_decimal_places: Int = 2, val sum: String = "0")

@Serializable
data class Account(
    val name: String = "",
    val type: String = "",
    val active: Boolean = true,
    val account_role: String? = null,
    val currency_code: String = "EUR",
    val currency_symbol: String = "€",
    val currency_decimal_places: Int = 2,
    val current_balance: String = "0",
    val current_balance_date: String? = null,
    val opening_balance: String? = null,
    val opening_balance_date: String? = null,
    val virtual_balance: String? = null,
    val iban: String? = null,
    val account_number: String? = null,
    val notes: String? = null,
    val include_net_worth: Boolean = true,
    val monthly_payment_date: String? = null,
    val credit_card_type: String? = null,
    val liability_type: String? = null,
    val liability_direction: String? = null,
    val interest: String? = null,
    val interest_period: String? = null,
    val last_activity: String? = null,
)

@Serializable
data class TransactionGroup(val group_title: String? = null, val transactions: List<Split> = emptyList())

@Serializable
data class Split(
    val transaction_journal_id: String = "",
    val type: String = "withdrawal",
    val date: String = "",
    val amount: String = "0",
    val currency_code: String = "EUR",
    val currency_symbol: String = "€",
    val currency_decimal_places: Int = 2,
    val foreign_amount: String? = null,
    val foreign_currency_code: String? = null,
    val foreign_currency_symbol: String? = null,
    val description: String = "",
    val source_id: String? = null,
    val source_name: String? = null,
    val source_type: String? = null,
    val destination_id: String? = null,
    val destination_name: String? = null,
    val destination_type: String? = null,
    val budget_id: String? = null,
    val budget_name: String? = null,
    val category_id: String? = null,
    val category_name: String? = null,
    val bill_id: String? = null,
    val bill_name: String? = null,
    val subscription_id: String? = null,
    val subscription_name: String? = null,
    val tags: List<String>? = null,
    val notes: String? = null,
    val reconciled: Boolean = false,
    val has_attachments: Boolean = false,
) {
    val billOrSubscriptionId: String? get() = subscription_id ?: bill_id
    val billOrSubscriptionName: String? get() = subscription_name ?: bill_name
}

@Serializable
data class Category(
    val name: String = "",
    val notes: String? = null,
    val spent: List<SumEntry>? = null,
    val earned: List<SumEntry>? = null,
)

@Serializable
data class Tag(val tag: String = "", val description: String? = null, val date: String? = null)

@Serializable
data class Budget(
    val name: String = "",
    val active: Boolean = true,
    val notes: String? = null,
    val order: Int? = null,
    val auto_budget_type: String? = null,
    val auto_budget_amount: String? = null,
    val auto_budget_period: String? = null,
    val currency_symbol: String? = null,
    val spent: List<SumEntry>? = null,
)

@Serializable
data class BudgetLimit(
    val start: String = "",
    val end: String = "",
    val budget_id: String = "",
    val amount: String = "0",
    val currency_code: String = "EUR",
    val currency_symbol: String = "€",
    val currency_decimal_places: Int = 2,
    val spent: List<SumEntry>? = null,
)

@Serializable
data class Bill(
    val name: String = "",
    val amount_min: String = "0",
    val amount_max: String = "0",
    val currency_code: String = "EUR",
    val currency_symbol: String = "€",
    val currency_decimal_places: Int = 2,
    val date: String = "",
    val end_date: String? = null,
    val repeat_freq: String = "monthly",
    val skip: Int = 0,
    val active: Boolean = true,
    val notes: String? = null,
    val paid_dates: List<JsonObject>? = null,
    val pay_dates: List<String>? = null,
    val next_expected_match: String? = null,
)

@Serializable
data class PiggyAccount(val account_id: String? = null, val id: String? = null, val name: String? = null, val current_amount: String? = null) {
    val accountId: String? get() = account_id ?: id
}

@Serializable
data class PiggyBank(
    val name: String = "",
    val percentage: String? = null,
    val target_amount: String? = null,
    val current_amount: String? = null,
    val left_to_save: String? = null,
    val save_per_month: String? = null,
    val start_date: String? = null,
    val target_date: String? = null,
    val currency_code: String = "EUR",
    val currency_symbol: String = "€",
    val currency_decimal_places: Int = 2,
    val accounts: List<PiggyAccount>? = null,
    val active: Boolean = true,
    val notes: String? = null,
)

@Serializable
data class SummaryEntry(
    val key: String = "",
    val title: String = "",
    val monetary_value: String = "0",
    val currency_code: String = "",
    val currency_symbol: String = "",
    val currency_decimal_places: Int = 2,
    val value_parsed: String = "",
    val sub_title: String = "",
)

@Serializable
data class InsightEntry(
    val id: String? = null,
    val name: String = "",
    val difference: String = "0",
    val difference_float: Double = 0.0,
    val currency_code: String = "",
)

@Serializable
data class AutocompleteAccount(
    val id: String,
    val name: String,
    val type: String = "",
    val currency_symbol: String? = null,
)

@Serializable
data class AboutUser(val email: String = "")

@Serializable
data class About(val version: String = "", val api_version: String = "", val os: String? = null, val php_version: String? = null)

@Serializable
data class AboutResponse(val data: About)
