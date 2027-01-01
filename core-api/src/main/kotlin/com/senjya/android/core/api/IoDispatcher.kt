package com.senjya.android.core.api

import javax.inject.Qualifier

/**
 * Identifies the IO coroutine dispatcher used by repositories for blocking
 * network, database, and filesystem work.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher
