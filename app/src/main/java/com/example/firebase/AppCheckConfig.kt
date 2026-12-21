package com.example.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck

private const val TAG = "AppCheckInit"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        installPlatformAppCheckProvider(context, intent)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

internal fun installAppCheckFactory(
    factory: com.google.firebase.appcheck.AppCheckProviderFactory,
    label: String
) {
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)
    Log.d(TAG, "$label installed.")
}
