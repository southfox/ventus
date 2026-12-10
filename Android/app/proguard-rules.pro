-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

-keep class org.forescoop.ventus.data.model.** { *; }
-keep class org.forescoop.ventus.ui.search.SearchSpot { *; }

-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking class * extends com.google.gson.reflect.TypeToken

-dontwarn edu.umd.cs.findbugs.annotations.**
