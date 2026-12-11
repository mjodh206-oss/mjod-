# Bilawr — keep rules
# Manifest-referenced components (activities, receivers, services) are kept by AGP automatically.
# Glance ships consumer rules; org.json is part of the platform.

# Keep widget receivers explicitly (referenced by Class.forName in AppWidgetManager paths).
-keep class com.bilawr.app.widgets.*Receiver { *; }
-keep class com.bilawr.app.widgets.** extends android.content.BroadcastReceiver { *; }

# Glance action callbacks are instantiated reflectively by the framework.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { *; }

# Kotlin coroutines (standard rules)
-dontwarn org.slf4j.**
-dontwarn kotlin.coroutines.jvm.internal.**
