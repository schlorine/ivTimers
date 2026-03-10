package com.example.ivtimers

// 辅助技能数据实体类
data class Trait(
    val id: String,
    val name: String,
    val cdMillis: Long,
    // 💡 新增：保存图片的资源ID (例如 R.drawable.blink)
    val iconRes: Int
)