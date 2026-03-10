package com.example.ivtimers

// 定义二阶技能的折算逻辑类型
enum class Tier2Logic {
    PROPORTIONAL, // 比例缩减（按当前剩余百分比缩小，如红夫人）
    UNCHANGED     // 无变化（二阶技能不改变主技能CD，主要强化其他效果，如红蝶、小丑、宿伞）
}

// 监管者数据实体类
data class Hunter(
    val id: String,              // 唯一英文标识
    val name: String,            // 中文名称（用于UI展示）

    // 一阶基础属性
    val tier1CdMillis: Long,     // 一阶基础CD（充能型为充能一道的CD）(毫秒)
    val maxCharges: Int,         // 最大充能次数 (非充能型设为 1)

    // 二阶变化
    val tier2CdMillis: Long,     // 二阶CD (毫秒)
    val tier2Logic: Tier2Logic,  // 升二阶时的逻辑（CD缩减 vs CD不变）

    // UI 配置（后续Phase 3可以替换为真正的图片路径）
    val iconColor: String = "#CCAAAAAA" // 默认半透明灰色作为图标占位符
) {
    // 助手属性：判断是否是充能型
    val isChargeBased: Boolean = maxCharges > 1
}