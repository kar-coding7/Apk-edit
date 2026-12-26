# Keep ML Kit / Play Services reflection rules safe for release builds
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.mlkit.**
