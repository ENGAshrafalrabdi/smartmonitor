package com.smartmonitor

import android.Manifest
import android.content.Intent
import android.net.VpnService
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

private val modes = listOf(
    "بيانات الهاتف فقط",
    "الواي فاي فقط",
    "الواي فاي + بيانات الهاتف",
    "بدون إنترنت"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Surface { Root() } } }
    }
}

@Composable
fun Root() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Text("📊") }, label = { Text("الاستهلاك") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Text("ℹ️") }, label = { Text("من نحن") }
                )
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            MonitorScreen()                 // يبقى مفتوحاً للحفاظ على الفترة المختارة
            if (tab == 1) AboutScreen()     // يغطي الشاشة بخلفيته
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitorScreen() {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(UsageRepository.hasPermission(ctx)) }
    LifecycleResumeEffect(Unit) {
        granted = UsageRepository.hasPermission(ctx)
        onPauseOrDispose { }
    }

    if (!granted) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("المراقب الذكي", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            Text("نحتاج صلاحية «الوصول إلى بيانات الاستخدام» لعرض استهلاك التطبيقات.")
            Spacer(Modifier.height(16.dp))
            Button(onClick = {
                ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }) { Text("منح الصلاحية") }
        }
        return
    }

    var fwOn by remember { mutableStateOf(FirewallService.isEnabled(ctx)) }
    var status by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            fwOn = FirewallService.isEnabled(ctx)
            status = FirewallService.status(ctx)
            delay(1500)
        }
    }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { }
    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) {
            FirewallService.enable(ctx); fwOn = true
        }
    }

    val day = 24L * 60 * 60 * 1000
    var from by remember { mutableLongStateOf(System.currentTimeMillis() - 7 * day) }
    var to by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var apps by remember { mutableStateOf<List<AppUsage>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var showPicker by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()) }

    LaunchedEffect(from, to) {
        loading = true
        apps = UsageRepository.load(ctx, from, to)
        loading = false
    }

    fun preset(days: Int) {
        to = System.currentTimeMillis()
        from = if (days == 0) {
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.timeInMillis
        } else to - days * day
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("المراقب الذكي", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (fwOn) status.ifEmpty { "الجدار الناري: جارٍ التشغيل..." } else "الجدار الناري: متوقف",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Switch(checked = fwOn, onCheckedChange = { on ->
                if (on) {
                    if (Build.VERSION.SDK_INT >= 33)
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    val i = VpnService.prepare(ctx)
                    if (i != null) vpnLauncher.launch(i)
                    else { FirewallService.enable(ctx); fwOn = true }
                } else {
                    FirewallService.disable(ctx); fwOn = false
                }
            })
        }

        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssistChip(onClick = { preset(0) }, label = { Text("اليوم") })
            AssistChip(onClick = { preset(7) }, label = { Text("7 أيام") })
            AssistChip(onClick = { preset(30) }, label = { Text("30 يوم") })
            AssistChip(onClick = { showPicker = true }, label = { Text("مخصص") })
        }
        Text("${fmt.format(Date(from))}  ←  ${fmt.format(Date(to))}",
            modifier = Modifier.padding(16.dp, 8.dp),
            style = MaterialTheme.typography.bodyMedium)

        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(apps, key = { it.pkg }) { app -> AppRow(app) }
            }
        }

        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            val wifi = apps.sumOf { it.wifi }
            val mob = apps.sumOf { it.mobile }
            Column(Modifier.padding(16.dp)) {
                Text("الإجمالي: ${formatBytes(wifi + mob)}",
                    style = MaterialTheme.typography.titleMedium)
                Text("واي فاي: ${formatBytes(wifi)}   |   بيانات: ${formatBytes(mob)}")
            }
        }
    }

    if (showPicker) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val s = state.selectedStartDateMillis
                    val e = state.selectedEndDateMillis
                    if (s != null && e != null) { from = s; to = e + day - 1 }
                    showPicker = false
                }) { Text("تم") }
            }
        ) { DateRangePicker(state, modifier = Modifier.height(500.dp)) }
    }
}

@Composable
fun AppRow(app: AppUsage) {
    val ctx = LocalContext.current
    var mode by remember(app.pkg) { mutableIntStateOf(UsageRepository.getMode(ctx, app.pkg)) }
    var expanded by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            app.icon?.let { Image(it, null, Modifier.size(40.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(app.name, style = MaterialTheme.typography.titleSmall)
                Text("واي فاي ${formatBytes(app.wifi)} • بيانات ${formatBytes(app.mobile)}",
                    style = MaterialTheme.typography.bodySmall)
            }
            Text(formatBytes(app.total), style = MaterialTheme.typography.titleSmall)
        }
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(modes[mode])
            }
            DropdownMenu(expanded, { expanded = false }) {
                modes.forEachIndexed { i, label ->
                    DropdownMenuItem(text = { Text("${i + 1}. $label") }, onClick = {
                        mode = i
                        UsageRepository.setMode(ctx, app.pkg, i)
                        FirewallService.refresh(ctx)
                        expanded = false
                    })
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
    }
}
