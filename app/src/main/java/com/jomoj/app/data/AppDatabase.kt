package com.jomoj.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter fun fromMode(m: NotificationMode): String = m.name
    @TypeConverter fun toMode(s: String): NotificationMode =
        runCatching { NotificationMode.valueOf(s) }.getOrDefault(NotificationMode.FULL)
}

@Database(entities = [Clone::class], version = 2, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun clones(): CloneDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "jomoj.db")
                .addMigrations(MIGRATION_1_2)
                .build()

        /** Per-clone Vault options: relock delay and normal notifications while unlocked. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clones ADD COLUMN relockSeconds INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE clones ADD COLUMN normalWhileUnlocked INTEGER NOT NULL DEFAULT 1")
            }
        }
    }
}
