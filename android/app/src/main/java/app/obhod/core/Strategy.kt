package app.obhod.core

/**
 * A DPI-bypass strategy = the command-line arguments passed to the local ByeDPI
 * (ciadpi) SOCKS5 proxy. Presets mirror the ones commonly shipped with zapret /
 * ByeByeDPI. The user may also supply a fully custom argument string.
 */
data class Strategy(
    val id: String,
    val title: String,
    val description: String,
    val args: List<String>,
) {
    companion object {
        val PRESETS: List<Strategy> = listOf(
            Strategy(
                id = "auto",
                title = "Авто",
                description = "Подбирает обход при обнаружении блокировки. Хороший старт.",
                args = listOf("-Ku", "--auto=torst", "-An", "-d", "1", "-An", "-s", "1+s", "-r", "1+s"),
            ),
            Strategy(
                id = "split_tlsrec",
                title = "Split + TLSRec",
                description = "Разрез запроса и ClientHello по SNI. Часто работает на YouTube.",
                args = listOf("-Ku", "-s", "1+s", "-r", "1+s"),
            ),
            Strategy(
                id = "disorder",
                title = "Disorder",
                description = "Отправка частей в обратном порядке. Discord, голосовые.",
                args = listOf("-Ku", "-d", "1+s", "-r", "1+s"),
            ),
            Strategy(
                id = "fake",
                title = "Fake TTL",
                description = "Подставной пакет с малым TTL перед запросом.",
                args = listOf("-Ku", "-f", "-1", "-t", "8", "-r", "1+s"),
            ),
            Strategy(
                id = "oob",
                title = "OOB",
                description = "Разрез с отправкой части как OOB-данных.",
                args = listOf("-Ku", "-o", "1+s", "-r", "1+s"),
            ),
        )

        const val CUSTOM_ID = "custom"

        fun byId(id: String): Strategy? = PRESETS.firstOrNull { it.id == id }
    }
}
