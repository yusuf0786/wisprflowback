package com.wisprflowback.app.data.firebase

import android.content.Context
import com.google.firebase.FirebaseApp

/**
 * Safely checks whether Firebase has been configured via app/google-services.json.
 * Allows the entire app to function offline and without crashes before Firebase
 * credentials are added.
 */
object FirebaseRuntime {

    fun isConfigured(context: Context): Boolean {
        return try {
            FirebaseApp.getApps(context.applicationContext).isNotEmpty()
        } catch (_: Throwable) {
            false
        }
    }
}
