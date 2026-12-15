package com.amxdd.gbkconv

import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import androidx.compose.ui.draw.shadow

/**
 * Floating window as a Compose overlay so its buttons are the real
 * GlasmioButton (via the shared BouncyButton), not hand-drawn gradients.
 * No FLAG_BLUR_BEHIND / no full-screen blur.
 */
class FloatService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val store = ViewModelStore()
    override val viewModelStore: ViewModelStore get() = store

    private val savedStateController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: ComposeView? = null
    private lateinit var bubbleLp: WindowManager.LayoutParams
    private lateinit var panelLp: WindowManager.LayoutParams
    private var iosStyle = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        iosStyle = getSharedPreferences("ui", MODE_PRIVATE).getBoolean("ios", false)
        showBubble()
    }

    override fun onDestroy() {
        hidePanel()
        bubble?.let { runCatching { wm.removeView(it) } }
        bubble = null
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    private fun showBubble() {
        if (bubble != null) return
        val tv = TextView(this).apply {
            text = "乱"
            setTextColor(android.graphics.Color.WHITE)
            textSize = 20f
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF38BDF8.toInt(), 0xFF2563EB.toInt(), 0xFF7C3AED.toInt())
            ).apply { cornerRadius = 999f }
        }
        bubbleLp = WindowManager.LayoutParams(
            150, 150,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 20; y = 400
        }
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = bubbleLp.x; startY = bubbleLp.y; moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt(); val dy = (e.rawY - downY).toInt()
                    if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) moved = true
                    bubbleLp.x = startX + dx; bubbleLp.y = startY + dy
                    wm.updateViewLayout(tv, bubbleLp)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) showPanel()
                    true
                }
                else -> false
            }
        }
        bubble = tv
        wm.addView(tv, bubbleLp)
    }

    private fun showPanel() {
        if (panel != null) return
        val widthPx = resources.displayMetrics.widthPixels
        val panelW = (widthPx * 0.92f).toInt()
        panelLp = WindowManager.LayoutParams(
            panelW, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (widthPx - panelW) / 2; y = 260
        }
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@FloatService)
            setViewTreeViewModelStoreOwner(this@FloatService)
            setViewTreeSavedStateRegistryOwner(this@FloatService)
            setContent {
                GlasmioTheme {
                  // GlasmioButton's default backdrop param reads
                  // LocalGlassBackdrop.current, which error()s when no
                  // GlasmioBackdropHost/Provider is present (the main
                  // activity has a Host; this overlay did not -> crash on
                  // panel open). Buttons use sampleBackdrop=false, so an
                  // empty backdrop is enough and cannot recurse.
                  GlasmioBackdropProvider(emptyBackdrop()) {
                    FloatPanel(
                        ios = iosStyle,
                        onDragTitle = { dx, dy ->
                            panelLp.x += dx.toInt(); panelLp.y += dy.toInt()
                            panel?.let { runCatching { wm.updateViewLayout(it, panelLp) } }
                        },
                        onClose = { hidePanel() },
                        onStop = { stopSelf() }
                    )
                  }
                }
            }
        }
        panel = composeView
        wm.addView(composeView, panelLp)
        bubble?.visibility = View.GONE
    }

    private fun hidePanel() {
        panel?.let { runCatching { wm.removeView(it) } }
        panel = null
        bubble?.visibility = View.VISIBLE
    }
}

@Composable
private fun FloatPanel(
    ios: Boolean,
    onDragTitle: (Float, Float) -> Unit,
    onClose: () -> Unit,
    onStop: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var lossless by remember { mutableStateOf(true) }
    var deep by remember { mutableStateOf(false) }
    var styleLatin by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("长按输入框=粘贴 · 长按结果框=复制全部 · 拖标题栏移动") }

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
    fun paste() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        if (cm.hasPrimaryClip() && (cm.primaryClip?.itemCount ?: 0) > 0) {
            cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.let { input = it.toString() }
        }
    }
    fun copyResult() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("result", output))
        Toast.makeText(context, "已复制结果", Toast.LENGTH_SHORT).show()
    }

    val panelShape = RoundedCornerShape(28.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(panelShape)
            .background(
                if (ios) Brush.linearGradient(
                    listOf(Color(0xF2F8FAFF), Color(0xE6E0F2FE), Color(0xD9EDE9FE))
                ) else Brush.linearGradient(listOf(Color(0xFFF2F2F7), Color(0xFFF2F2F7)))
            )
            .border(1.dp, Color(0xCCFFFFFF), panelShape)
    ) {
        // Title bar (drag to move) + white circular glass close
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF7C3AED))))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDragTitle(dragAmount.x, dragAmount.y)
                    }
                }
                .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "GBK / UTF-8 乱码转换器",
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (ios) {
                // White circular liquid-glass close button (Glasmio icon
                // button: CircleShape glass surface, soft shadow, dark ✕),
                // like the reference floating back button.
                GlasmioIconButton(
                    onClick = onClose,
                    modifier = Modifier.shadow(8.dp, CircleShape),
                    sampleBackdrop = false,
                    size = 40.dp
                ) { Text("✕", color = Color(0xFF111827), fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center)) }
            } else {
                Box(
                    Modifier.size(40.dp).shadow(6.dp, CircleShape).clip(CircleShape)
                        .background(Color.White)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) { Text("✕", color = Color(0xFF111827), fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }

        Column(Modifier.padding(14.dp)) {
            FloatEditText(
                value = input, hint = "在这里输入或粘贴文字（中文或乱码都可以）",
                onValueChange = { input = it },
                onLongClick = { paste(); Toast.makeText(context, "已粘贴", Toast.LENGTH_SHORT).show() }
            )
            Text("↑ 长按输入框：把剪贴板里的文字粘贴进来", color = Color(0xFF9CA3AF), fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))
            FloatEditText(
                value = output, hint = "转换结果显示在这里",
                onValueChange = { output = it },
                onLongClick = { copyResult() }
            )
            Text("↑ 长按结果框：复制全部结果文字", color = Color(0xFF9CA3AF), fontSize = 11.sp)
            Spacer(Modifier.height(12.dp))

            // Real Glasmio buttons in iOS style (BouncyButton -> GlasmioButton,
            // sampleBackdrop=false, no backdrop sampling in the overlay);
            // Material3 buttons, no bounce, in MD3 style.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BouncyButton("自动", true, ios, Modifier.weight(1f), fontSize = 12.sp, small = true) {
                    output = if (Conv.isMojibake(input)) decode(input) else encode(input)
                    setStatus("自动", output, input)
                }
                BouncyButton("乱码", false, ios, Modifier.weight(1f), fontSize = 12.sp, small = true) {
                    output = encode(input); setStatus("乱码", output, input)
                }
                BouncyButton("还原", false, ios, Modifier.weight(1f), fontSize = 12.sp, small = true) {
                    output = decode(input); setStatus("还原", output, input)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BouncyButton(if (lossless) "无损:开" else "无损:关", lossless, ios, Modifier.weight(1f), fontSize = 12.sp, small = true) {
                    lossless = !lossless
                    status = if (lossless) "无损开：转出的乱码可完整还原" else "无损关：经典乱码样式，个别字可能还原不了"
                }
                BouncyButton(if (deep) "深度:开" else "深度:关", deep, ios, Modifier.weight(1f), fontSize = 12.sp, small = true) {
                    deep = !deep
                    status = if (deep) "深度开：乱码再转一层，更难看懂" else "深度关：只转一层"
                }
                BouncyButton(if (styleLatin) "风格:拉丁" else "风格:经典", styleLatin, ios, Modifier.weight(1f), fontSize = 12.sp, small = true) {
                    styleLatin = !styleLatin
                    status = if (!styleLatin) "经典风格：鎴戜笉鑳 这种" else "拉丁风格：ä¸­æ–‡ 这种，可完整还原"
                }
                BouncyButton("复制", false, ios, Modifier.weight(1f), fontSize = 12.sp, small = true) { copyResult() }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BouncyButton("粘贴", false, ios, Modifier.weight(1f), fontSize = 12.sp, small = true) { paste() }
                BouncyButton("清空", false, ios, Modifier.weight(1f), fontSize = 12.sp, small = true) {
                    input = ""; output = ""; status = "已清空"
                }
                BouncyButton("关闭悬浮窗", false, ios, Modifier.weight(1f), fontSize = 12.sp, small = true) { onStop() }
            }
            Spacer(Modifier.height(10.dp))
            Text(status, color = Color(0xFF6B7280), fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "免责声明：本软件完全由 AI 制作。本软件免费提供，按「现状」交付，不作任何明示或默示担保。乱码转换可能造成个别字符丢失或无法还原，重要内容请自行备份。因使用本软件产生的任何损失或纠纷，由使用者自行承担，开发者不承担责任。请勿将本软件用于违法违规用途。",
                color = Color(0xFF9CA3AF), fontSize = 10.sp, lineHeight = 14.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "隐私说明：全部本地运行，不联网、不收集、不上传任何数据，输入内容只在你的手机里处理。",
                color = Color(0xFF9CA3AF), fontSize = 10.sp, lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun FloatEditText(
    value: String,
    hint: String,
    onValueChange: (String) -> Unit,
    onLongClick: () -> Unit
) {
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(84.dp),
        factory = { ctx ->
            EditText(ctx).apply {
                setHint(hint)
                minLines = 3
                gravity = Gravity.TOP
                setPadding(36, 28, 36, 28)
                background = GradientDrawable().apply {
                    setColor(0xE6FFFFFF.toInt())
                    cornerRadius = 56f
                    setStroke(2, 0xCCFFFFFF.toInt())
                }
                setOnLongClickListener { currentOnLongClick(); true }
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        val t = s?.toString() ?: ""
                        if (t != currentValue) currentOnValueChange(t)
                    }
                })
            }
        },
        update = { et ->
            if (et.text.toString() != value) {
                et.setText(value)
                et.setSelection(et.text.length)
            }
        }
    )
}
