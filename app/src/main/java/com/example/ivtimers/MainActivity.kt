package com.example.ivtimers

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        checkOverlayPermission()
    }

    private val overlayPermissionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Settings.canDrawOverlays(this)) startTimerService()
        else Toast.makeText(this, "必须授予悬浮窗权限", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 💡 优化：最外层使用 ScrollView，防止小屏幕手机内容溢出无法滑动
        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B1120")) // 极简深蓝背景层
        }

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 80, 50, 80)
        }

        // --- 1. 页眉 ---
        val headerLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(20, 0, 20, 60)
        }

        val appIconPlaceholder = TextView(this).apply {
            text = "⏱"
            textSize = 24f
            setPadding(0, 0, 20, 0)
        }
        headerLayout.addView(appIconPlaceholder)

        val appNameTitle = TextView(this).apply {
            text = "监管者辅助技能计时器"
            textSize = 22f
            setTextColor(Color.WHITE)
            paint.isFakeBoldText = true
        }
        headerLayout.addView(appNameTitle)
        rootLayout.addView(headerLayout)

        // --- 2. 设置面板卡片 ---
        val settingsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 60, 50, 60)

            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 30f
                setColor(Color.parseColor("#1E293B"))
            }

            val marginParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(20, 0, 20, 0) }
            layoutParams = marginParams
        }

        val cardTitle = TextView(this).apply {
            text = "悬浮窗自定义"
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 18f
            paint.isFakeBoldText = true
            setPadding(0, 0, 0, 40)
        }
//        settingsCard.addView(cardTitle)
//
//        addSettingSlider(settingsCard, "透明度 (Opacity)", 100) { progress ->
//            sendSettingsUpdate(opacity = progress / 100f)
//        }
//        addSettingSlider(settingsCard, "大小缩放 (Scale)", 50) { progress ->
//            sendSettingsUpdate(scale = 0.5f + (progress / 100f))
//        }
//        rootLayout.addView(settingsCard)

        // --- 3. 核心：发光大圆按钮 ---
        val buttonContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER
                topMargin = 120
                bottomMargin = 80
            }
        }

        val outerGlowSize = (resources.displayMetrics.density * 200).toInt()
        val outerGlow = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#263B82F6"))
            }
        }
        buttonContainer.addView(outerGlow, FrameLayout.LayoutParams(outerGlowSize, outerGlowSize).apply { gravity = Gravity.CENTER })

        val innerButtonSize = (resources.displayMetrics.density * 110).toInt()
        val innerButton = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(Color.parseColor("#60A5FA"), Color.parseColor("#3B82F6"))
                orientation = GradientDrawable.Orientation.TL_BR
            }
            setOnClickListener { checkPermissionsAndStart() }
        }

        val btnIcon = TextView(this).apply {
            text = "⚡"
            textSize = 28f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 10)
        }
        val btnText = TextView(this).apply {
            text = "启动"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            paint.isFakeBoldText = true
        }
        innerButton.addView(btnIcon)
        innerButton.addView(btnText)

        buttonContainer.addView(innerButton, FrameLayout.LayoutParams(innerButtonSize, innerButtonSize).apply { gravity = Gravity.CENTER })
        rootLayout.addView(buttonContainer)

        // --- 4. 💡 新增：操作说明文本卡片 ---
        val instructionCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 50, 50, 50)

            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 25f
                setColor(Color.parseColor("#151E2D")) // 比设置卡片稍微深一点，拉开层次感
            }

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(20, 0, 20, 40) }
        }

        val instructionTitle = TextView(this).apply {
            text = "操作指南"
            setTextColor(Color.parseColor("#94A3B8")) // 浅蓝灰色
            textSize = 14f
            paint.isFakeBoldText = true
            setPadding(0, 0, 0, 30)
        }
        instructionCard.addView(instructionTitle)

        // 统一说明文本的样式和内容
        val instructions = listOf(
            "单击：选择辅助技能",
            "上划：底牌切换技能",
            "拖拽：调整浮窗位置",
            "长按 (0.6秒)：重置计时器",
            "长按 (1.5秒)：关闭悬浮窗",
            "单击-上划-长按为一局游戏全流程"
        )

        for (text in instructions) {
            val line = TextView(this).apply {
                this.text = text
                setTextColor(Color.parseColor("#CBD5E1")) // 柔和的亮灰色，适合长篇阅读
                textSize = 14f
                setPadding(0, 0, 0, 20)
                setLineSpacing(0f, 1.2f) // 增加行高
            }
            instructionCard.addView(line)
        }

        rootLayout.addView(instructionCard)

        // 绑定视图
        scrollView.addView(rootLayout)
        setContentView(scrollView)
    }

    private fun addSettingSlider(parent: LinearLayout, title: String, defaultProgress: Int, onProgressChanged: (Int) -> Unit) {
        val label = TextView(this).apply {
            text = title
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 14f
            setPadding(10, 20, 0, 10)
        }
        parent.addView(label)

        val seekBar = SeekBar(this).apply {
            max = 100
            progress = defaultProgress

            val blueColorList = ColorStateList.valueOf(Color.parseColor("#3B82F6"))
            progressTintList = blueColorList
            thumbTintList = blueColorList

            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) onProgressChanged(progress)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        parent.addView(seekBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = 30
        })
    }

    private fun sendSettingsUpdate(opacity: Float? = null, scale: Float? = null) {
        val intent = Intent("com.example.ivtimers.UPDATE_SETTINGS")
        opacity?.let { intent.putExtra("OPACITY", it) }
        scale?.let { intent.putExtra("SCALE", it) }
        sendBroadcast(intent)
    }

    private fun checkPermissionsAndStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        checkOverlayPermission()
    }

    private fun checkOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            startTimerService()
        } else {
            Toast.makeText(this, "请在设置中允许显示在其他应用上层", Toast.LENGTH_SHORT).show()
            overlayPermissionLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
    }

    private fun startTimerService() {
        val intent = Intent(this, FloatingTimerService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
    }
}