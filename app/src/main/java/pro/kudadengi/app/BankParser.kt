package pro.kudadengi.app

/**
 * Определяет банк по имени пакета и вытаскивает сумму/направление/мерчанта из текста push.
 * Форматы уведомлений у банков разные и меняются — паттерны здесь расширяемые,
 * реальные шаблоны дособираются на живых уведомлениях (как это делает Zenmoney).
 */
object BankParser {

    // packageName приложения банка -> человекочитаемое имя
    val BANKS = mapOf(
        "ru.sberbankmobile" to "Сбер",
        "ru.sberbank.android" to "Сбер",
        "com.idamob.tinkoff.android" to "Т-Банк",
        "ru.vtb24.mobilebanking.android" to "ВТБ",
        "ru.alfabank.mobile.android" to "Альфа-Банк",
        "ru.alfabank.oavdo.amc" to "Альфа-Банк",
        "ru.raiffeisennews" to "Райффайзен",
        "ru.gazprombank.android.mobilebank.app" to "Газпромбанк",
        "com.openbank" to "Открытие",
        "ru.ozon.app.android" to "Озон Банк",
        "ru.yandex.bank" to "Яндекс Банк",
        "com.yandex.bank" to "Яндекс Банк"
    )

    // Сумма: "1 234,56 ₽", "1234 руб", "999.99 р". Разделитель тысяч — любой пробел, включая
    // неразрывный ( ) и узкий ( ): банки шлют именно их, а Java \s их НЕ ловит.
    private val SP = "\\u0020\\u00A0\\u202F"
    private val AMOUNT = Regex(
        "(\\d{1,3}(?:[$SP]\\d{3})*|\\d+)(?:[.,](\\d{1,2}))?[$SP]*(?:₽|руб|р\\.|rub)",
        RegexOption.IGNORE_CASE
    )
    private val CREDIT_WORDS = Regex("""зачисл|пополн|возврат|поступил|вам перевод""", RegexOption.IGNORE_CASE)
    private val DEBIT_WORDS = Regex("""списан|оплат|покупк|снятие|перевод|плата|у вас купили""", RegexOption.IGNORE_CASE)
    private val MERCHANT = Regex("""(?:в|на|у)\s+([A-ZА-ЯЁ][\wА-Яа-яёЁ.&\-\s]{2,28}[\wА-Яа-яёЁ.])""")

    fun isBank(pkg: String) = BANKS.containsKey(pkg)
    fun bankName(pkg: String) = BANKS[pkg] ?: pkg

    fun parse(pkg: String, title: String?, text: String?, ts: Long): Op? {
        val full = listOfNotNull(title, text).joinToString(". ").trim()
        if (full.isEmpty()) return null
        val kop = extractKopecks(full) ?: return null
        val credit = CREDIT_WORDS.containsMatchIn(full)
        val debit = DEBIT_WORDS.containsMatchIn(full)
        val direction = if (credit && !debit) "credit" else "debit" // по умолчанию — трата
        val signed = if (direction == "debit") -kop else kop
        return Op(
            bankPkg = pkg,
            bank = bankName(pkg),
            amountKopecks = signed,
            direction = direction,
            merchant = extractMerchant(full),
            ts = ts,
            rawText = full.take(300)
        )
    }

    private fun extractKopecks(s: String): Long? {
        val m = AMOUNT.find(s) ?: return null
        val whole = m.groupValues[1].replace(Regex("[\\s\\u00A0\\u202F]"), "").toLongOrNull() ?: return null
        val fracStr = m.groupValues[2]
        val kopFrac = when (fracStr.length) {
            0 -> 0L
            1 -> fracStr.toLong() * 10
            else -> fracStr.take(2).toLong()
        }
        return whole * 100 + kopFrac
    }

    private fun extractMerchant(s: String): String? =
        MERCHANT.find(s)?.groupValues?.get(1)?.trim()?.takeIf { it.length in 3..30 }
}
