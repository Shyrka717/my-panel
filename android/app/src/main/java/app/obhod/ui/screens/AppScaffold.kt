package app.obhod.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import app.obhod.core.Logger
import app.obhod.core.Strategy
import app.obhod.data.AppSettings
import app.obhod.security.Integrity

private enum class Tab(val label: String) { HOME("Главная"), STRATEGY("Стратегии"), SETTINGS("Настройки") }

@Composable
fun AppScaffold(
    running: Boolean,
    settings: AppSettings,
    deviceId: String,
    status: String,
    proxyAlive: Boolean,
    proxyExit: Int?,
    stats: LongArray,
    onToggle: () -> Unit,
    onStrategy: (String) -> Unit,
    onCustomArgs: (String) -> Unit,
    onLicense: (String) -> Unit,
    onIpv6: (Boolean) -> Unit,
    onStartOnBoot: (Boolean) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = {
                            Text(
                                when (t) { Tab.HOME -> "⏻"; Tab.STRATEGY -> "☰"; Tab.SETTINGS -> "⚙" },
                                fontSize = 18.sp
                            )
                        },
                        label = { Text(t.label) },
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                Tab.HOME -> HomeScreen(running, settings, status, proxyAlive, proxyExit, stats, onToggle)
                Tab.STRATEGY -> StrategyScreen(settings, onStrategy, onCustomArgs)
                Tab.SETTINGS -> SettingsScreen(settings, deviceId, onLicense, onIpv6, onStartOnBoot)
            }
        }
    }
}

@Composable
private fun HomeScreen(
    running: Boolean,
    settings: AppSettings,
    status: String,
    proxyAlive: Boolean,
    proxyExit: Int?,
    stats: LongArray,
    onToggle: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(8.dp))
        Text("ОБХОД", fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 6.sp)
        Spacer(Modifier.weight(1f))

        val scale by animateFloatAsState(if (running) 1f else 0.96f, label = "scale")
        val ring by animateColorAsState(
            if (running) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
            label = "ring",
        )
        Box(
            Modifier
                .size(220.dp)
                .scale(scale)
                .border(3.dp, ring, CircleShape)
                .padding(10.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("⏻", fontSize = 72.sp, color = ring)
                Text(if (running) "Подключено" else "Отключено", fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(20.dp))
        AssistChip(
            onClick = {},
            label = {
                val name = Strategy.byId(settings.strategyId)?.title
                    ?: if (settings.strategyId == Strategy.CUSTOM_ID) "Своя команда" else settings.strategyId
                Text("Стратегия: $name")
            },
        )
        if (running) {
            Spacer(Modifier.height(12.dp))
            DiagCard(status, proxyAlive, proxyExit, stats)
        }
        Spacer(Modifier.weight(1f))
        Text(
            "Локальный туннель. Трафик не покидает устройство и не идёт ни на какой сервер.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun fmtBytes(b: Long): String = when {
    b >= 1_048_576 -> "%.1f МБ".format(b / 1_048_576.0)
    b >= 1024 -> "%.1f КБ".format(b / 1024.0)
    else -> "$b Б"
}

@Composable
private fun DiagCard(status: String, proxyAlive: Boolean, proxyExit: Int?, stats: LongArray) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Диагностика", fontWeight = FontWeight.SemiBold)
            Text("Статус: $status", style = MaterialTheme.typography.bodySmall)
            val proxy = when {
                proxyExit != null -> "упал (код $proxyExit)"
                proxyAlive -> "работает (127.0.0.1:1080)"
                else -> "проверка…"
            }
            Text("Прокси byedpi: $proxy", style = MaterialTheme.typography.bodySmall)
            val tx = stats.getOrElse(1) { 0 }
            val rx = stats.getOrElse(3) { 0 }
            Text("Через туннель: ↑ ${fmtBytes(tx)}   ↓ ${fmtBytes(rx)}",
                style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun StrategyScreen(settings: AppSettings, onStrategy: (String) -> Unit, onCustomArgs: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Стратегии обхода", style = MaterialTheme.typography.titleLarge)
        Strategy.PRESETS.forEach { s ->
            SelectableCard(
                selected = settings.strategyId == s.id,
                title = s.title,
                subtitle = s.description,
                onClick = { onStrategy(s.id) },
            )
        }
        SelectableCard(
            selected = settings.strategyId == Strategy.CUSTOM_ID,
            title = "Своя команда",
            subtitle = "Аргументы ByeDPI (ciadpi). Для продвинутых.",
            onClick = { onStrategy(Strategy.CUSTOM_ID) },
        )
        if (settings.strategyId == Strategy.CUSTOM_ID) {
            var text by remember(settings.customArgs) { mutableStateOf(settings.customArgs) }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; onCustomArgs(it) },
                label = { Text("Аргументы") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Пример: -s1+sm -r1+sm   (+sm = середина SNI)",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "Изменения применяются при следующем подключении.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsScreen(
    settings: AppSettings,
    deviceId: String,
    onLicense: (String) -> Unit,
    onIpv6: (Boolean) -> Unit,
    onStartOnBoot: (Boolean) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Настройки", style = MaterialTheme.typography.titleLarge)

        ToggleRow("IPv6", "Туннелировать и IPv6-трафик", settings.ipv6, onIpv6)
        ToggleRow("Запуск при загрузке", "Подключаться после перезагрузки", settings.startOnBoot, onStartOnBoot)

        HorizontalDivider()

        LogSection()

        HorizontalDivider()

        Text("Лицензия", style = MaterialTheme.typography.titleMedium)
        Card {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ID устройства", style = MaterialTheme.typography.labelMedium)
                Text(deviceId, fontFamily = FontFamily.Monospace, fontSize = 15.sp)
            }
        }
        var key by remember(settings.licenseKey) { mutableStateOf(settings.licenseKey) }
        OutlinedTextField(
            value = key,
            onValueChange = { key = it; onLicense(it) },
            label = { Text("Лицензионный ключ") },
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        )
        Text(
            "Ключ привязан к ID устройства. Пустое поле допустимо в отладочной сборке.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LogSection() {
    val context = LocalContext.current
    Text("Логи", style = MaterialTheme.typography.titleMedium)
    Text(
        "Подробный лог пишется в память телефона. Отправь его, если что-то не работает.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val path = Logger.logFile()?.absolutePath ?: "—"
    Text(path, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = {
            val f = Logger.logFile() ?: return@Button
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(send, "Отправить лог").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }) { Text("Поделиться логом") }
        OutlinedButton(onClick = { Logger.clear() }) { Text("Очистить") }
    }
}

@Composable
private fun SelectableCard(selected: Boolean, title: String, subtitle: String, onClick: () -> Unit) {
    val border = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().border(2.dp, border, RoundedCornerShape(12.dp)),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
