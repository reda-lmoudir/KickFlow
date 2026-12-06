package com.reda.kickflow.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// Settings and other singletons are constructor-injected; bindings land here as they appear.
@Module
@InstallIn(SingletonComponent::class)
object AppModule
