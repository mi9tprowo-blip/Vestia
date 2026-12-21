package com.example.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.R
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

internal fun installPlatformAppCheckProvider(context: Context, @Suppress("UNUSED_PARAMETER") intent: Intent?) {
    // Direct R.string reference prevents R8 resource shrinking from stripping recaptcha_site_key.
    val siteKey = context.getString(R.string.recaptcha_site_key)
    if (siteKey.isNotBlank()) {
        installAppCheckFactory(
            RecaptchaAppCheckProviderFactory.getInstance(siteKey),
            "RecaptchaAppCheckProviderFactory"
        )
    } else {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
    }
}
