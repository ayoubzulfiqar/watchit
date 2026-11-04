# WatchIt release (R8) keep rules.

# JavaScript bridge: methods are invoked reflectively by the WebView.
-keepclassmembers class com.ayoubzulfiqar.watchit.player.WatchItJsBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.ayoubzulfiqar.watchit.player.WatchItJsBridge { *; }

# The download service is started by class name from shared code.
-keep class com.ayoubzulfiqar.watchit.service.WatchItDownloadService { *; }

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations, AnnotationDefault
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.ayoubzulfiqar.watchit.**$$serializer { *; }
-keepclassmembers class com.ayoubzulfiqar.watchit.** { *** Companion; }
-keepclasseswithmembers class com.ayoubzulfiqar.watchit.** { kotlinx.serialization.KSerializer serializer(...); }

# OkHttp / Okio / Ktor
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-keep class io.ktor.** { *; }

# Coroutines
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# Keep line numbers for readable crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
