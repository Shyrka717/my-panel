# JNI class is looked up by name from native code
-keep class app.obhod.core.TProxyService {
    native <methods>;
}
-keepclasseswithmembernames class * {
    native <methods>;
}
-repackageclasses ''
-allowaccessmodification
-overloadaggressively
-renamesourcefileattribute ''
-keepattributes !SourceFile,!LineNumberTable
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
