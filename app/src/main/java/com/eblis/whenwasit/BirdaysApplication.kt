package com.eblis.whenwasit

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.eblis.whenwasit.data.settings.ThemeMode
import kotlinx.coroutines.runBlocking

class BirdaysApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Applied before the first activity so it doesn't flash in the wrong theme.
        // Settings are a small local file; the first read also imports the old preferences.
        applyTheme(runBlocking { container.settings.current().themeMode })
    }

    companion object {
        fun applyTheme(mode: ThemeMode) {
            AppCompatDelegate.setDefaultNightMode(
                when (mode) {
                    ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                    ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                },
            )
        }
    }
}
