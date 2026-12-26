group = "app.onlynazril"

kotlin {
    compilerOptions {
        // Morphe 2.9 still carries the older patch and bytecode helpers used across this module.
        freeCompilerArgs.add("-Xwarning-level=DEPRECATION:disabled")
    }
}

patches {
    about {
        name = "onlynazril Patches"
        description = "Personal patch collection for apps I use: labels on names, and the details apps leave out."
        source = "https://github.com/na-x-ril/onlynazril-patches"
        author = "na-x-ril"
        contact = "na"
        website = "https://github.com/na-x-ril"
        // GPLv3 is required: the vendored files under app/morphe and the patches
        // template this project grew from are GPLv3, with the terms in NOTICE.
        license = "GPLv3"
    }
}

// Separate configuration so gson is available at runtime for the
// generatePatchesList task but never bundled into the APK.
val patchListGeneratorClasspath = configurations.create("patchListGeneratorClasspath")

dependencies {
    compileOnly(libs.gson)
    patchListGeneratorClasspath(libs.gson)
}

tasks {
    val patchesFile = jar.flatMap { it.archiveFile }

    register<JavaExec>("generatePatchesList") {
        description = "Build patch with patch list"

        dependsOn(build)

        classpath = sourceSets["main"].runtimeClasspath + patchListGeneratorClasspath
        mainClass.set("util.PatchListGeneratorKt")
        argumentProviders.add(CommandLineArgumentProvider {
            listOf(patchesFile.get().asFile.absolutePath)
        })
    }

    // Used by gradle-semantic-release-plugin.
    publish {
        dependsOn("generatePatchesList")
    }
}
