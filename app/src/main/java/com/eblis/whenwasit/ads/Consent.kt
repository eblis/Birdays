package com.eblis.whenwasit.ads

import android.app.Activity
import android.util.Log
import com.eblis.whenwasit.BuildConfig
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ad consent through Google's User Messaging Platform (GDPR and similar laws). Ads are only
 * requested when [canRequestAds] is true. The consent message itself is configured in the
 * AdMob console (Privacy & messaging).
 */
object Consent {
    private const val TAG = "WhenWasIt::Consent"

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    /** True where the law requires a way to change the choice later (shown in Settings). */
    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    /** Checks for updated requirements and shows the consent form when needed; call on each start. */
    fun gather(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(
            activity,
            requestParameters(activity),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent form: ${error.message}")
                    update(info)
                }
            },
            { error ->
                Log.w(TAG, "Consent info update failed: ${error.message}")
                update(info)
            },
        )
        // a choice made in an earlier session lets ads load right away
        update(info)
    }

    /**
     * Debug builds act as if the device were in the EEA (on any device, not only registered test
     * devices), so the consent form can be tested from anywhere. Release builds use the real location.
     */
    private fun requestParameters(activity: Activity): ConsentRequestParameters {
        val builder = ConsentRequestParameters.Builder()
        if (BuildConfig.DEBUG) {
            builder.setConsentDebugSettings(
                ConsentDebugSettings.Builder(activity)
                    .setForceTesting(true)
                    .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                    .build(),
            )
        }
        return builder.build()
    }

    /** Debug builds: forgets the consent answer and asks again. */
    fun resetAndAskAgain(activity: Activity) {
        UserMessagingPlatform.getConsentInformation(activity).reset()
        _canRequestAds.value = false
        gather(activity)
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "Privacy options: ${error.message}")
            update(UserMessagingPlatform.getConsentInformation(activity))
        }
    }

    private fun update(info: ConsentInformation) {
        _canRequestAds.value = info.canRequestAds()
        _privacyOptionsRequired.value =
            info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }
}
