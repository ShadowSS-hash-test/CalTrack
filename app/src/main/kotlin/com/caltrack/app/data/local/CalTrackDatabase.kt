package com.caltrack.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class CalTrackConverters {
  @TypeConverter fun fromMealStatus(value: MealStatus): String = value.name

  @TypeConverter fun toMealStatus(value: String): MealStatus = MealStatus.valueOf(value)

  @TypeConverter fun fromItemSource(value: ItemSource): String = value.name

  @TypeConverter fun toItemSource(value: String): ItemSource = ItemSource.valueOf(value)
}

@Database(
  entities = [MealEntryEntity::class, MealItemEntity::class, FoodCacheEntity::class],
  version = 1,
  exportSchema = true,
)
@TypeConverters(CalTrackConverters::class)
abstract class CalTrackDatabase : RoomDatabase() {
  abstract fun dao(): CalTrackDao

  companion object {
    @Volatile private var INSTANCE: CalTrackDatabase? = null

    fun getInstance(context: Context): CalTrackDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                CalTrackDatabase::class.java,
                "caltrack.db",
              )
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
