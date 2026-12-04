package com.campusconnect.utils

import javax.inject.Inject
import javax.inject.Singleton

interface TimeProvider {
    fun nowMs(): Long
}

@Singleton
class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun nowMs(): Long = System.currentTimeMillis()
}
