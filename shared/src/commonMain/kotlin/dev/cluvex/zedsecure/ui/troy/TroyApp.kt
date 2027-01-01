package dev.cluvex.zedsecure.ui.troy

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import org.jetbrains.compose.resources.painterResource
import dev.cluvex.zedsecure.shared.resources.Res
import dev.cluvex.zedsecure.shared.resources.troy_logo
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.cluvex.zedsecure.core.DeepLinkBus
import dev.cluvex.zedsecure.core.VpnManager
import dev.cluvex.zedsecure.data.config.ConfigRepository
import dev.cluvex.zedsecure.data.net.PingCoordinator
import dev.cluvex.zedsecure.domain.config.DeepLinkRequest
import dev.cluvex.zedsecure.domain.config.ProfileCountry
import dev.cluvex.zedsecure.domain.config.VpnProfile
import dev.cluvex.zedsecure.domain.model.AppSettings
import dev.cluvex.zedsecure.domain.model.ConnectionState
import dev.cluvex.zedsecure.domain.model.ThemeMode
import dev.cluvex.zedsecure.ui.platform.BackHandler
import dev.cluvex.zedsecure.ui.platform.LocalPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val VIP_URL = "https://t.me/troyvipbot"
private const val SUPPORT_URL = "https://t.me/orgtroy"
private const val DELAY_URL = "https://www.gstatic.com/generate_204"
private const val THEME_KEY = "troyTheme"

private enum class Tab(val title: String, val icon: TroyIcon) {
    Home("خانه", TroyIcon.Home), Servers("سرورها", TroyIcon.Servers), Settings("تنظیمات", TroyIcon.Settings)
}

@Composable
fun TroyApp(
    settings: AppSettings,
    dark: Boolean,
    repository: ConfigRepository,
    onToggleConnection: () -> Unit,
    onActiveServerChanged: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
    var theme by remember {
        mutableStateOf(TroyTheme.entries.firstOrNull { it.name == repository.getExtra(THEME_KEY) } ?: TroyTheme.Phosphor)
    }
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var adding by rememberSaveable { mutableStateOf(false) }

    CompositionLocalProvider(
        LocalTroy provides troyColors(theme, dark),
        LocalLayoutDirection provides LayoutDirection.Rtl,
    ) {
        BackHandler(enabled = adding || tab != Tab.Home) { if (adding) adding = false else tab = Tab.Home }
        Box(Modifier.fillMaxSize()) {
            TroyBackground(animate = !settings.reduceMotion)
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(spring(dampingRatio = 0.8f), initialScale = 0.96f)) togetherWith fadeOut(tween(150))
                    },
                    modifier = Modifier.weight(1f),
                ) { page ->
                    when (page) {
                        Tab.Home -> HomePage(repository, onToggleConnection) { tab = Tab.Servers }
                        Tab.Servers -> ServersPage(repository, onActiveServerChanged) { adding = true }
                        Tab.Settings -> SettingsPage(settings, theme, onUpdateSettings) {
                            theme = it
                            repository.putExtra(THEME_KEY, it.name)
                        }
                    }
                }
                TabBar(tab) { tab = it }
            }
            AnimatedVisibility(
                adding,
                enter = fadeIn() + slideInVertically(spring(dampingRatio = 0.85f)) { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                AddSheet(repository) { adding = false }
            }
            DeepLinkConfirm(repository)
        }
    }
}

@Composable
private fun TabBar(current: Tab, onSelect: (Tab) -> Unit) {
    val c = LocalTroy.current
    Row(Modifier.padding(horizontal = 24.dp, vertical = 10.dp).fillMaxWidth().glass(30.dp).padding(6.dp)) {
        Tab.entries.forEach { t ->
            val selected = t == current
            val color = if (selected) c.accent else c.dim
            Column(
                Modifier.weight(1f).springClick { onSelect(t) }.clip(RoundedCornerShape(24.dp))
                    .background(if (selected) c.accent.copy(alpha = 0.14f) else c.accent.copy(alpha = 0f))
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TIcon(t.icon, color, 22.dp)
                TText(t.title, size = 11.sp, weight = FontWeight.Bold, color = color)
            }
        }
    }
}

private fun flag(profile: VpnProfile): String {
    // A flag in the server name is the provider's own answer; the IP lookup is only a fallback.
    val code = ProfileCountry.fromFlag(profile.name) ?: profile.countryCode?.uppercase()
    if (code == null || code.length != 2 || code.any { it !in 'A'..'Z' }) return "🌐"
    return code.map { "\uD83C" + (0xDDE6 + (it - 'A')).toChar() }.joinToString("")
}

private fun speed(bytes: Long): String = when {
    bytes >= 1_048_576 -> "${(bytes * 10 / 1_048_576) / 10.0} MB"
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}

private fun clock(seconds: Int): String =
    listOf(seconds / 3600, seconds / 60 % 60, seconds % 60).joinToString(":") { it.toString().padStart(2, '0') }

@Composable
private fun HomePage(repository: ConfigRepository, onToggle: () -> Unit, onPickServer: () -> Unit) {
    val c = LocalTroy.current
    val platform = LocalPlatform.current
    val status by VpnManager.status.collectAsStateWithLifecycle()
    val profiles by repository.profiles.collectAsStateWithLifecycle()
    val activeId by repository.activeId.collectAsStateWithLifecycle()
    val active = profiles.firstOrNull { it.id == activeId }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(Res.drawable.troy_logo), null, Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)))
            Spacer(Modifier.width(10.dp))
            TText("troyNG", size = 24.sp, weight = FontWeight.Black)
        }
        ConnectEmblem(status.state, onToggle)
        val connected = status.state == ConnectionState.Connected
        TText(
            if (connected) clock(status.durationSeconds) else status.error ?: "برای اتصال روی سپر بزنید",
            color = if (!connected && status.error != null) c.bad else c.dim,
            align = TextAlign.Center,
        )
        Row(Modifier.fillMaxWidth().glass().padding(14.dp)) {
            listOf("دانلود" to status.downloadBps, "آپلود" to status.uploadBps).forEach { (label, value) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    TText(label, size = 12.sp, color = c.dim)
                    TText("${speed(value)}/s", weight = FontWeight.Bold)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().springClick(onClick = onPickServer).glass().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TText(active?.let(::flag) ?: "🌐", size = 26.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                TText(active?.name ?: "سروری انتخاب نشده", weight = FontWeight.Bold, lines = 1)
                TText(active?.transportLabel ?: "برای انتخاب بزنید", size = 12.sp, color = c.dim, lines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TroyButton("تهیه اشتراک VIP", Modifier.weight(1f), TroyIcon.Crown, primary = true) { platform.openUri(VIP_URL) }
            TroyButton("پشتیبانی", Modifier.weight(1f), TroyIcon.Chat) { platform.openUri(SUPPORT_URL) }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun ServersPage(repository: ConfigRepository, onActiveChanged: () -> Unit, onAdd: () -> Unit) {
    val c = LocalTroy.current
    val platform = LocalPlatform.current
    val profiles by repository.profiles.collectAsStateWithLifecycle()
    val subscriptions by repository.subscriptions.collectAsStateWithLifecycle()
    val activeId by repository.activeId.collectAsStateWithLifecycle()
    val progress by PingCoordinator.progress.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var updating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }

    fun testAll() {
        if (progress != null) {
            PingCoordinator.cancel()
            return
        }
        PingCoordinator.start(
            profiles = profiles,
            useRealDelay = true,
            concurrency = 16,
            delayUrl = DELAY_URL,
            chainConfig = repository::chainProbeConfig,
            clearPings = { repository.clearPings(it, persist = false) },
            detectCountry = true,
            onResult = { id, ms, cc -> repository.setPing(id, ms, cc, persist = false) },
            flush = { repository.flushProfiles() },
        )
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TroyButton("افزودن", Modifier.weight(1f), TroyIcon.Plus, primary = true, onClick = onAdd)
            TroyButton(
                progress?.let { "${it.done}/${it.total}" } ?: "تست تأخیر",
                Modifier.weight(1f), TroyIcon.Bolt,
            ) { testAll() }
            TroyButton(if (updating) "صبر کنید" else "به‌روزرسانی", Modifier.weight(1f), TroyIcon.Refresh) {
                if (subscriptions.isEmpty()) {
                    platform.toast("هنوز لینک اشتراکی اضافه نکرده‌اید")
                } else if (!updating) {
                    updating = true
                    scope.launch {
                        val n = withContext(Dispatchers.Default) { repository.updateAllSubscriptions() }
                        updating = false
                        platform.toast("تعداد سرورهای دریافت‌شده: $n")
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (profiles.isEmpty()) {
            TText("هنوز سروری ندارید", Modifier.fillMaxWidth().padding(top = 60.dp), color = c.dim, align = TextAlign.Center)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(profiles, key = { it.id }) { p ->
                val selected = p.id == activeId
                Row(
                    Modifier.animateItem().fillMaxWidth()
                        .glass(18.dp, if (selected) c.accent.copy(alpha = 0.16f) else c.accent.copy(alpha = 0f))
                        .clickable {
                            if (!selected) {
                                repository.setActive(p.id)
                                onActiveChanged()
                            }
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TText(flag(p), size = 24.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        TText(p.name, weight = FontWeight.Bold, color = if (selected) c.accent else c.text, lines = 1)
                        TText(p.transportLabel, size = 11.sp, color = c.dim, lines = 1)
                    }
                    val ms = p.lastPingMs
                    TText(
                        when {
                            ms == null -> ""
                            ms <= 0 -> "ناموفق"
                            else -> "$ms ms"
                        },
                        size = 12.sp, weight = FontWeight.Bold,
                        color = if (ms != null && ms <= 0) c.bad else c.accent,
                    )
                    Spacer(Modifier.width(12.dp))
                    // Two taps to delete, so a stray touch cannot remove a server.
                    Box(
                        Modifier.clickable {
                            if (deleting == p.id) repository.remove(p.id) else {
                                deleting = p.id
                                platform.toast("برای حذف دوباره بزنید")
                            }
                        }.padding(4.dp),
                    ) { TIcon(TroyIcon.Trash, if (deleting == p.id) c.bad else c.dim, 18.dp) }
                }
            }
        }
    }
}

@Composable
private fun AddSheet(repository: ConfigRepository, onClose: () -> Unit) {
    val c = LocalTroy.current
    val platform = LocalPlatform.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun import(text: String?) {
        if (text.isNullOrBlank()) {
            platform.toast("متنی پیدا نشد")
            return
        }
        if (busy) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.Default) { repository.importPasted(text.trim()) }
            busy = false
            result.onSuccess {
                platform.toast("تعداد سرورهای اضافه‌شده: ${it.count}")
                onClose()
            }.onFailure { platform.toast("افزودن ناموفق بود: ${it.message.orEmpty()}") }
        }
    }

    Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = 0.75f)).clickable(onClick = onClose), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(12.dp)
                .clip(RoundedCornerShape(28.dp)).background(c.bg).glass(28.dp).clickable(enabled = false) {}.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TText(if (busy) "در حال دریافت…" else "افزودن سرور یا اشتراک", size = 17.sp, weight = FontWeight.Black)
            TroyButton("چسباندن از کلیپ‌بورد", Modifier.fillMaxWidth(), TroyIcon.Clipboard) { import(platform.readClipboard()) }
            TroyButton("اسکن QR", Modifier.fillMaxWidth(), TroyIcon.Qr) { platform.scanQrCode { if (it != null) import(it) } }
            TroyButton("فایل کانفیگ یا WireGuard", Modifier.fillMaxWidth(), TroyIcon.File) {
                scope.launch { platform.pickFileBytes()?.let { import(it.bytes.decodeToString()) } }
            }
            TroyField(url, "لینک اشتراک (https://…)") { url = it }
            TroyButton("دریافت اشتراک", Modifier.fillMaxWidth(), TroyIcon.Link, primary = true) { import(url) }
        }
    }
}

/** Links opened from other apps are only imported after the user agrees. */
@Composable
private fun DeepLinkConfirm(repository: ConfigRepository) {
    val pending by DeepLinkBus.pending.collectAsStateWithLifecycle()
    val request = pending?.request ?: return
    val c = LocalTroy.current
    val platform = LocalPlatform.current
    val scope = rememberCoroutineScope()
    val text = when (request) {
        is DeepLinkRequest.Subscription -> request.url
        is DeepLinkRequest.ConfigText -> request.text
    }
    Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = 0.9f)).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp).glass().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TText("این مورد اضافه شود؟", weight = FontWeight.Black)
            TText(text, size = 11.sp, color = c.dim, lines = 4)
            TroyButton("افزودن", Modifier.fillMaxWidth(), primary = true) {
                DeepLinkBus.clear()
                scope.launch {
                    withContext(Dispatchers.Default) { repository.importPasted(text) }
                        .onSuccess { platform.toast("اضافه شد") }
                        .onFailure { platform.toast("افزودن ناموفق بود") }
                }
            }
            TroyButton("لغو", Modifier.fillMaxWidth()) { DeepLinkBus.clear() }
        }
    }
}

@Composable
private fun SettingsPage(
    settings: AppSettings,
    theme: TroyTheme,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onTheme: (TroyTheme) -> Unit,
) {
    val c = LocalTroy.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TText("تنظیمات", Modifier.padding(top = 12.dp), size = 22.sp, weight = FontWeight.Black)
        Column(Modifier.fillMaxWidth().glass().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TText("پس‌زمینه", weight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemeMode.Dark to "تیره", ThemeMode.Light to "روشن", ThemeMode.System to "سیستم").forEach { (mode, label) ->
                    TroyButton(label, Modifier.weight(1f), primary = settings.themeMode == mode) {
                        onUpdate { it.copy(themeMode = mode) }
                    }
                }
            }
            TText("تم رنگی", weight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TroyTheme.entries.forEach { t ->
                    Column(Modifier.springClick { onTheme(t) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(46.dp).glass(23.dp).padding(if (t == theme) 4.dp else 10.dp)
                                .clip(RoundedCornerShape(23.dp))
                                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(t.accent, t.second))),
                        )
                        TText(t.title, size = 11.sp, color = if (t == theme) c.accent else c.dim)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().glass().padding(horizontal = 14.dp, vertical = 6.dp)) {
            val iran = settings.rulesets.filter { "Iran" in it.remarks }
            if (iran.isNotEmpty()) {
                TroySwitch("مسیریابی ایران", "سایت‌های ایرانی بدون VPN باز شوند", iran.all { it.enabled }) { on ->
                    onUpdate { s -> s.copy(rulesets = s.rulesets.map { if ("Iran" in it.remarks) it.copy(enabled = on) else it }) }
                }
            }
            TroySwitch("Fragment", "تکه‌تکه کردن TLS برای عبور از فیلتر", settings.fragmentEnabled) { on ->
                onUpdate { it.copy(fragmentEnabled = on) }
            }
            TroySwitch("Mux", "چند اتصال روی یک مسیر", settings.muxEnabled) { on -> onUpdate { it.copy(muxEnabled = on) } }
            TroySwitch("کاهش انیمیشن", "مصرف باتری کمتر", settings.reduceMotion) { on -> onUpdate { it.copy(reduceMotion = on) } }
        }
        TText("تغییر تنظیمات اتصال از اتصال بعدی اعمال می‌شود.", size = 12.sp, color = c.dim)
        TText("بر پایه ZedSecure از CluvexStudio، با مجوز AGPL-3.0", size = 11.sp, color = c.dim)
        Spacer(Modifier.height(8.dp))
    }
}
