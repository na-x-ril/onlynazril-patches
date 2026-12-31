import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.gradle.api.GradleException

extension {
    name = "extensions/tiktok.mpe"
}

android {
    namespace = "app.onlynazril.extension.tiktok"
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFile("proguard-rules.pro")
        }
    }
}

dependencies {
    // Annotations are compile-time only; keeping them out of the dex also avoids AndroidX
    // enum classes that reference Kotlin stdlib helpers the host may have stripped.
    compileOnly(libs.annotation)
    // R8 relocates the stdlib into a private package; the host app ships only a stripped subset.
    implementation(libs.kotlin.stdlib)
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.stdlib)
}

// Annotations are compile-time metadata; everything else under kotlin/ is a runtime dependency.
val allowedKotlinReferences = setOf(
    "Lkotlin/Metadata;",
    "Lkotlin/jvm/JvmField;",
    "Lkotlin/jvm/JvmName;",
    "Lkotlin/jvm/JvmStatic;",
)
val kotlinReferencePattern = Regex("Lkotlin/[A-Za-z0-9_/$]+;|(?<![A-Za-z0-9_/$])kotlin/[A-Za-z0-9_/$]+")

fun kotlinReferencesInDex(dexFile: File): Set<String> {
    val bytes = dexFile.readBytes()
    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    val stringCount = buffer.getInt(56)
    val stringIdsOffset = buffer.getInt(60)
    val references = mutableSetOf<String>()
    repeat(stringCount) { index ->
        val stringOffset = buffer.getInt(stringIdsOffset + index * 4)
        var cursor = stringOffset
        while ((bytes[cursor].toInt() and 0x80) != 0) cursor++ // Skip ULEB128 length.
        cursor++
        val start = cursor
        while (bytes[cursor].toInt() != 0) cursor++
        val value = String(bytes, start, cursor - start, Charsets.UTF_8)
        kotlinReferencePattern.findAll(value).forEach { references.add(it.value) }
    }
    return references
}

// Fail after packaging if the extension dex still references kotlin.* runtime helpers.
// R8 must relocate the bundled stdlib into the shaded package; unrelocated calls would
// collide with the partial stdlib classes shipped by the host app.
tasks.matching { it.name == "syncExtension" }.configureEach {
    doLast {
        val extensionsDir = layout.buildDirectory.dir("morphe/extensions").get().asFile
        val violations = sortedMapOf<String, MutableSet<String>>()
        extensionsDir.walkTopDown()
            .filter { it.isFile && (it.extension == "mpe" || it.extension == "dex") }
            .forEach { dexFile ->
                val forbidden = kotlinReferencesInDex(dexFile)
                    .filterNot { it in allowedKotlinReferences }
                    .toMutableSet()
                if (forbidden.isNotEmpty()) {
                    violations.getOrPut(dexFile.relativeTo(extensionsDir).path) { mutableSetOf() }
                        .addAll(forbidden)
                }
            }
        if (violations.isNotEmpty()) {
            val details = violations.entries.joinToString("\n") { (file, refs) ->
                val sorted = refs.sorted()
                val preview = sorted.take(10).joinToString(", ")
                val suffix = if (sorted.size > 10) ", ... (${sorted.size} references)" else ""
                "  $file: $preview$suffix"
            }
            throw GradleException(
                "Extension dex references unrelocated Kotlin stdlib classes:\n$details\n" +
                    "Keep release minification and -repackageclasses enabled; see proguard-rules.pro.",
            )
        }
    }
}
