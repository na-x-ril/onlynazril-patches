package app.onlynazril.patches.tiktok.amoled

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.anyInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.literal
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.findMutableMethodOf
import app.onlynazril.patches.shared.Constants
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod

/**
 * Opaque dark surface colors that appear as constants in code rather than as resources.
 *
 * Compose color schemes and a few hand-built views carry their surface as a literal. The values
 * are the same ones [AMOLED] maps in resources, restricted to opaque colors so a random integer
 * that happens to be small is not mistaken for one.
 */
private val DARK_LITERALS = setOf(
    0xFF121212L,
    0xFF161616L,
    0xFF161823L,
    0xFF1A1A1AL,
    0xFF1B1B1BL,
    0xFF1C1C1CL,
    0xFF1E1E1EL,
    0xFF202020L,
    0xFF212121L,
    0xFF222222L,
    0xFF252525L,
    0xFF262626L,
    0xFF282828L,
    0xFF2C2C2CL,
    0xFF2E2E2EL,
    0xFF303030L,
    0xFF333333L,
    0xFF3A3A3AL,
    0xFF404040L,
    0xFF454545L,
    0xFF545454L,
)

/** A 32-bit colour constant. */
private fun isDarkNarrow(instruction: Instruction): Boolean {
    val literal = (instruction as? NarrowLiteralInstruction)?.narrowLiteral ?: return false
    return literal.toLong().and(0xFFFFFFFFL) in DARK_LITERALS
}

/**
 * A Compose `Color`, which is a long with the sRGB colour in the low 32 bits and a zero colour
 * space above it. Missing this is why the Notes bar stayed gray after the 32-bit pass.
 */
private fun isDarkWide(instruction: Instruction): Boolean {
    val literal = (instruction as? WideLiteralInstruction)?.wideLiteral ?: return false
    return literal ushr 32 == 0L && (literal and 0xFFFFFFFFL) in DARK_LITERALS
}

private const val AMOLED_BRIDGE = "Lapp/onlynazril/extension/tiktok/AmoledBridge;"

/**
 * The Lynx colour parser: one static `(String) -> int` method in the class that declares the
 * native color parser and validator. Names are obfuscated per build, the native pair is not.
 */
private val LynxColorParserFingerprint = Fingerprint(
    returnType = "I",
    parameters = listOf("Ljava/lang/String;"),
    custom = { _, classDef ->
        val methods = classDef.methods
        methods.any { method ->
            method.name == "nativeParse" &&
                method.returnType == "I" &&
                method.parameterTypes.map(CharSequence::toString) == listOf("Ljava/lang/String;")
        } &&
            methods.any { method ->
                method.name == "nativeValidate" &&
                    method.returnType == "Z" &&
                    method.parameterTypes.map(CharSequence::toString) ==
                        listOf("Ljava/lang/String;")
            }
    },
)

/**
 * The runtime colour holder that Spark and Lynx schema use for container and loading colours.
 */
private val SparkColorFingerprint = Fingerprint(
    name = "getColorDark",
    returnType = "I",
    parameters = emptyList(),
    custom = { _, classDef ->
        val methods = classDef.methods.map { it.name }.toSet()
        "getColor" in methods &&
            "getColorLight" in methods &&
            "setColor" in methods &&
            "setColorDark" in methods &&
            "setColorLight" in methods
    },
)

/**
 * The base hybrid WebView client. It is the only direct `WebViewClient` subclass that implements
 * `Cloneable` and carries `onPageCommitVisible`; its `onPageFinished` runs for every hybrid page.
 */
private val WebViewClientFingerprint = Fingerprint(
    name = "onPageFinished",
    returnType = "V",
    parameters = listOf("Landroid/webkit/WebView;", "Ljava/lang/String;"),
    custom = { _, classDef ->
        classDef.superclass == "Landroid/webkit/WebViewClient;" &&
            "Ljava/lang/Cloneable;" in classDef.interfaces &&
            classDef.methods.any { it.name == "onPageCommitVisible" }
    },
)

/** Darkens the int returned by every return path of [this] method. */
private fun MutableMethod.darkenIntReturns() {
    val returns = implementation!!.instructions
        .withIndex()
        .filter { (_, instruction) -> instruction.opcode == Opcode.RETURN }
        .map { (index, instruction) -> index to (instruction as OneRegisterInstruction).registerA }
    for ((index, register) in returns.asReversed()) {
        val call = if (register <= 15) {
            "invoke-static {v$register}, $AMOLED_BRIDGE->darken(I)I"
        } else {
            "invoke-static/range { v$register .. v$register }, $AMOLED_BRIDGE->darken(I)I"
        }
        addInstructions(
            index,
            "$call\nmove-result v$register",
        )
    }
}

/**
 * The methods that hold one of the dark colours above.
 *
 * A 32-bit colour reaches dex in one of two encodings: a narrow `const` sign-extends it to 64
 * bits, while a Compose `Color` uses a wide `const-wide` with the 32-bit value itself. Both
 * encodings of every colour are declared, so the patcher's literal index names the handful of
 * methods to inspect instead of the pass walking every class and every method in the bundle.
 */
private val DarkLiteralFingerprint = Fingerprint(
    filters = listOf(
        anyInstruction(
            *DARK_LITERALS.flatMap { colour ->
                listOf(literal(colour), literal(colour.toInt().toLong()))
            }.toTypedArray(),
        ),
    ),
)

/**
 * Replaces those constants with black in every method that carries one.
 *
 * The resource pass reaches colours the app looks up by name. A Compose `Color(0xFF1E1E1E)`,
 * or a view that builds its background from a literal, never passes through the resource table,
 * which is why the Notes composer kept a gray bar after the resource pass. The register and the
 * instruction are reused; only the literal changes.
 *
 * The patch has no name, so the patcher's loader does not list it: `AMOLED theme` is the one patch
 * a user sees, and this pass runs as its dependency.
 */
@Suppress("unused")
val amoledCodePatch = bytecodePatch(
    name = null,
    description = "The code-constant pass behind AMOLED theme: replaces opaque dark surface " +
        "colours held as constants in code with black.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_TIKTOK)

    execute {
        var changed = 0

        // Only methods that carry one of the indexed literals are visited, and only those
        // classes are made mutable. Converting every class and method first was what made the
        // pass crawl; the fingerprint narrows the work before anything is touched.
        val matches = DarkLiteralFingerprint.matchAllOrNull().orEmpty()
        for ((type, methods) in matches.groupBy { it.originalClassDef.type }) {
            val mutableClass = mutableClassDefBy(type)
            for (match in methods) {
                val method = match.originalMethod
                val instructions = method.implementation?.instructions ?: continue
                val indices = instructions.withIndex().mapNotNull { (index, instruction) ->
                    if (isDarkNarrow(instruction) || isDarkWide(instruction)) index else null
                }
                if (indices.isEmpty()) continue

                val mutable = mutableClass.findMutableMethodOf(method)
                indices.asReversed().forEach { index ->
                    val instruction = instructions.elementAt(index)
                    val register = (instruction as OneRegisterInstruction).registerA
                    val replacement = if (isDarkWide(instruction)) {
                        // Compose Color is a long: the colour is the low 32 bits. The `L`
                        // suffix makes the assembler parse a 64-bit literal; without it the
                        // 32-bit value is sign-extended through the high half.
                        val literal = AMOLED_BLACK.toString(16).padStart(16, '0')
                        "const-wide v$register, 0x${literal}L"
                    } else {
                        "const v$register, ${AMOLED_BLACK.toInt()}"
                    }
                    mutable.replaceInstruction(index, replacement)
                    changed++
                }
            }
        }
        if (changed == 0) {
            throw PatchException("AMOLED: no dark colour constant was found in the dex files.")
        }

        // Lynx parses remote CSS/template colours through its native parser wrapper. Darkening
        // the wrapper's returned int reaches hybrid pages without touching their templates.
        LynxColorParserFingerprint.matchOrNull()?.let { match ->
            mutableClassDefBy(match.originalClassDef.type)
                .findMutableMethodOf(match.originalMethod)
                .darkenIntReturns()
        }

        // Spark/Lynx schema colors keep light/dark variants in one wrapper; darken getter
        // results so container and loading surfaces follow the same rule as XML colors.
        SparkColorFingerprint.matchOrNull()?.let { match ->
            val classDef = match.originalClassDef
            val mutableClass = mutableClassDefBy(classDef.type)
            classDef.methods
                .filter { method ->
                    method.returnType == "I" &&
                        method.parameterTypes.map(CharSequence::toString).all {
                            it == "Landroid/content/Context;" || it == "Ljava/lang/String;"
                        } &&
                        method.name in setOf("getColor", "getColorDark", "getColorLight")
                }
                .forEach { method ->
                    mutableClass.findMutableMethodOf(method).darkenIntReturns()
                }
        }

        // Hybrid WebView pages compute their colours in Blink. Inject a small stylesheet after
        // each finished page to blacken only dark backgrounds/borders, leaving text and media.
        WebViewClientFingerprint.matchOrNull()?.let { match ->
            mutableClassDefBy(match.originalClassDef.type)
                .findMutableMethodOf(match.originalMethod)
                .addInstructions(
                    0,
                    "invoke-static {p1, p2}, $AMOLED_BRIDGE->onWebPageFinished(" +
                        "Landroid/webkit/WebView;Ljava/lang/String;)V",
                )
        }
    }
}
