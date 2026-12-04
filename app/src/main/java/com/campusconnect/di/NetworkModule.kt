package com.campusconnect.di

import com.campusconnect.network.authentication.HttpFormPostAuthStrategy
import com.campusconnect.network.authentication.PortalAuthenticationStrategy
import com.campusconnect.network.authentication.WebViewPortalAuthStrategy
import com.campusconnect.network.captiveportal.AndroidCaptivePortalDetector
import com.campusconnect.network.captiveportal.CaptivePortalDetector
import com.campusconnect.network.captiveportal.DefaultPortalDiscoveryService
import com.campusconnect.network.captiveportal.PortalDiscoveryService
import com.campusconnect.network.connectivity.ConnectivityVerifier
import com.campusconnect.network.connectivity.HttpConnectivityVerifier
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NetworkModule {

    @Binds
    @Singleton
    abstract fun bindConnectivityVerifier(impl: HttpConnectivityVerifier): ConnectivityVerifier

    @Binds
    @Singleton
    abstract fun bindCaptivePortalDetector(impl: AndroidCaptivePortalDetector): CaptivePortalDetector

    @Binds
    @Singleton
    abstract fun bindPortalDiscoveryService(impl: DefaultPortalDiscoveryService): PortalDiscoveryService

    @Binds
    @IntoSet
    abstract fun bindWebViewStrategy(impl: WebViewPortalAuthStrategy): PortalAuthenticationStrategy

    @Binds
    @IntoSet
    abstract fun bindHttpFormStrategy(impl: HttpFormPostAuthStrategy): PortalAuthenticationStrategy
}
