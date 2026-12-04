package com.campusconnect.di

import com.campusconnect.security.credential.CredentialProvider
import com.campusconnect.security.credential.SecureCredentialProvider
import com.campusconnect.security.encryption.CryptoEngine
import com.campusconnect.security.encryption.KeystoreCryptoManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SecurityModule {

    @Binds
    @Singleton
    abstract fun bindCryptoEngine(impl: KeystoreCryptoManager): CryptoEngine

    @Binds
    @Singleton
    abstract fun bindCredentialProvider(impl: SecureCredentialProvider): CredentialProvider
}
