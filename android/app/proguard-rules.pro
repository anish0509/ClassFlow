# ProGuard rules for ClassFlow

# ─── Room / Hilt / Data Models ───────────────────────────────────────────────
-keep class com.anish18.classflow.core.data.model.** { *; }
-keepclassmembers class com.anish18.classflow.core.data.model.** { *; }
-keep class com.anish18.classflow.core.ai.** { *; }
-keepclassmembers class com.anish18.classflow.core.ai.** { *; }

# ─── Backup / Restore Payload Models (GSON serialized) ───────────────────────
-keep class com.anish18.classflow.features.settings.** { *; }
-keepclassmembers class com.anish18.classflow.features.settings.** { <fields>; }

# ─── BroadcastReceivers & Services (referenced by AlarmManager / AppWidgetManager) ──
-keep class com.anish18.classflow.core.alarm.** { *; }
-keep class com.anish18.classflow.core.widgets.** { *; }

# ─── GSON Generic Type Token Workaround ──────────────────────────────────────
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn sun.misc.**
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer

# ─── ZXing QR Library ────────────────────────────────────────────────────────
-keep class com.google.zxing.** { *; }

# ─── Hilt Generated Components ───────────────────────────────────────────────
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.internal.lifecycle.HiltViewModelFactory { *; }
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }

# ─── Compose / Kotlin Metadata (Required for R8 full mode) ───────────────────
-keepattributes RuntimeVisibleAnnotations
-keepattributes InnerClasses
-keep class kotlin.Metadata { *; }

# ─── Google Gemini SDK ────────────────────────────────────────────────────────
-keep class com.google.ai.client.generativeai.** { *; }
-dontwarn com.google.ai.client.generativeai.**
