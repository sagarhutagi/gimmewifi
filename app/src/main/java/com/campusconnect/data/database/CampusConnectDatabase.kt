package com.campusconnect.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.campusconnect.data.dao.ActivityLogDao
import com.campusconnect.data.dao.AuthenticationAccountDao
import com.campusconnect.data.dao.CollegeProfileDao
import com.campusconnect.data.dao.PortalConfigurationDao
import com.campusconnect.data.dao.WifiNetworkDao
import com.campusconnect.data.entities.ActivityLogEntity
import com.campusconnect.data.entities.AuthenticationAccountEntity
import com.campusconnect.data.entities.CollegeProfileEntity
import com.campusconnect.data.entities.PortalConfigurationEntity
import com.campusconnect.data.entities.WifiNetworkEntity

@Database(
    entities = [
        CollegeProfileEntity::class,
        WifiNetworkEntity::class,
        PortalConfigurationEntity::class,
        AuthenticationAccountEntity::class,
        ActivityLogEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class CampusConnectDatabase : RoomDatabase() {
    abstract fun collegeProfileDao(): CollegeProfileDao
    abstract fun wifiNetworkDao(): WifiNetworkDao
    abstract fun portalConfigurationDao(): PortalConfigurationDao
    abstract fun authenticationAccountDao(): AuthenticationAccountDao
    abstract fun activityLogDao(): ActivityLogDao

    companion object {
        const val DATABASE_NAME = "campus_connect.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE portal_configurations ADD COLUMN allowUntrustedCertForPortalHost INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)

        @Suppress("UNUSED_PARAMETER")
        fun createEmptyMigration(startVersion: Int, endVersion: Int): Migration =
            object : Migration(startVersion, endVersion) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // Explicit schema migrations go here
                }
            }
    }
}
