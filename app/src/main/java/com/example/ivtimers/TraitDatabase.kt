package com.example.ivtimers

object TraitDatabase {
    // 录入全辅助技能数据，并绑定真实的图片资源
    val traitList = listOf(
        Trait("blink", "闪现", 150000L, R.drawable.ic_blink),
        Trait("teleport", "传送", 100000L, R.drawable.ic_teleport),
        Trait("excitement", "兴奋", 100000L, R.drawable.ic_excitement),
        Trait("patroller", "巡视者", 90000L, R.drawable.ic_patroller),
        Trait("listen", "聆听", 80000L, R.drawable.ic_listener),
        Trait("abnormal", "失常", 90000L, R.drawable.ic_abnormal),
        Trait("peeper", "窥视者", 30000L, R.drawable.ic_peeper), // 窥视者按一道充能算
        Trait("shift", "移形", 100000L, R.drawable.ic_shift)
    )

    fun getTraitByName(name: String): Trait? {
        return traitList.find { it.name == name }
    }
}