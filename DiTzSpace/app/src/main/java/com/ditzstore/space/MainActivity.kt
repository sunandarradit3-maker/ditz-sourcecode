package com.ditzstore.space

import android.app.Activity
import android.app.ActivityManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val bg = Color(0xFF080D16)
private val panel = Color(0xFF111B2B)
private val cyan = Color(0xFF36D9F5)
private val muted = Color(0xFF8EA4B9)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SpaceApp(this) }
    }
}
private data class Game(val title: String, val pkg: String)

@Composable
private fun SpaceApp(activity: Activity) {
    var page by remember { mutableStateOf("HOME") }
    var crosshair by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("SYSTEM READY") }
    var games by remember { mutableStateOf(findLaunchables(activity)) }
    var profileSelections by remember { mutableStateOf(games.associate { it.pkg to GameProfileStore.profileFor(activity, it.pkg) }) }
    var autoProfileEnabled by remember { mutableStateOf(false) }
    var reticleShape by remember { mutableStateOf(activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).getString("shape", "PLUS") ?: "PLUS") }
    var reticleColor by remember { mutableStateOf(activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).getString("color", "CYAN") ?: "CYAN") }
    var reticleScale by remember { mutableStateOf(activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).getFloat("scale", 1f)) }
    var reticleAlpha by remember { mutableStateOf(activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).getFloat("alpha", 0.9f)) }
    var reticleX by remember { mutableStateOf(activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).getFloat("offset_x", 0f)) }
    var reticleY by remember { mutableStateOf(activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).getFloat("offset_y", 0f)) }
    MaterialTheme(colorScheme = darkColorScheme(primary = cyan, background = bg, surface = panel)) {
        Column(Modifier.fillMaxSize().background(bg).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("DiTz Space", color = Color.White, fontSize = 27.sp)
                    Text("GAMING CONTROL CENTER • v1.0.0", color = cyan, fontSize = 10.sp)
                }
                Box(Modifier.size(42.dp).border(1.dp, cyan, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                    Text("DZ", color = cyan)
                }
            }
            Spacer(Modifier.height(22.dp))
            when (page) {
                "HOME" -> {
                    Text("DEVICE OVERVIEW", color = muted, fontSize = 11.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Metric("RAM USED", ramPercent(activity), Modifier.weight(1f))
                        Metric("BATTERY TEMP", batteryTemp(activity), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("QUICK TOOLS", color = muted, fontSize = 11.sp)
                    Spacer(Modifier.height(10.dp))
                    ToolRow("Crosshair Overlay", "Centered reticle • touch-through", crosshair) {
                        if (!Settings.canDrawOverlays(activity)) {
                            activity.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${activity.packageName}")))
                            notice = "ALLOW DISPLAY OVER OTHER APPS"
                        } else {
                            if (crosshair) activity.stopService(Intent(activity, CrosshairOverlayService::class.java))
                            else activity.startService(Intent(activity, CrosshairOverlayService::class.java))
                            crosshair = !crosshair
                            notice = if (crosshair) "CROSSHAIR ACTIVE" else "CROSSHAIR STOPPED"
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    ToolRow("Refresh Game Library", "Scan launcher applications", false) {
                        games = findLaunchables(activity)
                        profileSelections = games.associate { it.pkg to GameProfileStore.profileFor(activity, it.pkg) }
                        notice = "LIBRARY UPDATED • ${games.size} APPS"
                    }
                    Spacer(Modifier.height(10.dp))
                    ToolRow("DND Access", "Open Android notification policy settings", false) {
                        activity.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(notice, color = cyan, fontSize = 10.sp)
                }
                "GAMES" -> {
                    Text("MY GAME LIBRARY", color = muted, fontSize = 11.sp)
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(games) { game ->
                            Row(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(14.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(game.title, color = Color.White)
                                    Text(game.pkg, color = muted, fontSize = 10.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        listOf("BATTERY", "BALANCED", "PERFORMANCE").forEach { mode ->
                                            TextButton(onClick = {
                                                GameProfileStore.saveProfile(activity, game.pkg, mode)
                                                profileSelections = profileSelections + (game.pkg to mode)
                                            }, contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)) {
                                                Text(if (profileSelections[game.pkg] == mode) "• $mode" else mode, color = if (profileSelections[game.pkg] == mode) cyan else muted, fontSize = 8.sp)
                                            }
                                        }
                                    }
                                }
                                TextButton(onClick = { activity.packageManager.getLaunchIntentForPackage(game.pkg)?.let(activity::startActivity) }) {
                                    Text("PLAY", color = cyan)
                                }
                            }
                        }
                    }
                }
                else -> {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        Text("TACTICAL TOOLS", color = muted, fontSize = 11.sp)
                        Spacer(Modifier.height(12.dp))
                        ToolRow("Auto Profile Monitor", if (hasUsageAccess(activity)) "Detect foreground apps • local profiles" else "Grant Usage Access in Android Settings", autoProfileEnabled) {
                            if (autoProfileEnabled) {
                                activity.stopService(Intent(activity, AutoProfileService::class.java))
                                autoProfileEnabled = false
                                notice = "AUTO PROFILE MONITOR STOPPED"
                            } else if (hasUsageAccess(activity)) {
                                if (Build.VERSION.SDK_INT >= 26) activity.startForegroundService(Intent(activity, AutoProfileService::class.java))
                                else activity.startService(Intent(activity, AutoProfileService::class.java))
                                autoProfileEnabled = true
                                notice = "AUTO PROFILE MONITOR ACTIVE"
                            } else {
                                activity.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                notice = "GRANT USAGE ACCESS, THEN RETURN"
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        ToolRow("Crosshair Shape", "Current: $reticleShape • tap to cycle", false) {
                            val nextShape = when (reticleShape) { "PLUS" -> "DOT"; "DOT" -> "CIRCLE"; else -> "PLUS" }
                            activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).edit().putString("shape", nextShape).apply()
                            reticleShape = nextShape
                            if (crosshair) { activity.stopService(Intent(activity, CrosshairOverlayService::class.java)); activity.startService(Intent(activity, CrosshairOverlayService::class.java)) }
                            notice = "CROSSHAIR SHAPE: $nextShape"
                        }
                        Spacer(Modifier.height(8.dp))
                        ToolRow("Crosshair Color", "Current: $reticleColor • tap to cycle", false) {
                            val nextColor = when (reticleColor) { "CYAN" -> "RED"; "RED" -> "GREEN"; else -> "CYAN" }
                            activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).edit().putString("color", nextColor).apply()
                            reticleColor = nextColor
                            if (crosshair) { activity.stopService(Intent(activity, CrosshairOverlayService::class.java)); activity.startService(Intent(activity, CrosshairOverlayService::class.java)) }
                            notice = "CROSSHAIR COLOR: $nextColor"
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("CROSSHAIR CALIBRATION", color = muted, fontSize = 11.sp)
                        Text("Scale • ${String.format("%.1f", reticleScale)}×", color = Color.White, fontSize = 12.sp)
                        Slider(value = reticleScale, onValueChange = { reticleScale = it; activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).edit().putFloat("scale", it).apply() }, valueRange = 0.5f..2.5f, onValueChangeFinished = { if (crosshair) { activity.stopService(Intent(activity, CrosshairOverlayService::class.java)); activity.startService(Intent(activity, CrosshairOverlayService::class.java)) } })
                        Text("Opacity • ${(reticleAlpha * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
                        Slider(value = reticleAlpha, onValueChange = { reticleAlpha = it; activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).edit().putFloat("alpha", it).apply() }, valueRange = 0.1f..1f, onValueChangeFinished = { if (crosshair) { activity.stopService(Intent(activity, CrosshairOverlayService::class.java)); activity.startService(Intent(activity, CrosshairOverlayService::class.java)) } })
                        Text("Horizontal offset • ${reticleX.toInt()} px", color = Color.White, fontSize = 12.sp)
                        Slider(value = reticleX, onValueChange = { reticleX = it; activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).edit().putFloat("offset_x", it).apply() }, valueRange = -200f..200f, onValueChangeFinished = { if (crosshair) { activity.stopService(Intent(activity, CrosshairOverlayService::class.java)); activity.startService(Intent(activity, CrosshairOverlayService::class.java)) } })
                        Text("Vertical offset • ${reticleY.toInt()} px", color = Color.White, fontSize = 12.sp)
                        Slider(value = reticleY, onValueChange = { reticleY = it; activity.getSharedPreferences("crosshair", Context.MODE_PRIVATE).edit().putFloat("offset_y", it).apply() }, valueRange = -200f..200f, onValueChangeFinished = { if (crosshair) { activity.stopService(Intent(activity, CrosshairOverlayService::class.java)); activity.startService(Intent(activity, CrosshairOverlayService::class.java)) } })
                        Spacer(Modifier.height(8.dp))
                        ToolRow("Usage Access Settings", "Required for foreground game detection", false) {
                            activity.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(notice, color = cyan, fontSize = 10.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(16.dp)).padding(4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("HOME", "GAMES", "TOOLS").forEach { item ->
                    TextButton(onClick = { page = item }) { Text(item, color = if (page == item) cyan else muted, fontSize = 11.sp) }
                }
            }
        }
    }
}
@Composable private fun Metric(label: String, value: String, modifier: Modifier) {
    Column(modifier.background(panel, RoundedCornerShape(14.dp)).padding(14.dp)) {
        Text(label, color = muted, fontSize = 9.sp)
        Spacer(Modifier.height(8.dp))
        Text(value, color = cyan, fontSize = 21.sp)
    }
}
@Composable private fun ToolRow(title: String, subtitle: String, enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(14.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White)
            Text(subtitle, color = muted, fontSize = 10.sp)
        }
        TextButton(onClick = onClick) { Text(if (enabled) "STOP" else "OPEN", color = cyan) }
    }
}
private fun hasUsageAccess(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = if (Build.VERSION.SDK_INT >= 29) {
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }
    return mode == AppOpsManager.MODE_ALLOWED
}
private fun ramPercent(context: Context): String {
    val info = ActivityManager.MemoryInfo()
    (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
    return "${((info.totalMem - info.availMem) * 100 / info.totalMem).toInt()}%"
}
private fun batteryTemp(context: Context): String {
    val intent = context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val t = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
    return if (t > 0) String.format("%.1f°C", t / 10f) else "N/A"
}
private fun findLaunchables(context: Context): List<Game> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager.queryIntentActivities(intent, 0).mapNotNull {
        val app = it.activityInfo.applicationInfo
        if (app.packageName == context.packageName) null else Game(it.loadLabel(context.packageManager).toString(), app.packageName)
    }.distinctBy { it.pkg }.sortedBy { it.title.lowercase() }
}
