package com.qwen.dynamicisland

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.qwen.dynamicisland.ui.IslandColors
import com.qwen.dynamicisland.ui.IslandTheme
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            IslandTheme {
                SettingsScreen()
            }
        }
    }
}

@Composable
private fun SettingsScreen() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var listenerGranted by remember { mutableStateOf(isListenerEnabled(context)) }
    var notifGranted by remember { mutableStateOf(hasNotifPermission(context)) }
    val serviceRunning by IslandBus.serviceRunning.collectAsState()

    var musicEnabled by remember { mutableStateOf(prefs.musicEnabled) }
    var notifEnabled by remember { mutableStateOf(prefs.notifEnabled) }
    var chargingEnabled by remember { mutableStateOf(prefs.chargingEnabled) }
    var timerEnabled by remember { mutableStateOf(prefs.timerEnabled) }
    var offsetY by remember { mutableFloatStateOf(prefs.offsetYdp.toFloat()) }
    var scale by remember { mutableFloatStateOf(prefs.scale) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = Settings.canDrawOverlays(context)
                listenerGranted = isListenerEnabled(context)
                notifGranted = hasNotifPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifGranted = granted
        if (granted && Settings.canDrawOverlays(context)) IslandService.start(context)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(IslandColors.Bg)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .width(190.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.Black)
                .border(1.dp, Color(0xFF23232E), RoundedCornerShape(50)),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("островок", fontSize = 12.sp, color = IslandColors.TextSecondary)
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(IslandColors.Accent, IslandColors.Accent2)))
                )
            }
        }

        Text(
            "Dynamic Island",
            style = TextStyle(
                brush = Brush.linearGradient(listOf(IslandColors.Accent, IslandColors.Accent2)),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            "Островок с музыкой, уведомлениями, зарядкой и таймером — поверх любых приложений.",
            fontSize = 13.sp,
            color = IslandColors.TextSecondary
        )

        Box(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (serviceRunning) Brush.linearGradient(listOf(Color(0xFF23232E), Color(0xFF23232E)))
                    else Brush.linearGradient(listOf(IslandColors.Accent, IslandColors.AccentDeep))
                )
                .clickable {
                    if (serviceRunning) {
                        IslandService.stop(context)
                    } else when {
                        !overlayGranted -> context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                        !notifGranted && Build.VERSION.SDK_INT >= 33 ->
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else -> IslandService.start(context)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (serviceRunning) "Остановить островок" else "Запустить островок",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }

        Card("Разрешения") {
            PermissionRow("Поверх других приложений", "Обязательно для островка", overlayGranted) {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }
            PermissionRow("Доступ к уведомлениям", "Музыка и уведомления других приложений", listenerGranted) {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            if (Build.VERSION.SDK_INT >= 33) {
                PermissionRow("Уведомления", "Сервисное уведомление островка", notifGranted) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        Card("Функции") {
            FeatureRow("Музыка", "Обложка, эквалайзер, управление треками", musicEnabled) {
                musicEnabled = it; prefs.musicEnabled = it
            }
            FeatureRow("Уведомления", "Превью новых уведомлений в островке", notifEnabled) {
                notifEnabled = it; prefs.notifEnabled = it
            }
            FeatureRow("Зарядка", "Анимация при подключении зарядки", chargingEnabled) {
                chargingEnabled = it; prefs.chargingEnabled = it
            }
            FeatureRow("Таймер", "Обратный отсчёт с кольцом прогресса", timerEnabled) {
                timerEnabled = it; prefs.timerEnabled = it
            }
        }

        Card("Внешний вид") {
            Text("Отступ сверху: ${offsetY.toInt()} dp", fontSize = 12.sp, color = IslandColors.TextSecondary)
            Slider(
                value = offsetY,
                onValueChange = { offsetY = it },
                onValueChangeFinished = {
                    prefs.offsetYdp = offsetY.toInt()
                    IslandBus.settingsChanged.tryEmit(Unit)
                },
                valueRange = 0f..64f
            )
            Text("Размер: ${(scale * 100).roundToInt()}%", fontSize = 12.sp, color = IslandColors.TextSecondary)
            Slider(
                value = scale,
                onValueChange = { scale = it },
                onValueChangeFinished = {
                    prefs.scale = scale
                    IslandBus.settingsChanged.tryEmit(Unit)
                },
                valueRange = 0.8f..1.35f
            )
        }

        Card("Жесты") {
            Text(
                "• Тап по островку — раскрыть\n" +
                    "• Долгое нажатие — панель управления\n" +
                    "• Свайп вверх или тап мимо — свернуть\n" +
                    "• Тап по уведомлению — открыть приложение",
                fontSize = 12.sp,
                color = IslandColors.TextSecondary,
                lineHeight = 19.sp
            )
        }

        Text(
            "Если музыка не появилась — дайте доступ к уведомлениям и запустите трек в любом плеере.",
            fontSize = 11.sp,
            color = IslandColors.TextDim
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Card(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(IslandColors.Surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = IslandColors.TextPrimary)
        content()
    }
}

@Composable
private fun PermissionRow(title: String, desc: String, granted: Boolean, onGrant: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, color = IslandColors.TextPrimary)
            Text(desc, fontSize = 11.sp, color = IslandColors.TextDim)
        }
        if (granted) {
            Icon(Icons.Filled.Check, null, tint = IslandColors.Accent2, modifier = Modifier.size(20.dp))
        } else {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(IslandColors.AccentDeep)
                    .clickable(onClick = onGrant)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text("Разрешить", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun FeatureRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, color = IslandColors.TextPrimary)
            Text(desc, fontSize = 11.sp, color = IslandColors.TextDim)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun isListenerEnabled(context: Context): Boolean {
    val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        ?: return false
    return flat.split(":").any {
        ComponentName.unflattenFromString(it)?.packageName == context.packageName
    }
}

private fun hasNotifPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
