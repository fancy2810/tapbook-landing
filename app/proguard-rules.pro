# TapBook release R8 / ProGuard rules
# Keep Room, BuildConfig, OkHttp, Compose, and app models used with JSONObject / reflection.

# --- BuildConfig (Supabase URL/key, update manifest) ---
-keep class com.tapbook.app.BuildConfig { *; }

# --- Room entities, DAOs, database ---
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-keep class com.tapbook.app.data.local.entity.** { *; }
-keep class com.tapbook.app.data.local.dao.** { *; }
-keep class com.tapbook.app.data.local.TapBookDatabase { *; }
-keep class com.tapbook.app.data.local.TapBookDatabase_Impl { *; }
-keep class * extends com.tapbook.app.data.local.TapBookDatabase
-dontwarn androidx.room.paging.**

# --- App sync / JSON models (manual JSONObject mapping; keep constructors & fields) ---
-keep class com.tapbook.app.sync.** { *; }
-keepclassmembers class com.tapbook.app.sync.** {
    <init>(...);
    <fields>;
}

# --- Kotlin metadata / enums used at runtime ---
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.**
-dontwarn kotlinx.coroutines.**

# --- OkHttp / Okio ---
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# --- Coil ---
-dontwarn coil.**
-keep class coil.** { *; }

# --- AndroidX Security Crypto ---
-dontwarn androidx.security.crypto.**
-keep class androidx.security.crypto.** { *; }

# --- ML Kit text recognition (receipt OCR) ---
-dontwarn com.google.mlkit.**
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }

# --- Compose / ViewModel (safe keep for reflective entry) ---
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class com.tapbook.app.ui.AppViewModel { *; }
-keep class com.tapbook.app.TapBookApp { *; }
-keep class com.tapbook.app.MainActivity { *; }
-keep class com.tapbook.app.notify.** { *; }

# --- Parcelable / Serializable helpers ---
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
