-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Preserve all WebView @JavascriptInterface bridge classes and methods
-keepclasseswithmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Preserve enums persisted by .name / valueOf() in Room and DataStore
-keep enum com.sakana.reader.data.model.** { *; }
-keepclassmembers enum com.sakana.reader.data.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve Room entities & generated database implementation
-keep class com.sakana.reader.data.local.**Entity { *; }
-keep class com.sakana.reader.data.local.BookCollectionCrossRef { *; }
-keep class com.sakana.reader.data.local.ReaderDatabase* { *; }

# Preserve Kyant0 Backdrop AGSL shader / RenderEffect internals
-keep class com.kyant.backdrop.** { *; }

# Jsoup reflection safety
-dontwarn org.jsoup.**
-dontwarn javax.annotation.**
