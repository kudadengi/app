package pro.kudadengi.app

import org.json.JSONObject

/** Одна пойманная операция. Сумма — знаковые копейки: расход < 0. */
data class Op(
    val bankPkg: String,
    val bank: String,
    val amountKopecks: Long,
    val direction: String,   // "debit" | "credit"
    val merchant: String?,
    val ts: Long,            // epoch millis
    val rawText: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("bankPkg", bankPkg)
        put("bank", bank)
        put("amount", amountKopecks)
        put("direction", direction)
        put("merchant", merchant ?: JSONObject.NULL)
        put("ts", ts)
        put("rawText", rawText)
    }

    companion object {
        fun fromJson(o: JSONObject) = Op(
            bankPkg = o.getString("bankPkg"),
            bank = o.getString("bank"),
            amountKopecks = o.getLong("amount"),
            direction = o.getString("direction"),
            merchant = if (o.isNull("merchant")) null else o.optString("merchant"),
            ts = o.getLong("ts"),
            rawText = o.optString("rawText", "")
        )
    }
}

/** Инсайт месяца для ретеншн-лупа «нашли N ₽»: потенциальная экономия + на чём. */
data class Insight(val foundKopecks: Long, val topCategory: String, val topKopecks: Long, val subsKopecks: Long)
