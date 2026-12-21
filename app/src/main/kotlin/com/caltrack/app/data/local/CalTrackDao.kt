package com.caltrack.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CalTrackDao {

  @Transaction
  @Query("SELECT * FROM meal_entries WHERE dateIso = :dateIso ORDER BY createdAtEpochMs ASC")
  fun observeMealsForDate(dateIso: String): Flow<List<MealWithItems>>

  @Transaction
  @Query(
    "SELECT * FROM meal_entries WHERE dateIso >= :startDateIso AND dateIso <= :endDateIso ORDER BY dateIso ASC, createdAtEpochMs ASC"
  )
  fun observeMealsInRange(startDateIso: String, endDateIso: String): Flow<List<MealWithItems>>

  @Transaction
  @Query("SELECT * FROM meal_entries WHERE id = :mealId")
  suspend fun getMealWithItems(mealId: Long): MealWithItems?

  @Insert
  suspend fun insertMeal(meal: MealEntryEntity): Long

  @Update
  suspend fun updateMeal(meal: MealEntryEntity)

  @Query(
    "UPDATE meal_entries SET status = :status, errorMessage = :errorMessage, usedApi = :usedApi WHERE id = :mealId"
  )
  suspend fun updateMealStatus(
    mealId: Long,
    status: MealStatus,
    errorMessage: String?,
    usedApi: Boolean,
  )

  @Query("DELETE FROM meal_entries WHERE id = :mealId")
  suspend fun deleteMealById(mealId: Long)

  @Insert
  suspend fun insertItems(items: List<MealItemEntity>)

  @Insert
  suspend fun insertItem(item: MealItemEntity): Long

  @Update
  suspend fun updateItem(item: MealItemEntity)

  @Query("DELETE FROM meal_items WHERE id = :itemId")
  suspend fun deleteItemById(itemId: Long)

  @Query("DELETE FROM meal_items WHERE mealId = :mealId")
  suspend fun deleteItemsForMeal(mealId: Long)

  @Transaction
  suspend fun replaceMealItemsAndStatus(
    mealId: Long,
    items: List<MealItemEntity>,
    status: MealStatus,
    errorMessage: String?,
    usedApi: Boolean,
  ) {
    deleteItemsForMeal(mealId)
    if (items.isNotEmpty()) {
      insertItems(items)
    }
    updateMealStatus(mealId, status, errorMessage, usedApi)
  }

  // --- Food Cache ---

  @Query("SELECT * FROM food_cache ORDER BY isUserVerified DESC, useCount DESC, updatedAtEpochMs DESC")
  fun observeAllFoodCache(): Flow<List<FoodCacheEntity>>

  @Query("SELECT * FROM food_cache")
  suspend fun getAllFoodCacheOnce(): List<FoodCacheEntity>

  @Query("SELECT * FROM food_cache WHERE canonicalKey = :canonicalKey LIMIT 1")
  suspend fun getFoodCacheByKey(canonicalKey: String): FoodCacheEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFoodCache(food: FoodCacheEntity)

  @Query("UPDATE food_cache SET useCount = useCount + 1, updatedAtEpochMs = :nowMs WHERE canonicalKey = :canonicalKey")
  suspend fun incrementFoodUseCount(canonicalKey: String, nowMs: Long)

  @Query("DELETE FROM food_cache WHERE canonicalKey = :canonicalKey")
  suspend fun deleteFoodCacheByKey(canonicalKey: String)
}
