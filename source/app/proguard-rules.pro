# Features Unlocker — R8 / ProGuard rules (used on playRelease with isMinifyEnabled=true)

# Preserve source file & line numbers for clean privacy-sanitized crash reports
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Android entry points & Fragments instantiated by FragmentManager / XML
-keep public class uk.localresearch.oneuimodule2.SettingsActivity
-keep public class uk.localresearch.oneuimodule2.SuggestionsSettingsActivity
-keep public class uk.localresearch.oneuimodule2.SuggestionSheetActivity
-keep public class uk.localresearch.oneuimodule2.SuggestionsListenerService
-keep public class uk.localresearch.oneuimodule2.SuggestionActionReceiver
-keep public class * extends androidx.fragment.app.Fragment {
    public <init>();
}
-keep public class * extends androidx.preference.Preference {
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
    public <init>(android.content.Context, android.util.AttributeSet, int, int);
}

# Custom views inflated from XML
-keep class uk.localresearch.oneuimodule2.AuroraBorderLayout { <init>(...); }
-keep class uk.localresearch.oneuimodule2.ShimmerBarView { <init>(...); }

# SESL9 Samsung One UI widgets & reflection bridges
-keep class androidx.appcompat.widget.Sesl* { *; }
-keep class androidx.preference.Sesl* { *; }
-keep class androidx.core.view.SemBlurCompat** { *; }
-keep class com.google.android.material.appbar.** { *; }
-keep class com.google.android.material.bottomnavigation.** { *; }
-keep class com.google.android.material.navigation.** { *; }
-dontwarn android.view.SemBlurInfo**
-dontwarn com.samsung.android.**
-dontwarn android.os.SystemProperties
-dontwarn androidx.reflect.**

# Google AI Edge LiteRT-LM & LiteRT native JNI bridge (liblitertlm_jni.so, libLiteRt.so)
-keep class com.google.ai.edge.litertlm.** { *; }
-keep class com.google.ai.edge.litert.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-dontwarn com.google.ai.edge.**
-dontwarn org.tensorflow.lite.**
-dontwarn com.google.common.**
-dontwarn com.google.protobuf.**
-dontwarn kotlin.reflect.**
-dontwarn kotlinx.coroutines.**
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.**

# Gson serialization models used internally by LiteRT-LM
-keep class com.google.gson.** { *; }
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
