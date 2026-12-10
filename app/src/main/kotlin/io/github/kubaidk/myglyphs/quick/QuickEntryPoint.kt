package io.github.kubaidk.myglyphs.quick

import android.content.Context
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** Glance widgets and action callbacks are created by the framework, so Hilt cannot inject them. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface QuickEntryPoint {
    fun quickPlayer(): QuickPlayer
}

fun Context.quickPlayer(): QuickPlayer =
    EntryPointAccessors.fromApplication(applicationContext, QuickEntryPoint::class.java).quickPlayer()
