# Wear OS ProGuard / R8 keep rules (ready for release minification once verified in CI)
-keep class com.planner.tracker.wear.presentation.WearService { *; }
-keep class com.planner.tracker.wear.tile.ActivityTileService { *; }
-keep class com.planner.tracker.wear.complication.TodayTimeComplicationService { *; }
-keep class com.planner.tracker.wear.presentation.WearCategory { *; }
-keep class * extends androidx.lifecycle.ViewModel { *; }
-keepattributes *Annotation*, Signature
