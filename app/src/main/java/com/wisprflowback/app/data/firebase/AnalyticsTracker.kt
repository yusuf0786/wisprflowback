package com.wisprflowback.app.data.firebase

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * Privacy-respecting analytics & crash wrapper. Logs aggregate events only
 * (never logs dictated or read-aloud text content).
 */
class AnalyticsTracker(private val context: Context) {

    fun logEvent(name: String, params: Map<String, String> = emptyMap()) {
        if (!FirebaseRuntime.isConfigured(context)) return
        runCatching {
            val bundle = Bundle().apply {
                params.forEach { (k, v) -> putString(k, v) }
            }
            FirebaseAnalytics.getInstance(context).logEvent(name, bundle)
        }
    }

    fun recordNonFatal(throwable: Throwable, tag: String = "") {
        if (!FirebaseRuntime.isConfigured(context)) return
        runCatching {
            val crashlytics = FirebaseCrashlytics.getInstance()
            if (tag.isNotBlank()) crashlytics.setCustomKey("component", tag)
            crashlytics.recordException(throwable)
        }
    }
}
