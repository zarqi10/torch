# TouchBridge ProGuard / R8 Rules
-keep class com.touchbridge.app.model.** { *; }
-keep class com.touchbridge.app.IPrivilegedInput { *; }
-keep class com.touchbridge.app.IPrivilegedInput$Stub { *; }
-keep class com.touchbridge.app.service.PrivilegedInputService { *; }
-keepattributes *Annotation*
-keepclassmembers class kotlinx.serialization.** { *; }
-dontwarn rikka.shizuku.**
