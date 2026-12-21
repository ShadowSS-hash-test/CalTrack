package com.caltrack.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.caltrack.app.data.nutrition.NutritionMath

enum class MealStatus {
  PENDING,
  RESOLVED,
  FAILED,
  MANUAL,
}

enum class ItemSource {
  CACHE,
  GEMINI,
  USER_EDITED,
  MANUAL,
}

@Entity(
  tableName = "meal_entries",
  indices = [Index(value = ["dateIso"]), Index(value = ["createdAtEpochMs"])],
)
data class MealEntryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val dateIso: String,
  val createdAtEpochMs: Long,
  val rawInput: String,
  val status: MealStatus,
  val errorMessage: String? = null,
  val usedApi: Boolean = false,
)

@Entity(
  tableName = "meal_items",
  foreignKeys =
    [
      ForeignKey(
        entity = MealEntryEntity::class,
        parentColumns = ["id"],
        childColumns = ["mealId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index(value = ["mealId"])],
)
data class MealItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val mealId: Long,
  val name: String,
  val canonicalKey: String,
  val weightGrams: Double,
  val kcalPer100g: Double,
  val proteinPer100g: Double,
  val prepState: String,
  val assumptionNote: String,
  val confidence: String,
  val source: ItemSource,
) {
  val calories: Int
    get() = NutritionMath.calculateCalories(weightGrams, kcalPer100g)

  val proteinGrams: Double
    get() = NutritionMath.calculateProtein(weightGrams, proteinPer100g)
}

@Entity(tableName = "food_cache")
data class FoodCacheEntity(
  @PrimaryKey val canonicalKey: String,
  val displayName: String,
  val prepState: String,
  val kcalPer100g: Double,
  val proteinPer100g: Double,
  val defaultAssumption: String,
  val isUserVerified: Boolean = false,
  val useCount: Int = 1,
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

data class MealWithItems(
  @Embedded val meal: MealEntryEntity,
  @Relation(parentColumn = "id", entityColumn = "mealId") val items: List<MealItemEntity>,
) {
  val totalCalories: Int
    get() = items.sumOf { it.calories }

  val totalProteinGrams: Double
    get() = NutritionMath.roundOneDecimal(items.sumOf { it.proteinGrams })
}
