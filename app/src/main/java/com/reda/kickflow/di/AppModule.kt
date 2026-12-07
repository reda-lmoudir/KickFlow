package com.reda.kickflow.di

import com.reda.kickflow.data.account.KeystoreTokenCipher
import com.reda.kickflow.data.account.TokenCipher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// Settings and other singletons are constructor-injected; bindings land here as they appear.
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideTokenCipher(): TokenCipher = KeystoreTokenCipher()
}
