package com.talabati.smartauto

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val projectionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            if (res.resultCode == Activity.RESULT_OK && res.data != null) {
                val intent = Intent(this, ScreenCaptureService::class.java).apply {
                    action = ScreenCaptureService.ACTION_START
                    putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, res.resultCode)
                    putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, res.data)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
            } else {
                AutomationStore.setRunning(false, "تم إلغاء إذن الشاشة")
                AutomationStore.updateLog("لم يتم منح إذن تصوير الشاشة")
            }
        }

    private val notificationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /** يطلب من المستخدم استثناء التطبيق من تحسين البطارية حتى لا يقتله النظام بالخلفية */
    private fun requestIgnoreBatteryOptimizations() {
        try {
            val pm = getSystemService(android.os.PowerManager::class.java)
            if (pm?.isIgnoringBatteryOptimizations(packageName) == true) {
                AutomationStore.updateLog("التطبيق مستثنى من تحسين البطارية مسبقاً")
                return
            }
            val intent = Intent(
                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                android.net.Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } catch (e: Exception) {
            try {
                startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AutomationStore.init(applicationContext)
        LearnedStore.init(applicationContext)
        CaptchaSamplesStore.init(applicationContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val cfg by AutomationStore.config.collectAsState()
            AppTheme {
                LicenseGate {
                    SmartAutoScreen(
                        cfg = cfg,
                        onRequestShizuku = { AdbTapExecutor.requestPermission() },
                        onStart = { requestScreenCapture() },
                        onStop = { stopScreenCapture() },
                        onIgnoreBattery = { requestIgnoreBatteryOptimizations() }
                    )
                }
            }
        }
    }

    private fun requestScreenCapture() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun stopScreenCapture() {
        val intent = Intent(this, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_STOP
        }
        startService(intent)
    }
}

private val GreenOk = Color(0xFF2E7D32)
private val RedStop = Color(0xFFFF4D4D)
private val GrayOff = Color(0xFF6B7280)
private val AccentPurple = Color(0xFF8B5CF6)
private val BgDark = Color(0xFF0E0E14)
private val SurfaceDark = Color(0xFF1A1A24)

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AccentPurple,
            secondary = Color(0xFF22D3A6),
            background = BgDark,
            surface = SurfaceDark,
            onBackground = Color(0xFFECECF1),
            onSurface = Color(0xFFECECF1)
        ),
        content = content
    )
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}

@Composable
private fun SmartAutoScreen(
    cfg: AutomationConfig,
    onRequestShizuku: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onIgnoreBattery: () -> Unit
) {
    // حالة Shizuku تتحدث كل ثانية
    var shizukuReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            shizukuReady = AdbTapExecutor.hasPermission()
            delay(1000L)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                var showSettings by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Rocky",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(onClick = { showSettings = true }) {
                        Text("⚙ إعدادات")
                    }
                }

                if (showSettings) {
                    SettingsDialog(cfg = cfg, onDismiss = { showSettings = false })
                }

                // ───── التحكم والحالة ─────
                SectionCard(title = "التحكم") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(if (cfg.isRunning) GreenOk else GrayOff, CircleShape)
                        )
                        Text(text = cfg.statusText)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(if (shizukuReady) GreenOk else RedStop, CircleShape)
                        )
                        Text(text = if (shizukuReady) "Shizuku: جاهز" else "Shizuku: غير جاهز")
                    }

                    if (!shizukuReady) {
                        Text(
                            text = "شغّل تطبيق Shizuku أولاً ثم اضغط «إذن Shizuku». بدونه لن يتم أي ضغط.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RedStop
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRequestShizuku,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("إذن Shizuku")
                        }

                        if (!cfg.isRunning) {
                            Button(
                                onClick = onStart,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = GreenOk)
                            ) {
                                Text("تشغيل")
                            }
                        } else {
                            Button(
                                onClick = onStop,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = RedStop)
                            ) {
                                Text("إيقاف")
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onIgnoreBattery,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("استثناء التطبيق من تحسين البطارية (منع إيقافه بالخلفية)")
                    }
                }

                // ───── آخر نشاط ─────
                SectionCard(title = "آخر نشاط") {
                    Text(
                        text = cfg.lastLog,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                // ───── المناطق ─────
                SectionCard(title = "المناطق المرصودة") {
                    LearnedItemsSection(
                        kind = LearnedKind.ZONE,
                        flagLabel = "مستهدفة",
                        helper = "شغّل المراقبة وانتظر ظهور طلبات: تظهر هنا صورة منطقة كل طلب. فعّل «مستهدفة» للمناطق اللي تريدها.",
                        emptyHint = "لم تُرصد مناطق بعد"
                    )
                }

                // ───── المطاعم ─────
                SectionCard(title = "المطاعم المرصودة") {
                    LearnedItemsSection(
                        kind = LearnedKind.RESTAURANT,
                        flagLabel = "مفعّل",
                        helper = "تظهر هنا مطاعم الطلبات المطابقة لمناطقك. المطعم الجديد يُتجاهل لين تفعّله «مفعّل».",
                        emptyHint = "لم تُرصد مطاعم بعد"
                    )
                }

                // ───── الكابتشا ─────
                SectionCard(title = "الكابتشا المرصودة") {
                    CaptchaSamplesSection()
                }

            }
        }
    }
}

@Composable
private fun SettingsDialog(cfg: AutomationConfig, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = BgDark,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "إعدادات التطبيق",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onDismiss) { Text("إغلاق") }
                }

                Spacer(modifier = Modifier.height(12.dp))

                SectionCard(title = "نسخ التعلم") {
                    LearningTransferSection()
                }

                SectionCard(title = "الرصد التلقائي") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "حفظ المناطق والمطاعم الجديدة تلقائياً")
                        Switch(
                            checked = cfg.autoLearn,
                            onCheckedChange = { AutomationStore.setAutoLearn(it) }
                        )
                    }
                }

                SectionCard(title = "رصد الكابتشا") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "تعلّم صور الكابتشا تلقائياً")
                        Switch(
                            checked = cfg.captchaDetectionEnabled,
                            onCheckedChange = { AutomationStore.setCaptchaDetectionEnabled(it) }
                        )
                    }
                    Text(
                        text = "الضغط على الكابتشا يستمر بكل الحالات. عند الإلغاء يتوقف فقط حفظ صور كابتشا جديدة وتدريب الذكاء الاصطناعي.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GrayOff
                    )
                }

                SectionCard(title = "نوع الطلبات") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = cfg.orderFilterMode == OrderFilterMode.ALL,
                            onClick = { AutomationStore.setOrderFilterMode(OrderFilterMode.ALL) },
                            label = { Text("الكل") }
                        )
                        FilterChip(
                            selected = cfg.orderFilterMode == OrderFilterMode.NORMAL_ONLY,
                            onClick = { AutomationStore.setOrderFilterMode(OrderFilterMode.NORMAL_ONLY) },
                            label = { Text("عادي فقط") }
                        )
                        FilterChip(
                            selected = cfg.orderFilterMode == OrderFilterMode.RESTAURANT_ONLY,
                            onClick = { AutomationStore.setOrderFilterMode(OrderFilterMode.RESTAURANT_ONLY) },
                            label = { Text("مطعم فقط") }
                        )
                    }
                    Text(
                        text = "«مطعم فقط» = الطلبات اللي عليها وسم «طلب مطعم». «عادي فقط» = الطلبات بدون هذا الوسم.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GrayOff
                    )
                }
            }
        }
    }
}
