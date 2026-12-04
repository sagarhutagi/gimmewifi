package com.campusconnect.di

import com.campusconnect.data.repositories.ActivityLogRepositoryImpl
import com.campusconnect.data.repositories.AuthenticationAccountRepositoryImpl
import com.campusconnect.data.repositories.CollegeProfileRepositoryImpl
import com.campusconnect.data.repositories.PortalConfigurationRepositoryImpl
import com.campusconnect.data.repositories.SettingsRepositoryImpl
import com.campusconnect.data.repositories.WifiNetworkRepositoryImpl
import com.campusconnect.domain.repositories.ActivityLogRepository
import com.campusconnect.domain.repositories.AuthenticationAccountRepository
import com.campusconnect.domain.repositories.CollegeProfileRepository
import com.campusconnect.domain.repositories.PortalConfigurationRepository
import com.campusconnect.domain.repositories.SettingsRepository
import com.campusconnect.domain.repositories.WifiNetworkRepository
import com.campusconnect.utils.SystemTimeProvider
import com.campusconnect.utils.TimeProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindTimeProvider(impl: SystemTimeProvider): TimeProvider

    @Binds
    @Singleton
    abstract fun bindCollegeProfileRepository(impl: CollegeProfileRepositoryImpl): CollegeProfileRepository

    @Binds
    @Singleton
    abstract fun bindWifiNetworkRepository(impl: WifiNetworkRepositoryImpl): WifiNetworkRepository

    @Binds
    @Singleton
    abstract fun bindPortalConfigurationRepository(impl: PortalConfigurationRepositoryImpl): PortalConfigurationRepository

    @Binds
    @Singleton
    abstract fun bindAuthenticationAccountRepository(impl: AuthenticationAccountRepositoryImpl): AuthenticationAccountRepository

    @Binds
    @Singleton
    abstract fun bindActivityLogRepository(impl: ActivityLogRepositoryImpl): ActivityLogRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
