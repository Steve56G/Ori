package com.ori.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ori.app.data.local.dao.HomeReminderDao
import com.ori.app.data.local.dao.HouseMemberDao
import com.ori.app.data.local.entity.HomeReminder
import com.ori.app.data.local.entity.HouseMember

@Database(
    entities = [HouseMember::class, HomeReminder::class],
    version = 2,
    exportSchema = true
)
abstract class OriDatabase : RoomDatabase() {

    abstract fun houseMemberDao(): HouseMemberDao
    abstract fun homeReminderDao(): HomeReminderDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE house_members ADD COLUMN createdByMemberId INTEGER")
                db.execSQL("ALTER TABLE home_reminders ADD COLUMN createdByMemberId INTEGER")
                db.execSQL(
                    "ALTER TABLE home_reminders ADD COLUMN privato INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_home_reminders_createdByMemberId " +
                        "ON home_reminders(createdByMemberId)"
                )
            }
        }

        @Volatile
        private var INSTANCE: OriDatabase? = null

        fun getInstance(context: Context): OriDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OriDatabase::class.java,
                    "ori_home.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
