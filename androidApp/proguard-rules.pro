
# kotlinx.serialization: keep the generated serializers and their Companion
# accessors. The state JSON is persisted across builds, so field names and
# serializers must survive obfuscation.
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault,Signature,InnerClasses,EnclosingMethod
-keepclassmembers @kotlinx.serialization.Serializable class ycr.myvpn.core.** {
    *** Companion;
}
-keepclasseswithmembers class ycr.myvpn.core.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class ycr.myvpn.core.**$$serializer { *; }

# SnakeYAML's bean introspection references java.beans, which is absent on
# Android. We only use SafeConstructor with maps/lists, so these paths are dead.
-dontwarn java.beans.**

# These classes read their own package name in a static initializer. R8 must
# not repackage them into the default package, where getPackage() returns null.
-keep class org.yaml.snakeyaml.TypeDescription { *; }
-keep class org.yaml.snakeyaml.introspector.PropertySubstitute { *; }

# Keep readable stack traces in release crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
