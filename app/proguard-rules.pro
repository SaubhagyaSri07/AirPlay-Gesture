# MediaPipe's native code looks up Java classes and protobuf fields by name.
-keep class com.google.mediapipe.** { *; }
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite { <fields>; }

# Annotation processors that MediaPipe's dependencies mention but do not ship.
-dontwarn javax.lang.model.**
-dontwarn autovalue.shaded.**
-dontwarn com.google.auto.value.**
-dontwarn com.google.mediapipe.proto.**

# Readable crash reports.
-keepattributes SourceFile,LineNumberTable

# Only for image embedding with a language model, which AIRPLAY does not use.
-dontwarn com.google.ai.edge.litertlm.**

# MediaPipe's logger finds its caller by class name and crashes if that was changed.
-keep class com.google.common.flogger.** { *; }
