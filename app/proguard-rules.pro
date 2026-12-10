# SafeHer Android ProGuard / R8 Keep Rules
# Preserves Firestore model serialization, Room entities/DAOs, Credential Manager,
# KMP shared models, and strips verbose/debug/info logs in release builds.

-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses

# Strip verbose/debug/info Android Log calls in release APKs (keep Log.w and Log.e for sanitized security logging)
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Cloud Firestore data models (field names must match Firestore document keys)
-keep class com.example.data.cloud.** { *; }
-keep class com.example.data.model.** { *; }

# Room entities and DAOs
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.local.** { *; }

# Kotlin Multiplatform shared domain models
-keep class com.safeher.shared.** { *; }

# Firebase Auth / Firestore / App Check / Storage / Messaging
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.firebase.messaging.** { *; }
-keep class com.google.firebase.storage.** { *; }

# Jetpack Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# OkHttp / Coroutines reflection safety
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
