# SafeHer Android ProGuard / R8 Keep Rules
# Preserves Firestore model serialization, Room entities/DAOs, KMP shared models, and line numbers for crash diagnostics.

-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses

# Cloud Firestore data models (field names must match Firestore document keys)
-keep class com.example.data.cloud.** { *; }
-keep class com.example.data.model.** { *; }

# Room entities and DAOs
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.local.** { *; }

# Kotlin Multiplatform shared domain models
-keep class com.safeher.shared.** { *; }

# Firebase Auth / Firestore / App Check
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.appcheck.** { *; }

# OkHttp / Coroutines reflection safety
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
