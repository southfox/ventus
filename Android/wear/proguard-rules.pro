-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

-keep class org.forescoop.ventus.wear.WearSnapshot { *; }
-keep class org.forescoop.ventus.wear.WearSnapshotHour { *; }
-keep class org.forescoop.ventus.wear.WearSpot { *; }
-keep class org.forescoop.ventus.wear.WearAccountInfo { *; }

-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking class * extends com.google.gson.reflect.TypeToken
