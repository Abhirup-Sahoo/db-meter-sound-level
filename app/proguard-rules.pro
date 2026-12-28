# Proguard rules for Sound dB Meter
-keepattributes *Annotation*
-keepclassmembers class * {
    @androidx.compose.runtime.Composable *;
}

# MapLibre Native Android SDK (JNI callbacks & GeoJSON/GL classes)
-keep class org.maplibre.android.** { *; }
-dontwarn org.maplibre.android.**
-keep class org.maplibre.geojson.** { *; }
-keep class org.maplibre.turf.** { *; }
