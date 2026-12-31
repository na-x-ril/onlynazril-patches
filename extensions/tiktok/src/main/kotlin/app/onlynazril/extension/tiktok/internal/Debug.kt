package app.onlynazril.extension.tiktok.internal

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.util.Log

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStreamWriter
import java.io.Writer
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.locks.ReentrantLock

/**
 * Diagnostic output on three channels.
 * <p>
 * An app's own log can be dropped by the platform or a vendor filter, which makes a device-side
 * check impossible to trust: an empty log then means "not running" and "running but silenced" at
 * the same time. {@code System.out} is captured by logcat under the {@code System.out} tag and
 * survives the filters that drop a tag or a level, so the message is written there as well and
 * carries a fixed prefix to grep for.
 * <p>
 * When both logcat channels come up empty the message is also appended to a file. The first
 * candidate is the app-private external dir, no permission needed there, and it is pullable with
 * {@code adb pull} from {@code /sdcard/Android/data/<pkg>/files/}. A plain directory on shared
 * storage ({@code /sdcard/gg}) stays as a fallback for older Android versions or privileged setups.
 */
object Debug {
    const val PREFIX = "TIKTOK_HANDLE"

    /**
     * Bumped by hand with every change worth telling apart on a device. Printed once at startup, so
     * a log says which build is actually installed: without it, "the change did nothing" and "the
     * APK was never replaced" look exactly the same.
     */
    const val BUILD = "b136"
    private const val TAG = "tiktokHandle"
    private const val FILE_NAME = "tiktokhandle.log"
    /** A file past this size is moved aside as `.1` and a fresh one is started. */
    private const val MAX_BYTES = 512L * 1024L

    private val LOCK = ReentrantLock()
    private val STAMP = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.ROOT)

    private var writer: Writer? = null
    private var file: File? = null

    /**
     * The app-side frames that led to a hook, in one line. The extension's own frames are skipped,
     * because the question is always "which app path reached this", not "which wrapper called it".
     * `depth` is the number of app frames to keep: three is a summary, six names the producer.
     */
    /** " by=<frames>" when the diagnostics are on, an empty string otherwise. */
    @JvmStatic
    fun by(depth: Int): String = if (verboseFlag) " by=" + caller(depth) else ""

    @JvmStatic
    fun caller(depth: Int): String {
        // The capture is the cost, so it is skipped entirely unless the diagnostics are wanted.
        if (!verboseFlag) return ""
        val frames = Throwable().stackTrace
        val out = StringBuilder()
        var shown = 0
        var index = 0
        while (index < frames.size) {
            val frame = frames[index]
            index++
            val name = frame.className
            if (name.startsWith("app.onlynazril.extension") ||
                name.startsWith("java.lang.Thread")) {
                continue
            }
            if (shown++ >= depth) break
            if (out.length > 0) out.append(" <- ")
            out.append(name).append('#').append(frame.methodName)
        }
        return out.toString()
    }


    /**
     * Lines written to the file before the sink stops for this process. logcat already carries
     * every line, so the file is a convenience for `adb pull`; past the budget the file write is
     * what a long scroll would pay for on the main thread.
     */
    /** Verbose: every line, frames and callers included. Off: the budgets below, no stack capture. */
    @Volatile
    private var verboseFlag = false

    @JvmStatic
    fun verbose(): Boolean = verboseFlag

    @JvmStatic
    fun setVerbose(value: Boolean) {
        verboseFlag = value
    }

    private const val FILE_LINES = 600
    private var fileLines = 0
    /** logcat carries every line, but a binder call per line is still paid on a scroll. */
    private const val LOGCAT_LINES = 2000
    private var logcatLines = 0
    private var lastMessage: String? = null

    /** Process clock at class load: every mark is measured from the first use of the extension. */
    private val startAt = SystemClock.elapsedRealtime()

    /**
     * A startup step with the time since the extension loaded. Startup cost is the one thing that
     * cannot be read off the dex: it needs the clock, and only the device has it.
     */
    @JvmStatic
    fun mark(name: String) {
        if (!verboseFlag) return
        print("startup: " + name + " +" + (SystemClock.elapsedRealtime() - startAt) + "ms")
    }

    @JvmStatic
    fun print(message: String) {
        // The diagnostics switch owns every line: off is silent, on is the full log. Exception
        // traces in the bridges stay separate, because those name a failure rather than a tick.
        if (!verboseFlag) return
        // A repeated line says nothing new, and the loop that repeats it is exactly what costs.
        if (message == lastMessage) return
        lastMessage = message
        val logcatBudget = if (verboseFlag) 20000 else LOGCAT_LINES
        val fileBudget = if (verboseFlag) 8000 else FILE_LINES
        if (logcatLines++ < logcatBudget) Log.w(TAG, message)
        if (fileLines++ < fileBudget) append(message)
    }

    /** Writes a bridge failure line, independent of the verbose diagnostics switch. */
    @JvmStatic
    fun warn(message: String) {
        Log.w(TAG, message)
    }

    /** Writes a bridge failure trace, independent of the verbose diagnostics switch. */
    @JvmStatic
    fun warn(message: String, throwable: Throwable) {
        Log.w(TAG, message, throwable)
    }

    /** Writes a bridge status line, independent of the verbose diagnostics switch. */
    @JvmStatic
    fun info(message: String) {
        Log.i(TAG, message)
    }

    /** Where the file went, or null while nothing was writable yet. */
    @JvmStatic
    fun sink(): File? {
        LOCK.lock()
        try {
            return file
        } finally {
            LOCK.unlock()
        }
    }

    private fun append(message: String) {
        LOCK.lock()
        try {
            var current = writer
            if (current == null) {
                current = open()
                if (current == null) return
                writer = current
                note("file sink: " + file)
            }
            try {
                current.write(STAMP.format(Date()) + " " + PREFIX + " " + message + "\n")
                current.flush()
            } catch (_: Throwable) {
            }
        } finally {
            LOCK.unlock()
        }
    }

    /**
     * Opens the first directory that will take the file, and says why the others would not.
     * <p>
     * The reason is reported on the two logcat channels rather than into the file, because the file
     * is what failed: without it a silent sink and a sink that never opened look the same, which is
     * exactly how this one went unnoticed.
     * <p>
     * A file at its cap is rotated rather than left alone: leaving it stopped the writes for good,
     * so a long session kept a full file and nothing after it.
     */
    private fun open(): Writer? {
        val dirs = candidates()
        var index = 0
        while (index < dirs.size) {
            val dir = dirs.get(index)
            index++
            try {
                if (!dir.exists() && !dir.mkdirs()) {
                    note("no directory at " + dir)
                    continue
                }
                val target = File(dir, FILE_NAME)
                rotate(target)
                val opened = OutputStreamWriter(
                    FileOutputStream(target, true), StandardCharsets.UTF_8,
                )
                file = target
                return opened
            } catch (t: Throwable) {
                note("cannot write " + dir + " (" + t + ")")
            }
        }
        return null
    }

    /** Moves a full file aside so a fresh tail can be written. */
    private fun rotate(target: File) {
        if (!target.exists() || target.length() <= MAX_BYTES) {
            return
        }

        val previous = File(target.parentFile, FILE_NAME + ".1")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                Files.move(target.toPath(), previous.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (e: IOException) {
                note("rotate failed: " + e.message)
            }
            return
        }
        if (previous.exists() && !previous.delete()) {
            note("failed to delete old backup: " + previous)
        }
        if (!target.renameTo(previous)) {
            note("failed to rotate file to: " + previous)
        }
    }

    private fun note(message: String) {
        Log.w(TAG, message)
    }

    /**
     * The app-private external dir first, then internal app files, then the shared storage.
     * <p>
     * A plain directory on shared storage is not writable by an app from Android 10 on, so asking for
     * it first only produced a failure note before the real directory was tried. The shared path
     * stays as a fallback for a device where it is still allowed.
     */
    private fun candidates(): List<File> {
        val dirs = ArrayList<File>()
        val context = context()

        if (context != null) {
            val externalFiles = context.getExternalFilesDir(null)
            if (externalFiles != null) {
                dirs.add(externalFiles)
            }
            val internalFiles = context.filesDir
            if (internalFiles != null) {
                dirs.add(internalFiles)
            }
        }

        dirs.add(File(Environment.getExternalStorageDirectory(), "gg"))
        return dirs
    }

    @SuppressLint("PrivateApi")
    private fun context(): Context? {
        val known = AppContext.get()
        if (known != null) return known
        try {
            val activityThread = Reflect.findClass("android.app.ActivityThread") ?: return null
            val currentApplication = Reflect.method(activityThread, "currentApplication")
                ?: return null
            val application = currentApplication.invoke(null)
            if (application is Context) {
                return application.applicationContext
            }
        } catch (_: Throwable) {
        }
        return null
    }
}
