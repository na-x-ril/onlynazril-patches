package app.onlynazril.extension.tiktok.internal

import java.lang.reflect.AccessibleObject
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

/**
 * Minimal reflection helper - no HookStatus dependency to keep extension
 * standalone (always-on patch doesn't need diagnostic counters).
 * <p>
 * A lookup that fails is cached too. Without that the walk up the class hierarchy ran again on
 * every call, and the feed asks for four signals per item: an item whose payload has no
 * {@code isSoftAd} paid a failed {@code getDeclaredMethod} per item, per page, for the life of the
 * process. The miss is remembered in the same map as a hit, keyed by the same string, so both
 * paths cost one map read after the first call.
 * <p>
 * The maps are keyed by class name rather than by {@link Class} so a cached entry cannot hold a
 * class loader alive, and the values are {@link Object} because a lookup result also has to carry
 * the "asked, not there" answer. A field or a method instance is not {@code null} when it exists, so
 * one shared sentinel is enough to tell the two apart.
 */
object Reflect {
    private val METHOD_CACHE: MutableMap<String, MutableMap<String, Any>> = ConcurrentHashMap()
    private val FIELD_CACHE: MutableMap<String, MutableMap<String, Any>> = ConcurrentHashMap()
    private val CLASS_CACHE: MutableMap<String, Any> = ConcurrentHashMap()

    /** Stands in for "asked and not there", so a missing member is not looked for twice. */
    private val ABSENT = Any()

    /** Shared zero-argument array so a hot getter call allocates nothing for the varargs. */
    private val NO_ARGS = arrayOfNulls<Any>(0)

    private fun cached(
        cache: MutableMap<String, MutableMap<String, Any>>,
        owner: String,
        name: String,
    ): Any? {
        val members = cache.get(owner)
        return if (members == null) null else members.get(name)
    }

    private fun store(
        cache: MutableMap<String, MutableMap<String, Any>>,
        owner: String,
        name: String,
        value: Any,
    ) {
        val existing = cache.get(owner)
        if (existing != null) {
            existing.put(name, value)
            return
        }
        val created = ConcurrentHashMap<String, Any>()
        val previous = cache.putIfAbsent(owner, created)
        val members = previous ?: created
        members.put(name, value)
    }

    /** Opens a member for access and returns it, for call sites that scan members themselves. */
    @JvmStatic
    fun <T : AccessibleObject> accessible(member: T): T {
        member.isAccessible = true
        return member
    }

    /** Resolves a class by name once; a missing class is cached as absent too. */
    @JvmStatic
    fun findClass(name: String?): Class<*>? {
        if (name == null) return null
        val cachedValue = CLASS_CACHE.get(name)
        if (cachedValue != null) {
            return if (cachedValue === ABSENT) null else cachedValue as Class<*>
        }
        val found = try {
            Class.forName(name)
        } catch (_: Throwable) {
            null
        }
        CLASS_CACHE.put(name, found ?: ABSENT)
        return found
    }

    @JvmStatic
    fun method(type: Class<*>?, name: String?): Method? {
        if (type == null || name == null) return null
        val owner = type.name
        val cachedValue = cached(METHOD_CACHE, owner, name)
        if (cachedValue != null) {
            return if (cachedValue === ABSENT) null else cachedValue as Method
        }
        val found = findMethod(type, name)
        store(METHOD_CACHE, owner, name, found ?: ABSENT)
        return found
    }

    private fun findMethod(type: Class<*>, name: String): Method? {
        var current: Class<*>? = type
        while (current != null && current !== Any::class.java) {
            try {
                val found = current.getDeclaredMethod(name)
                found.isAccessible = true
                return found
            } catch (_: NoSuchMethodException) {
            } catch (_: Throwable) {
                // A member the runtime refuses to open is not a member this extension can use.
            }
            current = current.superclass
        }
        try {
            val found = type.getMethod(name)
            found.isAccessible = true
            return found
        } catch (_: Throwable) {
            return null
        }
    }

    /** Finds a method by exact parameter types, walking the class hierarchy, and caches it. */
    @JvmStatic
    fun declaredMethod(
        type: Class<*>?,
        name: String?,
        vararg parameterTypes: Class<*>,
    ): Method? {
        if (type == null || name == null) return null
        val signature = name + parameterTypes.joinToString(",", "(", ")") { it.name }
        val owner = type.name
        val cachedValue = cached(METHOD_CACHE, owner, signature)
        if (cachedValue != null) {
            return if (cachedValue === ABSENT) null else cachedValue as Method
        }
        val found = findDeclaredMethod(type, name, parameterTypes)
        store(METHOD_CACHE, owner, signature, found ?: ABSENT)
        return found
    }

    private fun findDeclaredMethod(
        type: Class<*>,
        name: String,
        parameterTypes: Array<out Class<*>>,
    ): Method? {
        var current: Class<*>? = type
        while (current != null && current !== Any::class.java) {
            try {
                val found = current.getDeclaredMethod(name, *parameterTypes)
                found.isAccessible = true
                return found
            } catch (_: Throwable) {
            }
            current = current.superclass
        }
        try {
            val found = type.getMethod(name, *parameterTypes)
            found.isAccessible = true
            return found
        } catch (_: Throwable) {
            return null
        }
    }

    @JvmStatic
    fun field(type: Class<*>?, name: String?): Field? {
        if (type == null || name == null) return null
        val owner = type.name
        val cachedValue = cached(FIELD_CACHE, owner, name)
        if (cachedValue != null) {
            return if (cachedValue === ABSENT) null else cachedValue as Field
        }
        val found = findField(type, name)
        store(FIELD_CACHE, owner, name, found ?: ABSENT)
        return found
    }

    private fun findField(type: Class<*>, name: String): Field? {
        var current: Class<*>? = type
        while (current != null && current !== Any::class.java) {
            try {
                val found = current.getDeclaredField(name)
                found.isAccessible = true
                return found
            } catch (_: NoSuchFieldException) {
            } catch (_: Throwable) {
            }
            current = current.superclass
        }
        return null
    }

    @JvmStatic
    fun property(obj: Any?, getter: String, fieldName: String): Any? {
        if (obj == null) return null
        val foundMethod = method(obj.javaClass, getter)
        if (foundMethod != null) {
            try {
                return foundMethod.invoke(obj, *NO_ARGS)
            } catch (_: Throwable) {
            }
        }
        val foundField = field(obj.javaClass, fieldName)
        if (foundField != null) {
            try {
                return foundField.get(obj)
            } catch (_: Throwable) {
            }
        }
        return null
    }

    /** Returns every declared field from the class up to `Object`, subclass fields first. */
    @JvmStatic
    fun allFields(type: Class<*>?): ArrayList<Field> {
        val fields = ArrayList<Field>()
        var current = type
        while (current != null && current !== Any::class.java) {
            val declared = try {
                current.declaredFields
            } catch (_: Throwable) {
                emptyArray()
            }
            var index = 0
            while (index < declared.size) {
                fields.add(declared[index])
                index++
            }
            current = current.superclass
        }
        return fields
    }

    @JvmStatic
    fun string(obj: Any?, getter: String, fieldName: String): String? {
        val value = property(obj, getter, fieldName)
        return if (value is String) value else null
    }

    @JvmStatic
    fun readField(obj: Any?, fieldName: String): Any? {
        if (obj == null) return null
        val found = field(obj.javaClass, fieldName)
        if (found != null) {
            try {
                return found.get(obj)
            } catch (_: Throwable) {
            }
        }
        return null
    }
}
