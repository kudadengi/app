package pro.kudadengi.app

/**
 * Категоризация операции по мерчанту/тексту. Работает ЛОКАЛЬНО на телефоне —
 * на сервер уходит только итоговая категория, без мерчанта и текста (гибрид-модель).
 * Правила расширяемые; дособираются на реальных уведомлениях.
 */
object Categorizer {
    private val RULES: List<Pair<String, Regex>> = listOf(
        "Продукты" to Regex("пятёроч|пятероч|магнит|перекрёст|перекрест|лента|ашан|дикси|вкусвилл|окей|продукт|супермаркет|гипермаркет|spar|верный|красн[ыо]й ?яр", RegexOption.IGNORE_CASE),
        "Кафе и доставка" to Regex("кофе|coffee|кафе|ресторан|\\bбар\\b|столов|пицц|суши|ролл|бургер|burger|kfc|макдо|вкусно|delivery|деливери|яндекс ?еда|самокат|шаурм|додо|starbucks|шоколадниц|кулинар", RegexOption.IGNORE_CASE),
        "Транспорт" to Regex("такси|taxi|uber|ситимобил|метро|метрополит|троллейб|трамва|автобус|\\bржд\\b|аэрофлот|победа|\\bs7\\b|бензин|\\bазс\\b|заправ|топлив|лукойл|газпромнефт|роснефт|shell|каршеринг|делимобиль|яндекс ?драйв", RegexOption.IGNORE_CASE),
        "Маркетплейсы" to Regex("ozon|озон|wildberries|вайлдберр|\\bwb\\b|aliexpress|али ?экспресс|яндекс ?маркет|мегамаркет|детский ?мир|\\bdns\\b|\\bднс\\b|мвидео|эльдорадо|leroy|леруа", RegexOption.IGNORE_CASE),
        "Подписки" to Regex("подписк|subscription|netflix|spotify|\\bivi\\b|okko|кинопоиск|youtube|premium|apple\\.com|itunes|яндекс ?плюс|icloud|boosty|patreon|\\bvpn\\b", RegexOption.IGNORE_CASE),
        "Аптеки и здоровье" to Regex("аптек|pharmacy|здоров|ригла|36[.,]6|горздрав|клиник|стоматол|инвитро|гемотест", RegexOption.IGNORE_CASE),
        "Связь и интернет" to Regex("\\bмтс\\b|билайн|мегафон|\\btele ?2\\b|ростелеком|\\bсвязь\\b|интернет|мобильн|дом\\.ру|yota", RegexOption.IGNORE_CASE),
        "Переводы" to Regex("перевод|\\bp2p\\b|\\bc2c\\b|\\bсбп\\b|\\bsbp\\b|по номеру телефона", RegexOption.IGNORE_CASE),
    )

    fun categorize(op: Op): String {
        val hay = listOfNotNull(op.merchant, op.rawText).joinToString(" ")
        for ((cat, re) in RULES) if (re.containsMatchIn(hay)) return cat
        return "Прочее"
    }
}
