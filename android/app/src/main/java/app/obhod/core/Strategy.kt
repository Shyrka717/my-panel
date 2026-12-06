package app.obhod.core

/**
 * A DPI-bypass strategy = the command-line arguments passed to the local ByeDPI
 * (ciadpi) SOCKS5 proxy. Presets mirror the ones commonly shipped with zapret /
 * ByeByeDPI. The user may also supply a fully custom argument string.
 *
 * Position syntax `offset[+flags]`: `+s` = SNI start, `+sm` = SNI middle,
 * `+se` = SNI end. Splitting in the MIDDLE of the SNI (`+sm`) hides the host
 * name from the DPI; `+s` alone points at the SNI start and is far less
 * reliable. QUIC (UDP/443) is blocked at the tunnel, so YouTube is forced onto
 * TCP where these TCP-desync strategies actually apply.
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
                title = "Авто (рекомендуется)",
                description = "Сам перебирает способы обхода при RST/ошибке TLS и " +
                    "запоминает рабочий для каждого сайта (включая видео-серверы " +
                    "googlevideo). Начни с него.",
                // Gentle methods first: byedpi caches the winning group per IP,
                // so page hosts (ytimg, m.youtube) settle on a non-corrupting
                // split and never reach the fakes. Only hosts that RST every
                // gentle method (googlevideo) fall through to the fakes. OOB /
                // disOOB / random-CH are left out of auto: they can corrupt the
                // in-country Google cache nodes that sit only a few hops away.
                args = listOf(
                    "--auto=torst,ssl", "-s1+sm", "-r1+sm",
                    "--auto=torst,ssl", "-d1+sm", "-r1+sm",
                    "--auto=torst,ssl", "-s1+sm", "-d1+sm", "-r1+sm",
                    "--auto=torst,ssl", "-f-1", "-t5", "-r1+sm",
                    "--auto=torst,ssl", "-f-1", "-t3", "-r1+sm",
                    "--auto=torst,ssl", "-f-1", "-t8",
                ),
            ),
            Strategy(
                id = "split_sni",
                title = "Split SNI",
                description = "Разрез ClientHello в середине SNI + TLS-record. Частый рабочий для YouTube.",
                args = listOf("-s1+sm", "-r1+sm"),
            ),
            Strategy(
                id = "disorder",
                title = "Disorder SNI",
                description = "Части в обратном порядке по середине SNI. Discord, голосовые.",
                args = listOf("-d1+sm", "-r1+sm"),
            ),
            Strategy(
                id = "fake",
                title = "Fake + Split",
                description = "Подставной пакет (TTL 3) + разрез SNI.",
                args = listOf("-f-1", "-t3", "-s1+sm"),
            ),
            Strategy(
                id = "video",
                title = "Видео (googlevideo)",
                description = "Сильный способ под видео-серверы: fake со случайным " +
                    "ClientHello + disorder по SNI + TLS-record.",
                args = listOf("-f-1", "-t3", "-Q", "rand", "-d1+sm", "-r1+sm"),
            ),
            Strategy(
                id = "fake_ttl",
                title = "Fake TTL 8",
                description = "Только подставной пакет с TTL 8 (без привязки к SNI).",
                args = listOf("-f-1", "-t8"),
            ),
        )

        const val CUSTOM_ID = "custom"
        const val DEFAULT_ID = "auto"

        fun byId(id: String): Strategy? = PRESETS.firstOrNull { it.id == id }
    }
}
