package com.example.ivtimers

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.CountDownTimer
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlin.math.abs

class FloatingTimerService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: FrameLayout
    private lateinit var layoutParams: WindowManager.LayoutParams

    private lateinit var iconView: ImageView
    private lateinit var sweepTimerView: SweepTimerView
    private lateinit var centerTextView: TextView

    private var menuView: View? = null
    private val handler = Handler(Looper.getMainLooper())
    private var countDownTimer: CountDownTimer? = null

    private var baseSizeDp = 60f
    private var floatingViewSizePx = 0
    private var screenWidth = 0
    private var screenHeight = 0

    // 💡 删除了 isPositionLocked，现在随时可以拖拽
    private var currentTrait: Trait? = null
    private var timeRemainingMillis = 0L

    private val settingsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "com.example.ivtimers.UPDATE_SETTINGS") {
                val opacity = intent.getFloatExtra("OPACITY", 1f)
                val scale = intent.getFloatExtra("SCALE", 1f)
                updateFloatingViewAppearance(opacity, scale)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()

        val metrics = resources.displayMetrics
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels

        val filter = IntentFilter("com.example.ivtimers.UPDATE_SETTINGS")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(settingsReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(settingsReceiver, filter)
        }

        showFloatingWindow()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingWindow() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        floatingViewSizePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, baseSizeDp, resources.displayMetrics).toInt()

        floatingView = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC333333"))
            }
        }

        iconView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(android.R.drawable.ic_menu_help)
            val p = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 10f, resources.displayMetrics).toInt()
            setPadding(p, p, p, p)
        }
        floatingView.addView(iconView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        sweepTimerView = SweepTimerView(this)
        floatingView.addView(sweepTimerView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        centerTextView = TextView(this).apply {
            text = ""; setTextColor(Color.WHITE); textSize = 22f; gravity = Gravity.CENTER
            setShadowLayer(5f, 0f, 0f, Color.BLACK)
        }
        floatingView.addView(centerTextView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        layoutParams = WindowManager.LayoutParams(
            floatingViewSizePx, floatingViewSizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START; x = 100; y = 300
        }

        floatingView.setOnTouchListener(object : View.OnTouchListener {
            private var initialX: Int = 0; private var initialY: Int = 0
            private var initialTouchX: Float = 0f; private var initialTouchY: Float = 0f

            private var touchStartTime: Long = 0
            private var isLongPressed = false
            private var isDestroyedByHold = false // 💡 新增：标记是否已被超长按销毁

            // 0.6秒触发重置
            private val longPressRunnable = Runnable {
                isLongPressed = true
                resetToIdleState()
            }

            // 💡 新增：1.5秒触发彻底关闭
            private val destroyRunnable = Runnable {
                isDestroyedByHold = true
                
                stopSelf() // 停止 Service，会自动触发 onDestroy 移除悬浮窗
            }

            override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                if (event == null) return false
                if (menuView != null) return true

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = layoutParams.x; initialY = layoutParams.y
                        initialTouchX = event.rawX; initialTouchY = event.rawY
                        touchStartTime = System.currentTimeMillis()

                        isLongPressed = false
                        isDestroyedByHold = false

                        // 💡 按下时同时启动两个倒计时
                        handler.postDelayed(longPressRunnable, 600)
                        handler.postDelayed(destroyRunnable, 1500)
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - initialTouchX; val dy = event.rawY - initialTouchY
                        if (abs(dx) > 15 || abs(dy) > 15) {
                            // 💡 只要移动超过阈值，立刻取消所有长按判定
                            handler.removeCallbacks(longPressRunnable)
                            handler.removeCallbacks(destroyRunnable)

                            // 💡 随时可以拖拽
                            layoutParams.x = initialX + dx.toInt()
                            layoutParams.y = initialY + dy.toInt()
                            windowManager.updateViewLayout(floatingView, layoutParams)
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        // 手指抬起，取消所有长按判定
                        handler.removeCallbacks(longPressRunnable)
                        handler.removeCallbacks(destroyRunnable)

                        // 如果已经被长按/超长按处理过了，直接结束
                        if (isDestroyedByHold || isLongPressed) return true

                        val touchDuration = System.currentTimeMillis() - touchStartTime
                        val dx = event.rawX - initialTouchX; val dy = event.rawY - initialTouchY

                        if (abs(dx) < 15 && abs(dy) < 15) {
                            // --- 单击逻辑 ---
                            if (currentTrait == null) {
                                // 未选技能时：弹出初始菜单
                                showTraitSelectionMenu(isSwitching = false)
                            } else if (countDownTimer == null) {
                                // 已选技能且不在CD中：开始倒计时
                                startCdRing(currentTrait!!.cdMillis)
                            }
                        } else {
                            // --- 滑动逻辑 ---
                            // 判断是否为快速上划 (仅在已选技能时生效)
                            if (currentTrait != null && dy < -80 && abs(dy) > abs(dx) && touchDuration < 500) {

                                // 💡 核心优化：是上滑动作！先把悬浮窗瞬间“弹回”原位！
                                layoutParams.x = initialX
                                layoutParams.y = initialY
                                windowManager.updateViewLayout(floatingView, layoutParams)

                                // 弹出底牌切换菜单
                                showTraitSelectionMenu(isSwitching = true)
                            }
                            // 如果只是普通拖拽，什么都不用做，让它安静地停在新位置即可
                        }
                        return true
                    }
                }
                return false
            }
        })
        windowManager.addView(floatingView, layoutParams)
    }

    private fun updateFloatingViewAppearance(opacity: Float, scale: Float) {
        if (!::floatingView.isInitialized) return
        floatingView.alpha = opacity
        val newSizeDp = baseSizeDp * scale
        floatingViewSizePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, newSizeDp, resources.displayMetrics).toInt()
        layoutParams.width = floatingViewSizePx
        layoutParams.height = floatingViewSizePx
        windowManager.updateViewLayout(floatingView, layoutParams)
    }

    private fun showTraitSelectionMenu(isSwitching: Boolean) {
        if (menuView != null) return

        val overlayContainer = FrameLayout(this).apply { setOnClickListener { closeMenu() } }

        val menuContainer = GridLayout(this).apply {
            columnCount = 3
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 12f, resources.displayMetrics)
                setColor(Color.parseColor("#CC333333"))
            }
            setOnClickListener { }
        }

        TraitDatabase.traitList.forEach { trait ->
            val itemLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(20, 30, 20, 30)
                addView(ImageView(this@FloatingTimerService).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 45f, resources.displayMetrics).toInt(),
                        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 45f, resources.displayMetrics).toInt()
                    )
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageResource(trait.iconRes)
                })
                addView(TextView(this@FloatingTimerService).apply {
                    text = trait.name; setTextColor(Color.WHITE); textSize = 12f; gravity = Gravity.CENTER; setPadding(0, 8, 0, 0)
                })
                setOnClickListener {
                    applyTraitSelection(trait, isSwitching)
                    closeMenu()
                }
            }
            menuContainer.addView(itemLayout)
        }

        val menuMarginPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 10f, resources.displayMetrics).toInt()
        var targetX = layoutParams.x
        var targetY = layoutParams.y + floatingViewSizePx + menuMarginPx

        if (targetY + 600 > screenHeight) targetY = layoutParams.y - 600 - menuMarginPx
        if (targetX + 600 > screenWidth) targetX = screenWidth - 600
        if (targetX < 0) targetX = 0

        val gridParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.START; leftMargin = targetX; topMargin = targetY
        }
        overlayContainer.addView(menuContainer, gridParams)

        val overlayWindowParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        windowManager.addView(overlayContainer, overlayWindowParams)
        menuView = overlayContainer
    }

    private fun closeMenu() {
        menuView?.let { windowManager.removeView(it); menuView = null }
    }

    private fun applyTraitSelection(newTrait: Trait, isSwitching: Boolean) {
        val oldTrait = currentTrait
        currentTrait = newTrait
        iconView.setImageResource(newTrait.iconRes)
        centerTextView.text = ""

        if (isSwitching && oldTrait != null) {
            if (countDownTimer != null) {
                val ratio = newTrait.cdMillis.toDouble() / oldTrait.cdMillis.toDouble()
                val newRemainingMillis = (timeRemainingMillis * ratio).toLong()
                
                startCdRing(newRemainingMillis, newTrait.cdMillis)
            } else {
                
            }
        } else {
            
            startCdRing(newTrait.cdMillis)
        }
    }

    private fun startCdRing(remainingMillis: Long, totalCdMillis: Long = remainingMillis) {
        countDownTimer?.cancel()
        centerTextView.alpha = 1f

        countDownTimer = object : CountDownTimer(remainingMillis, 50) {
            override fun onTick(millisUntilFinished: Long) {
                timeRemainingMillis = millisUntilFinished
                val ratio = millisUntilFinished.toFloat() / totalCdMillis.toFloat()
                sweepTimerView.progress = ratio
                centerTextView.text = Math.ceil(millisUntilFinished / 1000.0).toInt().toString()
            }
            override fun onFinish() {
                countDownTimer = null; sweepTimerView.progress = 0f; timeRemainingMillis = 0
                centerTextView.text = ""; centerTextView.alpha = 0f
            }
        }.start()
    }

    private fun resetToIdleState() {
        countDownTimer?.cancel(); countDownTimer = null
        currentTrait = null; timeRemainingMillis = 0
        iconView.setImageResource(android.R.drawable.ic_menu_help)
        sweepTimerView.progress = 0f
        centerTextView.text = ""; centerTextView.alpha = 1f
        closeMenu()
        
    }

    private fun startForegroundNotification() {
        val channelId = "hunter_timer_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(channelId, "第五人格计时器服务", NotificationManager.IMPORTANCE_LOW)
            )
        }
        startForeground(1, NotificationCompat.Builder(this, channelId)
            .setContentTitle("第五人格辅助技能计时器")
            .setContentText("悬浮窗正在后台运行...")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(settingsReceiver)
        countDownTimer?.cancel()
        closeMenu()
        if (::floatingView.isInitialized) windowManager.removeView(floatingView)
    }
}

class SweepTimerView(context: Context) : View(context) {
    private val paint = Paint().apply {
        color = Color.parseColor("#B3000000")
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    var progress: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (progress > 0) {
            val sweepAngle = 360f * progress
            canvas.drawArc(0f, 0f, width.toFloat(), height.toFloat(), -90f, sweepAngle, true, paint)
        }
    }
}