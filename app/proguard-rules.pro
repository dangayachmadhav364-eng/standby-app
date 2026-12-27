# Lume ProGuard / R8 Rules (Production Release)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep all Android manifest-declared components
-keep class com.personal.standby.ui.SettingsActivity { *; }
-keep class com.personal.standby.ui.LumeActivity { *; }
-keep class com.personal.standby.dream.StandByDreamService { *; }
-keep class com.personal.standby.overlay.LumeOverlayService { *; }
-keep class com.personal.standby.tile.LumeTileService { *; }
-keep class com.personal.standby.media.StandByNotificationListenerService { *; }
-keep class com.personal.standby.charging.ChargingJobService { *; }
-keep class com.personal.standby.charging.DismissReceiver { *; }
-keep class com.personal.standby.charging.LockScreenActivateReceiver { *; }
-keep class com.personal.standby.widget.LiveClockWidgetProvider { *; }
-keep class com.personal.standby.alarm.AlarmRingingService { *; }
-keep class com.personal.standby.alarm.AlarmReceiver { *; }
-keep class com.personal.standby.alarm.BootReceiver { *; }

# Keep enums persisted by name in DataStore
-keepclassmembers enum com.personal.standby.prefs.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep enum names used in runtime state / policy helpers
-keepclassmembers enum com.personal.standby.ui.faces.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
