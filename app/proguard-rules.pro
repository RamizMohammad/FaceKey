# --- MediaPipe Tasks (uses JNI + protobuf-lite reflection)
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**
-dontwarn com.google.auto.value.**
-dontwarn javax.lang.model.**
-dontwarn autovalue.shaded.**

# --- TensorFlow Lite (JNI)
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**

# --- Credential Manager provider classes are referenced from the manifest and by the system
-keep class com.loopax.facekey.provider.FaceKeyProviderService { *; }
-keep class androidx.credentials.** { *; }

# Keep line numbers for crash reports, hide source file names
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
