# R8 rules for the release build.
-keep class app.notate.** { *; }
# Onyx SDK is reached by reflection and from native code.
-keep class com.onyx.** { *; }
-dontwarn com.onyx.**
-keep class org.lsposed.hiddenapibypass.** { *; }
# pdfbox-android (PDF outline reading, R3-1): optional crypto / JPEG2000 classes are absent on purpose.
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.**
-dontwarn org.bouncycastle.**
-dontwarn com.gemalto.jp2.**
# Optional classes of libraries that come in with the Onyx SDK (OkHttp TLS providers, Joda convert, an SLF4J binding):
# absent on purpose. Same list the original app shipped with.
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.joda.convert.**
-dontwarn org.slf4j.impl.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.lang.model.element.Modifier
-dontwarn java.lang.reflect.AnnotatedType
