# Generated OpenAPI models are deserialized via moshi-kotlin reflection.
-keep class com.senjya.android.core.api.generated.models.** { *; }
-keep enum com.senjya.android.core.api.generated.models.** { *; }
-keep interface com.senjya.android.core.api.generated.apis.** { *; }

# Keep @Json field/property annotations and Kotlin metadata for Moshi reflection.
-keepattributes RuntimeVisibleAnnotations, RuntimeInvisibleAnnotations, Signature
-keepclassmembers class com.senjya.android.core.api.generated.models.** {
    @com.squareup.moshi.Json <fields>;
    @com.squareup.moshi.Json <methods>;
}
