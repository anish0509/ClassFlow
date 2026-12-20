# ProGuard rules for ClassFlow

# ─── Gson-Serialized Data & Backup DTOs ──────────────────────────────────────
-keep class com.anish18.classflow.core.data.model.** { <fields>; <init>(...); }
-keep class com.anish18.classflow.core.sync.BackupMetadata { <fields>; <init>(...); }
-keep class com.anish18.classflow.core.sync.MinifiedBackupData { <fields>; <init>(...); }
-keep class com.anish18.classflow.core.sync.UnifiedBackupPayload { <fields>; <init>(...); }

# ─── BroadcastReceivers & Glance ActionCallbacks (instantiated by reflection) ─
-keep class com.anish18.classflow.core.alarm.NotificationReceiver { public <init>(); }
-keep class com.anish18.classflow.core.alarm.BootReceiver { public <init>(); }
-keep class com.anish18.classflow.core.widgets.ClassesWidgetReceiver { public <init>(); }
-keep class com.anish18.classflow.core.widgets.TasksWidgetReceiver { public <init>(); }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { public <init>(); }

# ─── Gson Reflection & Generic Type Tokens ───────────────────────────────────
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses
-dontwarn sun.misc.**
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# ─── Hilt Generated Components ───────────────────────────────────────────────
-keep class * extends dagger.hilt.android.internal.lifecycle.HiltViewModelFactory { *; }
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }

# ─── Kotlin / kotlinx.serialization Metadata (R8 full mode) ──────────────────
-keepattributes RuntimeVisibleAnnotations
-keep class kotlin.Metadata { *; }

# ─── Google Gemini SDK (kotlinx.serialization / reflection internals) ────────
-keep class com.google.ai.client.generativeai.type.** { *; }
-keepclassmembers class com.google.ai.client.generativeai.type.** { *; }
-dontwarn com.google.ai.client.generativeai.**
