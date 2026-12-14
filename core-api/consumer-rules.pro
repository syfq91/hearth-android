# Generated OpenAPI models are deserialized via moshi-kotlin reflection.
-keep class com.hearth.android.core.api.generated.models.** { *; }
-keep enum com.hearth.android.core.api.generated.models.** { *; }
-keep interface com.hearth.android.core.api.generated.apis.** { *; }

# Keep @Json field/property annotations and Kotlin metadata for Moshi reflection.
-keepattributes RuntimeVisibleAnnotations, RuntimeInvisibleAnnotations, Signature
-keepclassmembers class com.hearth.android.core.api.generated.models.** {
    @com.squareup.moshi.Json <fields>;
    @com.squareup.moshi.Json <methods>;
}
