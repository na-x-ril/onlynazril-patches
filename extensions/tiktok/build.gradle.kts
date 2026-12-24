extension {
    name = "extensions/tiktok.mpe"
}

android {
    namespace = "app.onlynazril.extension.tiktok"
}

kotlin {
    compilerOptions {
        // The host app ships only the Kotlin stdlib subset its own code uses.
        // Do not emit null-check calls into kotlin.jvm.internal.Intrinsics from the extension.
        freeCompilerArgs.addAll(
            "-Xno-param-assertions",
            "-Xno-call-assertions",
            "-Xno-receiver-assertions",
        )
    }
}

// The extension runs inside an app that ships only the stdlib classes its own code uses.
// Compile against the stdlib but never package it into the extension dex. The runtime code
// avoids stdlib helpers and relies only on Java/Android APIs.
configurations.matching { it.name.endsWith("RuntimeClasspath") }.configureEach {
    exclude(group = "org.jetbrains.kotlin")
}
dependencies {
    // Annotations are compile-time only; keeping them out of the dex also avoids AndroidX
    // enum classes that reference Kotlin stdlib helpers the host may have stripped.
    compileOnly(libs.annotation)
    compileOnly(libs.kotlin.stdlib)
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.stdlib)
}
