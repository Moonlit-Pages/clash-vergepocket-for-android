package io.github.moonlitpages.vergepocket.region

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import io.github.moonlitpages.vergepocket.VergePocketApp

/** Manual DI boundary for RegionViewModel (app + SettingsStore). */
class RegionViewModelFactory(private val app: VergePocketApp) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RegionViewModel::class.java)) {
            return RegionViewModel(app) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
