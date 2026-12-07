# Consumer proguard rules for :core module
-keep class kotlin.coroutines.jvm.internal.SpillingKt { *; }
-keep class com.dokar.quickjs.** { *; }
-keep class com.cinemo.core.sync.supabase.** { *; }
-keepclassmembers class com.cinemo.core.sync.supabase.** { *; }
-keep class com.cinemo.core.gifts.** { *; }
-keepclassmembers class com.cinemo.core.gifts.** { *; }
