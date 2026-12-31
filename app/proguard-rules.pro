# Keep Room entities, DAOs, and generated database classes
-keep class com.auradac.player.data.db.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }

# Keep audio model classes referenced via reflection/enums
-keep class com.auradac.player.audio.model.** { *; }
-keep class com.auradac.player.audio.dac.UsbDacInfo { *; }
-keep class com.auradac.player.audio.PlaybackService { *; }

# Keep AndroidX Media & MediaButtonReceiver
-keep class androidx.media.session.MediaButtonReceiver { *; }
-keep class android.support.v4.media.** { *; }

# Avoid harmless warnings on optional libraries
-dontwarn org.slf4j.**
-dontwarn java.lang.instrument.**
