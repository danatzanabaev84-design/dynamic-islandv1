package com.islandone.ui

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islandone.data.IslandSettings
import com.islandone.data.SettingsRepository
import com.islandone.overlay.IslandService
import com.islandone.settingsRepo
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(private val app: Application) : AndroidViewModel(app) {

    private val repo: SettingsRepository = app.settingsRepo

    /** null, пока настройки ещё читаются с диска. */
    val settings: StateFlow<IslandSettings?> = repo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setIslandEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                repo.setEnabled(true)
                if (!IslandService.start(app)) repo.setEnabled(false)
            } else {
                repo.setEnabled(false)
                IslandService.stop(app)
            }
        }
    }

    /** Восстанавливает работу сервиса, если система его остановила, а настройка осталась включённой. */
    fun restoreIfNeeded() {
        viewModelScope.launch {
            if (repo.settings.first().enabled) {
                if (Settings.canDrawOverlays(app)) {
                    if (!IslandService.start(app)) repo.setEnabled(false)
                } else {
                    repo.setEnabled(false)
                }
            }
        }
    }

    fun change(action: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch { repo.action() }
    }
}
