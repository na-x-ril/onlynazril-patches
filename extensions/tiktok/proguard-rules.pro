# Patches call extension hooks by exact class and method names.
-keep class app.onlynazril.extension.tiktok.** { *; }

# Compile-time stub that must keep the host activity's exact descriptor.
-keep class com.bytedance.ies.ugc.aweme.commercialize.compliance.personalization.AdPersonalizationActivity { *; }

# Move the bundled Kotlin stdlib out of the kotlin.* namespace so it cannot collide with
# the partial stdlib classes shipped by the host app.
-repackageclasses 'app.onlynazril.extension.shaded'

-dontwarn kotlin.**
