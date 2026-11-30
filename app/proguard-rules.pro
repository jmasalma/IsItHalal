# Keep line numbers for crash reports
-keepattributes SourceFile,LineNumberTable

# Keep domain data models
-keep class com.example.data.model.** { *; }

# ML Kit / CameraX consumer rules are automatically merged from AARs.
# Suppress optional desktop/annotation warnings during R8 shrinking.
-dontwarn java.awt.**
-dontwarn javax.naming.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
