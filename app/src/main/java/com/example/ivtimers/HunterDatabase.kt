package com.example.ivtimers

object HunterDatabase {

    // 存放所有监管者数据的列表
    val hunterList = listOf(
        // 非充能型典型代表
        Hunter(
            id = "bloody_queen",
            name = "红夫人",
            tier1CdMillis = 15000L, // 水镜一阶15秒
            tier2CdMillis = 12000L, // 水镜二阶12秒
            tier2Logic = Tier2Logic.PROPORTIONAL,
            maxCharges = 1,
            iconColor = "#CC333333" // 稍深一点的占位色
        ),

        // 充能型典型代表 (模拟雕刻家雕像机制)
        Hunter(
            id = "sculptor",
            name = "雕刻家",
            tier1CdMillis = 16000L, // 模拟一阶充能需要16秒
            tier2CdMillis = 11000L, // 模拟二阶充能需要11秒
            tier2Logic = Tier2Logic.PROPORTIONAL, // 升二阶后充能速度加快
            maxCharges = 8,        // 最大充能8道
            iconColor = "#CC555555"
        )
    )

    fun getHunterByName(name: String): Hunter? {
        return hunterList.find { it.name == name }
    }
}