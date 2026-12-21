package com.example.firebase

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val errorCode = (rootError as? FirebaseFirestoreException)?.code?.name ?: "UNKNOWN"

    // Avoid leaking user PII (uid, email, provider emails) in release logs.
    if (!BuildConfig.DEBUG) {
        val summary = JSONObject().apply {
            put("code", errorCode)
            put("operationType", operationType.value)
        }.toString()
        Log.e("FirestoreError", "Firestore operation failed: $summary")
        return summary
    }

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: IllegalStateException) {
        null
    }

    val providerIds = currentUser?.providerData?.map { it.providerId } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("authenticated", currentUser != null)
        put("providerIds", JSONArray(providerIds))
    }

    val errorInfoJson = JSONObject().apply {
        put("code", errorCode)
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}
