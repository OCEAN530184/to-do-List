package com.example.todo.data

import android.content.Context

data class Settings(
    val name: String = "",
    val theme: String = "GARDEN",
    val customColor: Long = 0xFF7DA3D6L,
    val bgColor: Long = 0L,
    val footerColor: Long = 0L,
    val buttonColor: Long = 0L,
    val textColor: Long = 0L,
    val pointColor: Long = 0L,
    val notifOn: Boolean = true,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
    val soundKind: String = "NOTIFICATION",
    val lead: Int = 10,
    val minPriority: Int = 4,
    val snooze: Int = 0,
    val morningOn: Boolean = true,
    val morningTime: String = "09:00",
    val eveningOn: Boolean = false,
    val eveningTime: String = "21:00",
    val dndOn: Boolean = false,
    val dndStart: String = "22:00",
    val dndEnd: String = "07:00"
)

class SettingsStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): Settings {
        // 토마토 텃밭 디자인을 처음 한 번 기본 테마로 적용합니다.
        if (!sp.getBoolean("garden_v1", false)) {
            sp.edit()
                .putString("theme", "GARDEN")
                .putLong("bgColor", 0L).putLong("footerColor", 0L)
                .putLong("buttonColor", 0L).putLong("textColor", 0L).putLong("pointColor", 0L)
                .putBoolean("garden_v1", true)
                .apply()
        }
        val d = Settings()
        return Settings(
            name = sp.getString("name", d.name) ?: d.name,
            theme = sp.getString("theme", d.theme) ?: d.theme,
            customColor = sp.getLong("customColor", d.customColor),
            bgColor = sp.getLong("bgColor", d.bgColor),
            footerColor = sp.getLong("footerColor", d.footerColor),
            buttonColor = sp.getLong("buttonColor", d.buttonColor),
            textColor = sp.getLong("textColor", d.textColor),
            pointColor = sp.getLong("pointColor", d.pointColor),
            notifOn = sp.getBoolean("notifOn", d.notifOn),
            sound = sp.getBoolean("sound", d.sound),
            vibrate = sp.getBoolean("vibrate", d.vibrate),
            soundKind = sp.getString("soundKind", d.soundKind) ?: d.soundKind,
            lead = sp.getInt("lead", d.lead),
            minPriority = sp.getInt("minPriority", d.minPriority),
            snooze = sp.getInt("snooze", d.snooze),
            morningOn = sp.getBoolean("morningOn", d.morningOn),
            morningTime = sp.getString("morningTime", d.morningTime) ?: d.morningTime,
            eveningOn = sp.getBoolean("eveningOn", d.eveningOn),
            eveningTime = sp.getString("eveningTime", d.eveningTime) ?: d.eveningTime,
            dndOn = sp.getBoolean("dndOn", d.dndOn),
            dndStart = sp.getString("dndStart", d.dndStart) ?: d.dndStart,
            dndEnd = sp.getString("dndEnd", d.dndEnd) ?: d.dndEnd
        )
    }

    fun save(s: Settings) {
        sp.edit()
            .putString("name", s.name)
            .putString("theme", s.theme)
            .putLong("customColor", s.customColor)
            .putLong("bgColor", s.bgColor)
            .putLong("footerColor", s.footerColor)
            .putLong("buttonColor", s.buttonColor)
            .putLong("textColor", s.textColor)
            .putLong("pointColor", s.pointColor)
            .putBoolean("notifOn", s.notifOn)
            .putBoolean("sound", s.sound)
            .putBoolean("vibrate", s.vibrate)
            .putString("soundKind", s.soundKind)
            .putInt("lead", s.lead)
            .putInt("minPriority", s.minPriority)
            .putInt("snooze", s.snooze)
            .putBoolean("morningOn", s.morningOn)
            .putString("morningTime", s.morningTime)
            .putBoolean("eveningOn", s.eveningOn)
            .putString("eveningTime", s.eveningTime)
            .putBoolean("dndOn", s.dndOn)
            .putString("dndStart", s.dndStart)
            .putString("dndEnd", s.dndEnd)
            .apply()
    }
}
