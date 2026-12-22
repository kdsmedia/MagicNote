package com.altomedia.magicnotes.util

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

object AdsManager {
    private const val TAG = "AdsManager"
    private const val INTERSTITIAL_UNIT_ID = "ca-app-pub-6881903056221433/6504453614"
    private const val INTERSTITIAL_INTERVAL_MS = 3 * 60 * 1000L

    private var initialized = false
    private var bannerLoaded = false
    private var interstitial: InterstitialAd? = null
    private var loadingInterstitial = false
    private var lastInterstitialAt = 0L

    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        lastInterstitialAt = System.currentTimeMillis()
        MobileAds.initialize(context.applicationContext) {
            loadInterstitial(context.applicationContext)
        }
    }

    fun loadBanner(adView: AdView, onLoaded: () -> Unit, onFailed: () -> Unit) {
        adView.adListener = object : AdListener() {
            override fun onAdLoaded() {
                bannerLoaded = true
                onLoaded()
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                bannerLoaded = false
                Log.w(TAG, "Banner failed: ${error.message}")
                onFailed()
            }
        }
        adView.loadAd(AdRequest.Builder().build())
    }

    fun isBannerLoaded(): Boolean = bannerLoaded

    fun maybeShowInterstitial(activity: Activity): Boolean {
        if (activity.isFinishing || activity.isDestroyed) return false
        val now = System.currentTimeMillis()
        if (now - lastInterstitialAt < INTERSTITIAL_INTERVAL_MS) return false

        val ad = interstitial
        if (ad == null) {
            loadInterstitial(activity.applicationContext)
            return false
        }

        interstitial = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                lastInterstitialAt = System.currentTimeMillis()
                loadInterstitial(activity.applicationContext)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                lastInterstitialAt = System.currentTimeMillis()
                Log.w(TAG, "Interstitial failed to show: ${error.message}")
                loadInterstitial(activity.applicationContext)
            }
        }
        return try {
            ad.show(activity)
            true
        } catch (error: Exception) {
            Log.w(TAG, "Interstitial show threw", error)
            loadInterstitial(activity.applicationContext)
            false
        }
    }

    private fun loadInterstitial(context: Context) {
        if (interstitial != null || loadingInterstitial) return
        loadingInterstitial = true
        InterstitialAd.load(
            context,
            INTERSTITIAL_UNIT_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    loadingInterstitial = false
                    interstitial = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loadingInterstitial = false
                    Log.w(TAG, "Interstitial failed to load: ${error.message}")
                }
            }
        )
    }
}
