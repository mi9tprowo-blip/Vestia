# Vestia Production R8 / ProGuard Rules

# Preserve line numbers and file names for Play Console crash deobfuscation
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# --- Google Filament 3D PBR & gltfio (JNI native bindings) ---
-keep class com.google.android.filament.** { *; }
-dontwarn com.google.android.filament.**

# --- Vestia Domain Models (Firestore toObject reflection & enum entries) ---
-keep class com.example.model.** { *; }

# --- Room SQLite Database & Generated DAOs ---
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep class com.example.data.local.** { *; }
-dontwarn androidx.room.paging.**

# --- Firebase Firestore, Auth, App Check & Firebase AI Logic ---
-keepattributes *Annotation*
-keepclassmembers class com.google.firebase.** { *; }
-keep class com.google.firebase.ai.** { *; }
-dontwarn com.google.firebase.ai.**

# --- Jetpack Credential Manager & Google Identity ---
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# --- ML Kit Subject Segmentation ---
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-dontwarn com.google.mlkit.**

# --- Coroutines ---
-dontwarn kotlinx.coroutines.**
