package id.zoldy.kantorkeuangan.backup

import id.zoldy.kantorkeuangan.data.Budget
import id.zoldy.kantorkeuangan.data.CustomCategory
import id.zoldy.kantorkeuangan.data.RecurringTransaction
import id.zoldy.kantorkeuangan.data.Transaction
import org.json.JSONArray
import org.json.JSONObject

data class BackupData(
    val schema: Int = BackupCodec.SCHEMA,
    val exportedAt: Long,
    val transactions: List<Transaction>,
    val budgets: List<Budget>,
    val recurring: List<RecurringTransaction>,
    val customCategories: List<CustomCategory>
)

object BackupCodec {
    const val SCHEMA = 1

    fun isSafeReceiptName(name: String): Boolean =
        name.isNotBlank() &&
            name != "." &&
            name != ".." &&
            !name.contains('/') &&
            !name.contains('\\') &&
            !name.contains('\u0000')

    fun encode(data: BackupData): String {
        val root = JSONObject()
        root.put("schema", SCHEMA)
        root.put("exportedAt", data.exportedAt)

        val transactions = JSONArray()
        data.transactions.forEach { tx ->
            transactions.put(
                JSONObject()
                    .put("id", tx.id)
                    .put("type", tx.type)
                    .put("amount", tx.amount)
                    .put("category", tx.category)
                    .put("note", tx.note)
                    .put("dateEpochDay", tx.dateEpochDay)
                    .put("createdAt", tx.createdAt)
                    .put("receiptFile", tx.receiptFile ?: JSONObject.NULL)
            )
        }
        root.put("transactions", transactions)

        val budgets = JSONArray()
        data.budgets.forEach { budget ->
            budgets.put(
                JSONObject()
                    .put("category", budget.category)
                    .put("monthlyLimit", budget.monthlyLimit)
            )
        }
        root.put("budgets", budgets)

        val recurring = JSONArray()
        data.recurring.forEach { template ->
            recurring.put(
                JSONObject()
                    .put("id", template.id)
                    .put("type", template.type)
                    .put("amount", template.amount)
                    .put("category", template.category)
                    .put("note", template.note)
                    .put("dayOfMonth", template.dayOfMonth)
                    .put("lastRunMonth", template.lastRunMonth ?: JSONObject.NULL)
                    .put("active", template.active)
                    .put("createdAt", template.createdAt)
            )
        }
        root.put("recurring", recurring)

        val customCategories = JSONArray()
        data.customCategories.forEach { category ->
            customCategories.put(
                JSONObject()
                    .put("categoryKey", category.categoryKey)
                    .put("label", category.label)
                    .put("emoji", category.emoji)
                    .put("colorArgb", category.colorArgb)
                    .put("type", category.type)
                    .put("createdAt", category.createdAt)
            )
        }
        root.put("customCategories", customCategories)

        return root.toString()
    }

    fun decode(json: String): BackupData? {
        return try {
            val root = JSONObject(json)
            if (!root.has("schema") || root.getInt("schema") != SCHEMA) return null
            if (!root.has("exportedAt")) return null
            val transactions = root.requiredArray("transactions")
            val budgets = root.requiredArray("budgets")
            val recurring = root.requiredArray("recurring")
            val customCategories = root.requiredArray("customCategories")

            BackupData(
                schema = SCHEMA,
                exportedAt = root.getLong("exportedAt"),
                transactions = (0 until transactions.length()).map { i ->
                    val o = transactions.getJSONObject(i)
                    Transaction(
                        id = o.getLong("id"),
                        type = o.getInt("type"),
                        amount = o.getLong("amount"),
                        category = o.getString("category"),
                        note = o.getString("note"),
                        dateEpochDay = o.getLong("dateEpochDay"),
                        createdAt = o.getLong("createdAt"),
                        receiptFile = o.nullableString("receiptFile")
                    )
                },
                budgets = (0 until budgets.length()).map { i ->
                    val o = budgets.getJSONObject(i)
                    Budget(
                        category = o.getString("category"),
                        monthlyLimit = o.getLong("monthlyLimit")
                    )
                },
                recurring = (0 until recurring.length()).map { i ->
                    val o = recurring.getJSONObject(i)
                    RecurringTransaction(
                        id = o.getLong("id"),
                        type = o.getInt("type"),
                        amount = o.getLong("amount"),
                        category = o.getString("category"),
                        note = o.getString("note"),
                        dayOfMonth = o.getInt("dayOfMonth"),
                        lastRunMonth = o.nullableString("lastRunMonth"),
                        active = o.getBoolean("active"),
                        createdAt = o.getLong("createdAt")
                    )
                },
                customCategories = (0 until customCategories.length()).map { i ->
                    val o = customCategories.getJSONObject(i)
                    CustomCategory(
                        categoryKey = o.getString("categoryKey"),
                        label = o.getString("label"),
                        emoji = o.getString("emoji"),
                        colorArgb = o.getInt("colorArgb"),
                        type = o.getInt("type"),
                        createdAt = o.getLong("createdAt")
                    )
                }
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun JSONObject.requiredArray(key: String): JSONArray {
        require(has(key) && !isNull(key)) { "missing $key" }
        return getJSONArray(key)
    }

    private fun JSONObject.nullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else getString(key)
}
