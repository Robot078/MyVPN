# ProGuard 7.8 的优化器会生成非法字节码（运行时报
# java.lang.VerifyError: Bad return type，出在 okio/Okio__JvmOkioKt）。
# 关闭优化，保留 shrink；混淆已由 Compose 默认的 -dontobfuscate 关闭。
-dontoptimize

# JNA：系统代理（WinInet）通过 Native.load 绑定，保留 native 方法与声明。
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
-keep class com.sun.jna.** { *; }
-dontwarn com.sun.jna.**

# kotlinx.serialization：应用状态会持久化到磁盘，serializer 与字段名必须保留。
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault,Signature,InnerClasses,EnclosingMethod
-keepclassmembers @kotlinx.serialization.Serializable class ycr.myvpn.core.** {
    *** Companion;
}
-keepclasseswithmembers class ycr.myvpn.core.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class ycr.myvpn.core.**$$serializer { *; }

# SnakeYAML：解析配置时使用 SafeConstructor，但类加载路径需保留。
-keep class org.yaml.snakeyaml.** { *; }
-dontwarn org.yaml.snakeyaml.**

# 保留可读的崩溃堆栈。
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
