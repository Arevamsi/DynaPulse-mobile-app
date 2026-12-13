# Keep DynaPulse classes referenced from AndroidManifest.xml and reflection
-keep class com.dynapulse.island.service.** { *; }
-keep class com.dynapulse.island.receiver.** { *; }
-keep class com.dynapulse.island.ui.activities.** { *; }

# Keep Parcelables / Notification & Media callbacks
-keepclassmembers class * extends android.media.session.MediaController$Callback {
    public *;
}

# Preserve line numbers for crash stacktraces in Play Console
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
