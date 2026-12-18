package com.jomoj.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter fun fromMode(m: NotificationMode): String = m.name
    @TypeConverter fun toMode(s: String): NotificationMode =
        runCatching { NotificationMode.valueOf(s) }.getOrDefault(NotificationMode.FULL)
}

@Database(entities = [Clone::class], version = 1, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun clones(): CloneDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "jomoj.db").build()
    }
}
