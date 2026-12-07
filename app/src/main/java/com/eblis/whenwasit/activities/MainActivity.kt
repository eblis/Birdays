package com.eblis.whenwasit.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.lifecycleScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import com.eblis.whenwasit.ads.Ads
import com.eblis.whenwasit.ads.Consent
import com.eblis.whenwasit.ads.InterstitialAds
import com.eblis.whenwasit.appContainer
import com.eblis.whenwasit.data.model.Person
import com.eblis.whenwasit.notifications.BackgroundWork
import com.eblis.whenwasit.ui.Extras
import com.eblis.whenwasit.ui.navigation.AppNavigation
import com.eblis.whenwasit.ui.navigation.Detail
import com.eblis.whenwasit.ui.navigation.Home
import com.eblis.whenwasit.ui.theme.BirdaysTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * The only activity; every screen is a Navigation 3 destination.
 * Launcher activity, so the class name stays (it's in the manifest and users' shortcuts).
 */
class MainActivity : AppCompatActivity() {

    private val container by lazy { appContainer }
    private val interstitial by lazy { InterstitialAds(this) }

    /** A person to show, from a notification or a widget row. */
    private val openRequests = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // on a fresh start only; after a recreate the saved back stack already has it
        if (savedInstanceState == null) openRequests.value = recordId(intent)

        lifecycleScope.launch {
            val settings = container.settings.current()
            container.alarmScheduler.schedule(settings)
            // kept by WorkManager across restarts, updates and reboots; this only (re)creates it
            BackgroundWork.scheduleContactsImport(this@MainActivity, settings.automaticImport)
        }

        // Ads only after the consent check allows them
        Consent.gather(this)
        lifecycleScope.launch {
            Consent.canRequestAds.first { it }
            Ads.initialize(this@MainActivity)
            val settings = container.settings.current()
            if (settings.interstitialAds && settings.lastInterstitialShown != LocalDate.now()) interstitial.preload()
        }

        setContent {
            BirdaysTheme {
                val backStack = rememberNavBackStack(Home)
                LaunchedEffect(Unit) {
                    openRequests.collect { id ->
                        if (id != null) {
                            // details on top of the main screen, whatever was open before
                            backStack.retainAll { it == Home }
                            backStack.add(Detail(id))
                            openRequests.value = null
                        }
                    }
                }
                AppNavigation(backStack, openPerson = { person -> openPerson(person) { backStack.add(it) } }, onExit = ::finish)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        recordId(intent)?.let { openRequests.value = it }
    }

    private fun recordId(intent: Intent?): Long? = intent?.getLongExtra(Extras.RECORD_ID, 0)?.takeIf { it > 0 }

    /** Opens the details, after the daily interstitial if one is due and ready. */
    private fun openPerson(person: Person, navigate: (NavKey) -> Unit) {
        val open = { navigate(Detail(person.id)) }
        lifecycleScope.launch {
            val settings = container.settings.current()
            val today = LocalDate.now()
            val adAllowed = Consent.canRequestAds.value && settings.interstitialAds && settings.lastInterstitialShown != today
            if (adAllowed && interstitial.show(this@MainActivity, open)) {
                container.settings.setLastInterstitialShown(today)
            } else {
                open()
            }
        }
    }

    companion object {
        /** Opens a person's details, from notifications and the widget. */
        fun openPersonIntent(context: Context, recordId: Long? = null): Intent =
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .apply { if (recordId != null) putExtra(Extras.RECORD_ID, recordId) }
    }
}
