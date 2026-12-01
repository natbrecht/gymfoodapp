# Keep line numbers for readable crash stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization (models are @Serializable)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.nathan.gymfoodapp.** {
    *** Companion;
}
-keepclasseswithmembers class com.nathan.gymfoodapp.** {
    kotlinx.serialization.KSerializer serializer(...);
}
