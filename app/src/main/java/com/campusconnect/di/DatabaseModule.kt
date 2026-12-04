package com.campusconnect.di

import android.content.Context
import androidx.room.Room
import com.campusconnect.data.dao.ActivityLogDao
import com.campusconnect.data.dao.AuthenticationAccountDao
import com.campusconnect.data.dao.CollegeProfileDao
import com.campusconnect.data.dao.PortalConfigurationDao
import com.campusconnect.data.dao.WifiNetworkDao
import com.campusconnect.data.database.CampusConnectDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): CampusConnectDatabase =
        Room.databaseBuilder(
            context,
            CampusConnectDatabase::class.java,
            CampusConnectDatabase.DATABASE_NAME
        )
            .addMigrations(*CampusConnectDatabase.ALL_MIGRATIONS)
            .build()

    @Provides
    fun provideCollegeProfileDao(db: CampusConnectDatabase): CollegeProfileDao =
        db.collegeProfileDao()

    @Provides
    fun provideWifiNetworkDao(db: CampusConnectDatabase): WifiNetworkDao =
        db.wifiNetworkDao()

    @Provides
    fun providePortalConfigurationDao(db: CampusConnectDatabase): PortalConfigurationDao =
        db.portalConfigurationDao()

    @Provides
    fun provideAuthenticationAccountDao(db: CampusConnectDatabase): AuthenticationAccountDao =
        db.authenticationAccountDao()

    @Provides
    fun provideActivityLogDao(db: CampusConnectDatabase): ActivityLogDao =
        db.activityLogDao()
}
