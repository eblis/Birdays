package com.eblis.whenwasit.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.eblis.whenwasit.R
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "WhenWasIt::Ads"

object Ads {
    private val initialized = AtomicBoolean(false)

    fun initialize(context: Context) {
        if (initialized.compareAndSet(false, true)) {
            Thread { MobileAds.initialize(context.applicationContext) {} }.start()
        }
    }
}

/** Adaptive banner across the bottom of the screen. */
@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val widthDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value.toInt() }
    val adUnitId = stringResource(R.string.banner_ad_id)
    val adView = remember(widthDp, adUnitId) {
        AdView(context).apply {
            setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp))
            this.adUnitId = adUnitId
            adListener = object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Banner failed: $error")
                }
            }
            loadAd(AdRequest.Builder().build())
        }
    }
    DisposableEffect(adView) { onDispose { adView.destroy() } }
    AndroidView(factory = { adView }, modifier = modifier.fillMaxWidth().navigationBarsPadding())
}

/**
 * Interstitial shown when opening a person's details, at most once a day.
 * Loaded ahead of time so opening the details never waits for the network.
 */
class InterstitialAds(private val context: Context) {
    private var ad: InterstitialAd? = null
    private var loading = false

    fun preload() {
        if (ad != null || loading) return
        loading = true
        InterstitialAd.load(context, context.getString(R.string.interstitial_ad_id), AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(loaded: InterstitialAd) {
                    ad = loaded
                    loading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Interstitial failed: $error")
                    loading = false
                }
            })
    }

    /** Shows the ad if one is ready, then calls [onDone]; returns false (and calls nothing) otherwise. */
    fun show(activity: Activity, onDone: () -> Unit): Boolean {
        val ready = ad ?: return false
        ad = null
        ready.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = onDone()
            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) = onDone()
        }
        ready.show(activity)
        return true
    }
}

/** A rewarded ad the user chose to watch to support the app. */
object RewardedAds {
    fun loadAndShow(activity: Activity, onFinished: (watched: Boolean) -> Unit = {}) {
        RewardedAd.load(activity, activity.getString(R.string.rewards_ad_id), AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    var rewarded = false
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() = onFinished(rewarded)
                    }
                    ad.show(activity) { rewarded = true }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Rewarded failed: $error")
                    onFinished(false)
                }
            })
    }
}
