# Keep Shizuku provider, binder wrappers, and AIDL server interfaces
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keep class org.lsposed.hiddenapibypass.** { *; }

# Keep AccessibilityService, overlay lifecycle/UI, and reflective helpers
-keep class com.soundmixer.app.overlay.** { *; }
-keep class com.soundmixer.app.audio.AudioPlaybackReflect { *; }
-keep class com.soundmixer.app.shizuku.ShizukuBridge { *; }

# Hidden framework classes loaded dynamically via Class.forName
-dontwarn android.media.IAudioService**
-dontwarn android.media.IPlayer**
-dontwarn com.android.internal.app.IAppOpsService**
-dontwarn android.content.pm.IPackageManager**
-dontwarn android.permission.IPermissionManager**
-dontwarn rikka.shizuku.**
-dontwarn moe.shizuku.**
-dontwarn org.lsposed.hiddenapibypass.**
