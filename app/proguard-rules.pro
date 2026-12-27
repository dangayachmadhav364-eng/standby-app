# Lume ProGuard / R8 Rules (Production Release)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep all Android manifest-declared components (constructors only; R8 optimizes internals)
-keep class com.personal.standby.ui.SettingsActivity { <init>(); }
-keep class com.personal.standby.ui.LumeActivity { <init>(); }
-keep class com.personal.standby.dream.StandByDreamService { <init>(); }
-keep class com.personal.standby.overlay.LumeOverlayService { <init>(); }
-keep class com.personal.standby.tile.LumeTileService { <init>(); }
-keep class com.personal.standby.media.StandByNotificationListenerService { <init>(); }
-keep class com.personal.standby.charging.ChargingJobService { <init>(); }
-keep class com.personal.standby.charging.DismissReceiver { <init>(); }
-keep class com.personal.standby.charging.LockScreenActivateReceiver { <init>(); }
-keep class com.personal.standby.widget.LiveClockWidgetProvider { <init>(); }
-keep class com.personal.standby.alarm.AlarmRingingService { <init>(); }
-keep class com.personal.standby.alarm.AlarmReceiver { <init>(); }
-keep class com.personal.standby.alarm.BootReceiver { <init>(); }

# Keep enums persisted by name in DataStore
-keepclassmembers enum com.personal.standby.prefs.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
