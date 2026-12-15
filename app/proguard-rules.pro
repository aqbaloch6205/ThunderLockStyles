-dontwarn android.os.ServiceManager
-keep class com.kieronquinn.app.smartspacer.sdk.** { *; }
# ONNX Runtime calls back into these Java classes from native code
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
