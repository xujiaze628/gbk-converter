package com.amxdd.gbkconv

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import io.github.neoruaa.glasmio.ui.GlasmioTabItem

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { GlasmioTheme { App() } }
    }
}

@Composable
fun BouncyButton(text: String, primary: Boolean, ios: Boolean, modifier: Modifier = Modifier, fontSize: androidx.compose.ui.unit.TextUnit = 15.sp, small: Boolean = false, onClick: () -> Unit) {
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val animX by animateFloatAsState(dragX, spring(dampingRatio = 0.32f, stiffness = Spring.StiffnessMediumLow), label = "dragX")
    val animY by animateFloatAsState(dragY, spring(dampingRatio = 0.32f, stiffness = Spring.StiffnessMediumLow), label = "dragY")
    val scale by animateFloatAsState(if (dragging) 1.08f else 1f, spring(dampingRatio = 0.35f), label = "dragScale")
    Box(
        modifier
            .zIndex(if (dragging) 10f else 0f)
            .offset { IntOffset(animX.roundToInt(), animY.roundToInt()) }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .pointerInput(ios) {
                if (!ios) return@pointerInput
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false; dragX = 0f; dragY = 0f },
                    onDragCancel = { dragging = false; dragX = 0f; dragY = 0f },
                    onDrag = { _, amount ->
                        dragX = (dragX + amount.x / 4f).coerceIn(-30f, 30f)
                        dragY = (dragY + amount.y / 4f).coerceIn(-30f, 30f)
                    }
                )
            }
    ) {
    if (ios) {
        GlasmioButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            emphasis = if (primary) GlassEmphasis.Prominent else GlassEmphasis.Regular,
            sampleBackdrop = false,
            size = if (small) GlasmioButtonSize.Small else null
        ) {
            Text(text, fontSize = fontSize, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
        }
    } else {
        if (primary) {
            Button(onClick = onClick, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 2.dp, vertical = 10.dp)) { Text(text, fontSize = fontSize, maxLines = 1, softWrap = false) }
        } else {
            FilledTonalButton(onClick = onClick, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 2.dp, vertical = 10.dp)) { Text(text, fontSize = fontSize, maxLines = 1, softWrap = false) }
        }
    }
    }
}

@Composable
fun App() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ui", Context.MODE_PRIVATE) }
    var tab by remember { mutableIntStateOf(0) }
    var ios by remember { mutableStateOf(prefs.getBoolean("ios", false)) }
    var glass by remember { mutableStateOf(prefs.getBoolean("glass", true)) }
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var lossless by remember { mutableStateOf(true) }
    var deep by remember { mutableStateOf(false) }
    var styleLatin by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("长按输入框=粘贴 · 长按结果框=复制全部") }

    fun encode(s: String): String {
        var r = if (styleLatin) Conv.toMojibakeLossless(s) else Conv.toMojibake(s)
        if (deep) r = if (styleLatin) Conv.toMojibakeLossless(r) else Conv.toMojibake(r)
        return r
    }
    fun decode(s: String): String {
        var r = Conv.restore(s.replace("\uFFFD", ""))
        if (deep) r = Conv.restore(r)
        return r
    }
    fun setStatus(action: String, result: String, src: String) {
        status = action + "：" + (if (lossless) "无损模式" else "经典处理") +
            (if (deep) " · 深度" else "") + " · " + Conv.countBad(result) + "/" + src.length + " 字无法还原"
    }

    val backdrop = rememberLayerBackdrop()

    GlasmioBackdropHost(
        modifier = Modifier.fillMaxSize(),
        sampledContent = {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(
                        listOf(Color(0xFFF2F2F7), Color(0xFFF2F2F7))
                    )
                )
            )
        },
        overlayContent = {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 120.dp)
        ) {
            // Header
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        if (ios) Brush.linearGradient(listOf(Color(0xFFF2F2F7), Color(0xFFF2F2F7)))
                        else Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF7C3AED)))
                    )
                    .padding(start = 24.dp, end = 24.dp, top = 64.dp, bottom = 28.dp)
            ) {
                Column {
                    Text(
                        "GBK / UTF-8 乱码转换器",
                        color = if (ios) Color.Black else Color.White,
                        fontSize = 26.sp, fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "中文 ⇄ 乱码 · 悬浮窗随手转 · 全部本地运行",
                        color = if (ios) Color(0xFF8E8E93) else Color(0xFFDBEAFE),
                        fontSize = 14.sp
                    )
                }
            }

            if (tab == 0) {
                Column(Modifier.padding(20.dp)) {
                    OutlinedTextField(
                        value = input, onValueChange = { input = it },
                        placeholder = { Text("在这里输入或粘贴文字（中文或乱码都可以）") },
                        modifier = Modifier.zIndex(-1f).fillMaxWidth().height(110.dp),
                        shape = RoundedCornerShape(if (ios) 22.dp else 16.dp)
                    )
                    Text("长按输入框：粘贴剪贴板文字", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.zIndex(2f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BouncyButton("自动", true, ios, Modifier.weight(1f)) {
                            output = if (Conv.isMojibake(input)) decode(input) else encode(input)
                            setStatus("自动", output, input)
                        }
                        BouncyButton("乱码", false, ios, Modifier.weight(1f)) {
                            output = encode(input); setStatus("乱码", output, input)
                        }
                        BouncyButton("还原", false, ios, Modifier.weight(1f)) {
                            output = decode(input); setStatus("还原", output, input)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.zIndex(2f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BouncyButton(if (lossless) "无损:开" else "无损:关", lossless, ios, Modifier.weight(1f)) {
                            lossless = !lossless
                            status = if (lossless) "无损开：转出的乱码可完整还原" else "无损关：经典乱码样式，个别字可能还原不了"
                        }
                        BouncyButton(if (deep) "深度:开" else "深度:关", deep, ios, Modifier.weight(1f)) {
                            deep = !deep
                            status = if (deep) "深度开：乱码再转一层，更难看懂" else "深度关：只转一层"
                        }
                        BouncyButton(if (styleLatin) "风格:拉丁" else "风格:经典", styleLatin, ios, Modifier.weight(1f)) {
                            styleLatin = !styleLatin
                            status = if (!styleLatin) "经典风格：鎴戜笉鑳 这种" else "拉丁风格：ä¸­æ–‡ 这种，可完整还原"
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = output, onValueChange = { output = it },
                        placeholder = { Text("转换结果显示在这里") },
                        modifier = Modifier.zIndex(-1f).fillMaxWidth().height(110.dp),
                        shape = RoundedCornerShape(if (ios) 22.dp else 16.dp)
                    )
                    Text("长按结果框：复制全部结果", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.zIndex(2f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BouncyButton("粘贴", false, ios, Modifier.weight(1f)) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.let { input = it.toString() }
                        }
                        BouncyButton("复制结果", false, ios, Modifier.weight(1f)) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("result", output))
                            Toast.makeText(context, "已复制结果", Toast.LENGTH_SHORT).show()
                        }
                        BouncyButton("清空", false, ios, Modifier.weight(1f)) { input = ""; output = ""; status = "已清空" }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(status, color = Color(0xFF6B7280), fontSize = 12.sp)
                    Spacer(Modifier.height(22.dp))
                    BouncyButton("开启悬浮窗", true, ios, Modifier.fillMaxWidth()) {
                        if (!Settings.canDrawOverlays(context)) {
                            Toast.makeText(context, "先允许悬浮窗权限，再回来点一次", Toast.LENGTH_LONG).show()
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName))
                            )
                        } else {
                            context.startService(Intent(context, FloatService::class.java))
                            Toast.makeText(context, "悬浮窗已开启，点蓝色小球展开", Toast.LENGTH_SHORT).show()
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    BouncyButton("关闭悬浮窗", false, ios, Modifier.fillMaxWidth()) {
                        context.stopService(Intent(context, FloatService::class.java))
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(
                        "免责声明：本软件完全由 AI 制作。本软件免费提供，按「现状」交付，不作任何明示或默示担保。乱码转换可能造成个别字符丢失或无法还原，重要内容请自行备份。因使用本软件产生的任何损失或纠纷，由使用者自行承担，开发者不承担责任。请勿将本软件用于违法违规用途。\n\n隐私说明：全部本地运行，不联网、不收集、不上传任何数据，输入内容只在你的手机里处理。",
                        color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 18.sp
                    )
                }
            } else {
                Column(Modifier.padding(20.dp)) {
                    Text("设置", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(18.dp))
                    SettingRow(backdrop, ios, "iOS 风格", "关 = Material 3 风格，开 = iOS 风格", ios) { v ->
                        ios = v; prefs.edit().putBoolean("ios", v).apply()
                    }
                    Spacer(Modifier.height(14.dp))
                    SettingRow(backdrop, ios, "液态玻璃", "底部悬浮菜单的玻璃质感开关", glass) { v ->
                        glass = v; prefs.edit().putBoolean("glass", v).apply()
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("开关可以拖拽，带流光轮廓。", color = Color(0xFF94A3B8), fontSize = 13.sp)
                }
            }
        }

        // Glasmio liquid glass bottom bar (same library as MeiloX)
        if (!ios) {
            NavigationBar(
                modifier = Modifier.align(Alignment.BottomCenter),
                containerColor = Color(0xFFF3EDF7)
            ) {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Text("⌂", fontSize = 20.sp) }, label = { Text("主页") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Text("⚙", fontSize = 20.sp) }, label = { Text("设置") }
                )
            }
        } else if (glass) {
            GlasmioNavigationBar(
                items = listOf(
                    GlasmioTabItem(0, "主页", if (tab == 0) SfSymbol.HouseFilled else SfSymbol.House),
                    GlasmioTabItem(1, "设置", SfSymbol.Gearshape)
                ),
                selectedKey = tab,
                onSelected = { tab = it },
                onExpand = {},
                compactProgress = remember { mutableFloatStateOf(0f) },
                compactSize = 56.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = 0.88f }
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            )
        } else {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)
                    .clip(RoundedCornerShape(50)).background(Color(0xFF1E293B)).padding(6.dp)
            ) {
                listOf("主页", "设置").forEachIndexed { i, label ->
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(if (tab == i) Color(0xFF2563EB) else Color.Transparent)
                            .clickable { tab = i }.padding(horizontal = 36.dp, vertical = 12.dp)
                    ) { Text(label, color = Color.White, fontSize = 16.sp) }
                }
            }
        }
    }
        }
    )
}

@Composable
fun SettingRow(backdrop: io.github.neoruaa.glasmio.glass.render.Backdrop, ios: Boolean, name: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(desc, color = Color(0xFF94A3B8), fontSize = 13.sp)
        }
        if (ios) {
            GlasmioSwitch(checked = checked, onCheckedChange = onChange)
        } else {
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}
