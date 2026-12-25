package app.onlynazril.extension.tiktok.contacts

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper

import java.lang.Integer as JavaInteger
import java.lang.reflect.Array as JavaArray
import java.lang.reflect.Method
import java.util.ArrayList

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.settings.ContactsSettings

/** Hooks for the remove-contacts-access-popup patch. */
object ContactsGuard {
    private const val READ_CONTACTS = "android.permission.READ_CONTACTS"
    private const val WRITE_CONTACTS = "android.permission.WRITE_CONTACTS"
    private const val CONTACTS_DIALOG = "follow_your_friends_dialog"
    private const val ONBOARDING_CONTACTS_DIALOG = "424_contact"
    private const val ACCESS_CONTACTS_DIALOG = "access_contact_dialog"
    private const val FIND_CONTACTS_DIALOG = "find_contacts_dialog"
    private const val CONTACT_PLATFORM = "CONTACT"
    private const val FACEBOOK_PLATFORM = "FACEBOOK"
    private const val EMAIL_PLATFORM = "EMAIL"
    private const val PERMISSION_GRANTED = 0
    private const val PERMISSION_DENIED = -1

    @JvmStatic
    fun shouldSkipDialog(key: String?): Boolean {
        if (!ContactsSettings.isEnabled()) return false
        if (!CONTACTS_DIALOG.equals(key) &&
            !ONBOARDING_CONTACTS_DIALOG.equals(key) &&
            !ACCESS_CONTACTS_DIALOG.equals(key) &&
            !FIND_CONTACTS_DIALOG.equals(key)
        ) {
            return false
        }
        Debug.print("contacts: skipped dialog " + key)
        return true
    }

    @JvmStatic
    fun shouldSkipContactDialog(): Boolean {
        if (!ContactsSettings.isEnabled()) return false
        Debug.print(
            "contacts: skipped dialog " + ACCESS_CONTACTS_DIALOG + "/" + FIND_CONTACTS_DIALOG,
        )
        return true
    }

    private fun contactsBlocked(permission: String?): Boolean {
        if (!ContactsSettings.isEnabled()) return false
        return READ_CONTACTS.equals(permission) || WRITE_CONTACTS.equals(permission)
    }

    @JvmStatic
    fun checkPermission(context: Context?, permission: String?, pid: Int, uid: Int): Int {
        if (context == null || permission == null) return PERMISSION_DENIED
        if (contactsBlocked(permission)) return PERMISSION_GRANTED
        return context.checkPermission(permission, pid, uid)
    }

    @JvmStatic
    fun checkSelfPermission(context: Context?, permission: String?): Int {
        if (context == null || permission == null) return PERMISSION_DENIED
        if (contactsBlocked(permission)) return PERMISSION_GRANTED
        return context.checkSelfPermission(permission)
    }

    @JvmStatic
    fun shouldShowRationale(activity: Activity?, permission: String?): Boolean {
        if (activity == null || permission == null) return false
        if (contactsBlocked(permission)) return false
        return activity.shouldShowRequestPermissionRationale(permission)
    }

    @JvmStatic
    fun fragmentShouldShowRationale(fragment: Any?, permission: String?): Boolean {
        if (fragment == null || permission == null) return false
        if (contactsBlocked(permission)) return false
        try {
            val method = findFragmentMethod(fragment.javaClass, "shouldShowRequestPermissionRationale", 1)
                ?: return false
            val params = method.parameterTypes
            if (params.get(0) !== String::class.java) return false
            val result = method.invoke(fragment, permission)
            return result is Boolean && result
        } catch (_: Throwable) {
            return false
        }
    }

    @JvmStatic
    fun requestPermissions(activity: Activity?, permissions: Array<String>?, requestCode: Int) {
        if (activity == null || permissions == null) return
        if (!ContactsSettings.isEnabled() || !hasContacts(permissions)) {
            activity.requestPermissions(permissions, requestCode)
            return
        }
        val remaining = withoutContacts(permissions)
        if (remaining.size == 0) {
            deliverActivityResult(activity, permissions, requestCode)
            return
        }
        activity.requestPermissions(remaining, requestCode)
    }

    @JvmStatic
    fun fragmentRequestPermissions(fragment: Any?, permissions: Array<String>?, requestCode: Int) {
        if (fragment == null || permissions == null) return
        if (!ContactsSettings.isEnabled() || !hasContacts(permissions)) {
            invokeFragmentPermissions(fragment, permissions, requestCode)
            return
        }
        val remaining = withoutContacts(permissions)
        if (remaining.size == 0) {
            deliverFragmentResult(fragment, permissions, requestCode)
            return
        }
        invokeFragmentPermissions(fragment, remaining, requestCode)
    }

    private fun hasContacts(permissions: Array<String>): Boolean {
        var index = 0
        while (index < permissions.size) {
            val permission = permissions.get(index)
            if (contactsBlocked(permission)) return true
            index++
        }
        return false
    }

    private fun withoutContacts(permissions: Array<String>): Array<String> {
        val remaining = ArrayList<String>(permissions.size)
        var index = 0
        while (index < permissions.size) {
            val permission = permissions.get(index)
            if (!contactsBlocked(permission)) remaining.add(permission)
            index++
        }
        val created = JavaArray.newInstance(String::class.java, remaining.size)
        if (created !is Array<*>) return permissions
        @Suppress("UNCHECKED_CAST")
        val out = created as Array<String>
        var outIndex = 0
        while (outIndex < remaining.size) {
            out.set(outIndex, remaining.get(outIndex))
            outIndex++
        }
        return out
    }

    private fun granted(permissions: Array<String>): IntArray {
        val result = IntArray(permissions.size)
        var index = 0
        while (index < result.size) {
            result.set(index, PERMISSION_GRANTED)
            index++
        }
        return result
    }

    private fun deliverActivityResult(
        activity: Activity,
        permissions: Array<String>,
        requestCode: Int,
    ) {
        val result = granted(permissions)
        Handler(Looper.getMainLooper()).post(object : Runnable {
            override fun run() {
                try {
                    activity.onRequestPermissionsResult(requestCode, permissions, result)
                } catch (_: Throwable) {
                }
            }
        })
    }

    private fun deliverFragmentResult(
        fragment: Any,
        permissions: Array<String>,
        requestCode: Int,
    ) {
        val result = granted(permissions)
        Handler(Looper.getMainLooper()).post(object : Runnable {
            override fun run() {
                try {
                    val method = findFragmentMethod(
                        fragment.javaClass,
                        "onRequestPermissionsResult",
                        3,
                    ) ?: return
                    val params = method.parameterTypes
                    if (params.get(0) !== JavaInteger.TYPE
                        || !params.get(1).isArray
                        || !params.get(2).isArray
                    ) {
                        return
                    }
                    method.invoke(fragment, JavaInteger.valueOf(requestCode), permissions, result)
                } catch (_: Throwable) {
                }
            }
        })
    }

    private fun invokeFragmentPermissions(fragment: Any, permissions: Array<String>, requestCode: Int) {
        try {
            val method = findFragmentMethod(fragment.javaClass, "requestPermissions", 2) ?: return
            val params = method.parameterTypes
            if (!params.get(0).isArray || params.get(1) !== JavaInteger.TYPE) return
            method.invoke(fragment, permissions, JavaInteger.valueOf(requestCode))
        } catch (_: Throwable) {
        }
    }

    private fun findFragmentMethod(owner: Class<*>, name: String, parameterCount: Int): Method? {
        var type: Class<*>? = owner
        while (type != null && type !== Any::class.java) {
            val methods = try { type.declaredMethods } catch (_: Throwable) { emptyArray() }
            var index = 0
            while (index < methods.size) {
                val method = methods.get(index)
                index++
                if (!name.equals(method.name)) continue
                if (method.parameterTypes.size != parameterCount) continue
                try {
                    method.isAccessible = true
                } catch (_: Throwable) {
                }
                return method
            }
            type = type.superclass
        }
        return null
    }

    @JvmStatic
    fun shouldSkipPermission(permission: String?): Boolean {
        if (!ContactsSettings.isEnabled()) return false
        if (!READ_CONTACTS.equals(permission) && !WRITE_CONTACTS.equals(permission)) return false
        Debug.print("contacts: skipped permission " + permission)
        return true
    }

    @JvmStatic
    fun shouldSkipContactAuth(platform: Any?): Boolean {
        if (!ContactsSettings.isEnabled() || platform !is Enum<*>) return false
        val name = platform.name
        if (!CONTACT_PLATFORM.equals(name)
            && !FACEBOOK_PLATFORM.equals(name)
            && !EMAIL_PLATFORM.equals(name)
        ) {
            return false
        }
        Debug.print("contacts: skipped auth " + name)
        return true
    }
}
