# Keep ML Kit / Play Services reflection rules safe for release builds
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.mlkit.**

# Keep LiteRT / TensorFlow Lite JNI & delegate classes safe for release builds
-keep class org.tensorflow.lite.** { *; }
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn org.tensorflow.lite.**
