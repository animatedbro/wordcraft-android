# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# XmlPullParser / KXml2
-keepclassmembers class * implements org.xmlpull.v1.XmlPullParser { *; }
-keepclassmembers class * implements org.xmlpull.v1.XmlSerializer { *; }

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
