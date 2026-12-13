# GözcüYol v1.0.0 R8 / ProGuard Kuralları
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# MediaPipe Tasks Vision JNI & Protobuf sınıflarını koru
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**

# MediaPipe'in transitif auto-value annotation processor uyarılarını bastır
-dontwarn javax.annotation.processing.**
-dontwarn javax.lang.model.**
-dontwarn com.google.auto.value.**
-dontwarn autovalue.shaded.**

# CameraX sınıflarını koru
-keep class androidx.camera.** { *; }

# Room Veritabanı Entity & DAO sınıflarını koru
-keep class com.gozcuyol.app.data.local.** { *; }
