package com.reda.kickflow.di

import com.reda.kickflow.offline.OfflineStorage
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// Same reason as PlayerManagerEntryPoint: a Service reads its singletons from
// here instead of using field injection.
@EntryPoint
@InstallIn(SingletonComponent::class)
interface OfflineEntryPoint {
    fun offlineStorage(): OfflineStorage
}
