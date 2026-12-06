package com.islandone

import android.app.Application
import android.content.Context
import com.islandone.data.SettingsRepository

class IslandApp : Application() {
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
}

/** Доступ к единственному репозиторию настроек из любого Context. */
val Context.settingsRepo: SettingsRepository
    get() = (applicationContext as IslandApp).settingsRepository
