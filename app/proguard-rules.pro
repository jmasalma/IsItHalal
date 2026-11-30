# Keep line numbers for crash reports
-keepattributes SourceFile,LineNumberTable

# Keep domain data models
-keep class com.example.data.model.** { *; }

# Google ML Kit Core, Text Recognition, Barcode Scanning, and ComponentRegistrars
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_* { *; }
-keep class com.google.android.gms.internal.mlkit_vision_* { *; }
-keep class com.google.android.libraries.barhopper.** { *; }
-keep class com.google.photos.vision.barhopper.** { *; }
-keep class com.google.android.libraries.vision.** { *; }
-keep class com.google.firebase.components.ComponentRegistrar { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
    *;
}
-keep,allowshrinking interface com.google.firebase.components.ComponentRegistrar

# Keep JNI native methods (used by ML Kit bundled native models)
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep CameraX and Play Services Tasks classes used across async/reflection boundaries
-keep class androidx.camera.** { *; }
-keep class com.google.android.gms.tasks.** { *; }

# Suppress optional desktop/annotation warnings during R8 shrinking
-dontwarn java.awt.**
-dontwarn javax.naming.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.internal.mlkit_*
-dontwarn com.google.android.gms.internal.mlkit_vision_*
