package com.example.ui.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.domain.GarmentCutoutEngine

/**
 * Shared IO-safe bitmap loader replacing synchronous Main-thread decodes across UI screens.
 */
suspend fun loadBitmapFromUriAsync(
    context: Context,
    uri: Uri,
    maxSide: Int = 1024
): Bitmap? = GarmentCutoutEngine.decodeSoftwareBitmapAsync(context.applicationContext, uri, maxSide)
