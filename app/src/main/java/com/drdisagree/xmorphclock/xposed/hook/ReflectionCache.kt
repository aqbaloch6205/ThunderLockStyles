package com.drdisagree.xmorphclock.xposed.hook

import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

internal object ReflectionCache {

    private val fields = ConcurrentHashMap<Class<*>, ConcurrentHashMap<String, Optional<Field>>>()
    private val getters = ConcurrentHashMap<Class<*>, ConcurrentHashMap<String, Optional<Method>>>()

    fun field(type: Class<*>, name: String, lookup: () -> Field?): Field? =
        fields.getOrPut(type) { ConcurrentHashMap() }.getOrPut(name) { Optional.ofNullable(lookup()) }.orElse(null)

    fun getter(type: Class<*>, name: String, lookup: () -> Method?): Method? =
        getters.getOrPut(type) { ConcurrentHashMap() }.getOrPut(name) { Optional.ofNullable(lookup()) }.orElse(null)
}
