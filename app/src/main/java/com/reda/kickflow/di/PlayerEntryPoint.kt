package com.reda.kickflow.di

import com.reda.kickflow.player.PlayerManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// Entry point for classes Hilt cannot constructor-inject (Activity, Service).
// Field injection (@Inject lateinit var) is avoided: Hilt 2.52's metadata
// reader cannot read Kotlin 2.1 metadata, and validating an injected field
// is the one path that reads it.
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PlayerManagerEntryPoint {
    fun playerManager(): PlayerManager
}
