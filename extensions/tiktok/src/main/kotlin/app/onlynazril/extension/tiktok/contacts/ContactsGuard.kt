package app.onlynazril.extension.tiktok.contacts

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper

import java.lang.Integer as JavaInteger
import java.lang.reflect.Array as JavaArray
import java.lang.reflect.Method
import java.util.ArrayList
import java.util.List as JavaList

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.JavaCompat
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.ContactsSettings

/** Hooks for the remove-contacts-access-popup patch. */
object ContactsGuard {
    private const val READ_CONTACTS = "android.permission.READ_CONTACTS"
    private const val WRITE_CONTACTS = "android.permission.WRITE_CONTACTS"
    private const val CONTACTS_DIALOG = "follow_your_friends_dialog"
    private const val CONTACT_PLATFORM = "CONTACT"
    private const val FACEBOOK_PLATFORM = "FACEBOOK"
    private const val EMAIL_PLATFORM = "EMAIL"
    private const val CALLBACK_METHOD = "LIZ"
    private const val GRANTED_STATE = "GRANTED"
    private const val PERMISSION_GRANTED = 0
    private const val PERMISSION_DENIED = -1

    @JvmStatic
    fun shouldSkipDialog(key: String?): Boolean {
        if (!ContactsSettings.isEnabled() || !CONTACTS_DIALOG.equals(key)) return false
        Debug.print("contacts: skipped dialog " + key)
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

    /**
     * Answers a BPEA permission request with a granted result when it already carries READ_CONTACTS.
     * Returns false when the request has no contacts permission or cannot be answered safely.
     */
    @JvmStatic
    fun handleBpea(request: Any?, callback: Any?): Boolean {
        if (!ContactsSettings.isEnabled() || request == null || callback == null) return false
        try {
            if (!requestHasReadContacts(request)) return false
            val callbackMethod = findCallbackMethod(callback.javaClass) ?: return false
            val arrayType = callbackMethod.parameterTypes[0].componentType ?: return false
            val result = createGrantedResult(arrayType) ?: return false
            val granted = JavaArray.newInstance(arrayType, 1)
            JavaArray.set(granted, 0, result)
            callbackMethod.isAccessible = true
            callbackMethod.invoke(callback, granted)
            Debug.print("contacts: granted bpea")
            return true
        } catch (t: Throwable) {
            Debug.warn("contacts bpea hook failed", t)
            return false
        }
    }

    private fun requestHasReadContacts(request: Any): Boolean {
        val fields = Reflect.allFields(request.javaClass)
        var index = 0
        while (index < fields.size) {
            val field = fields.get(index)
            index++
            val fieldType = field.type.name
            if (JavaCompat.containsText(fieldType, "Cert;")) continue
            if (JavaCompat.containsText(fieldType, "WeakReference")) continue
            if (!JavaCompat.startsWith(fieldType, "L")) continue
            try {
                field.isAccessible = true
                val value = field.get(request)
                if (value != null && listFieldHasReadContacts(value)) return true
            } catch (_: Throwable) {
            }
        }
        return false
    }

    private fun listFieldHasReadContacts(holder: Any): Boolean {
        val fields = Reflect.allFields(holder.javaClass)
        var index = 0
        while (index < fields.size) {
            val field = fields.get(index)
            index++
            if (!JavaList::class.java.isAssignableFrom(field.type)) continue
            try {
                field.isAccessible = true
                val list = field.get(holder) as? JavaList<*> ?: continue
                var itemIndex = 0
                while (itemIndex < list.size) {
                    if (READ_CONTACTS.equals(list.get(itemIndex))) return true
                    itemIndex++
                }
            } catch (_: Throwable) {
            }
        }
        return false
    }

    private fun findCallbackMethod(callbackClass: Class<*>): Method? {
        var type: Class<*>? = callbackClass
        while (type != null && type !== Any::class.java) {
            val methods = try { type.declaredMethods } catch (_: Throwable) { emptyArray() }
            var index = 0
            while (index < methods.size) {
                val method = methods[index]
                index++
                if (!CALLBACK_METHOD.equals(method.name)) continue
                if (method.returnType !== Void.TYPE) continue
                if (method.parameterTypes.size != 1) continue
                if (!method.parameterTypes[0].isArray) continue
                return method
            }
            type = type.superclass
        }
        return null
    }

    private fun createGrantedResult(resultType: Class<*>): Any? {
        try {
            val constructors = resultType.constructors
            var index = 0
            while (index < constructors.size) {
                val constructor = constructors[index]
                index++
                val params = constructor.parameterTypes
                if (params.size != 2) continue
                val permissionParam = params[0]
                val direct = permissionParam === String::class.java
                val array = permissionParam.isArray &&
                    permissionParam.componentType === String::class.java
                if (!direct && !array) continue
                val enumType = params[1]
                val constants = enumType.enumConstants ?: continue
                var c = 0
                while (c < constants.size) {
                    val constant = constants[c]
                    c++
                    if (constant is Enum<*> && GRANTED_STATE.equals(constant.name)) {
                        if (direct) return constructor.newInstance(READ_CONTACTS, constant)
                        val permissions = JavaArray.newInstance(String::class.java, 1)
                        JavaArray.set(permissions, 0, READ_CONTACTS)
                        return constructor.newInstance(permissions, constant)
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return null
    }
}
