package com.example.game.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_progress")
data class PlayerProgressEntity(
    @PrimaryKey val id: Int = 1,
    val coins: Int = 1200,
    val selectedTractorId: String = "punjab_5911",
    val ownedTractorsCsv: String = "punjab_5911",
    val soundEnabled: Boolean = true,
    val steeringStyleOrdinal: Int = SteeringStyle.WHEEL.ordinal,
    val graphicsQualityOrdinal: Int = GraphicsQuality.HIGH.ordinal,
    val timePresetOrdinal: Int = TimePreset.DYNAMIC.ordinal,
    val weatherPresetOrdinal: Int = WeatherType.CLEAR.ordinal,
)

@Entity(tableName = "tractor_custom")
data class TractorCustomEntity(
    @PrimaryKey val tractorId: String,
    val serialized: String,
)

@Entity(tableName = "mission_records")
data class MissionRecordEntity(
    @PrimaryKey val missionId: Int,
    val bestStars: Int,
    val bestTimeSec: Int,
    val completedCount: Int,
)

@Dao
interface GameProgressDao {
    @Query("SELECT * FROM player_progress WHERE id = 1")
    fun observeProgress(): Flow<PlayerProgressEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProgress(progress: PlayerProgressEntity)

    @Query("SELECT * FROM tractor_custom")
    fun observeCustomizations(): Flow<List<TractorCustomEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCustomization(entity: TractorCustomEntity)

    @Query("SELECT * FROM mission_records")
    fun observeMissionRecords(): Flow<List<MissionRecordEntity>>

    @Query("SELECT * FROM mission_records WHERE missionId = :missionId")
    suspend fun getMissionRecord(missionId: Int): MissionRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMissionRecord(entity: MissionRecordEntity)

    @Query("DELETE FROM mission_records")
    suspend fun clearMissionRecords()
}

@Database(
    entities = [PlayerProgressEntity::class, TractorCustomEntity::class, MissionRecordEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun dao(): GameProgressDao

    companion object {
        @Volatile private var instance: GameDatabase? = null
        fun getInstance(context: Context): GameDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GameDatabase::class.java,
                    "indian_tractor_master.db",
                ).fallbackToDestructiveMigration(true).build().also { instance = it }
            }
    }
}

class GameRepository(private val dao: GameProgressDao) {
    val progressFlow: Flow<PlayerProgressEntity?> = dao.observeProgress()
    val customizationsFlow: Flow<List<TractorCustomEntity>> = dao.observeCustomizations()
    val missionRecordsFlow: Flow<List<MissionRecordEntity>> = dao.observeMissionRecords()

    suspend fun saveProgress(entity: PlayerProgressEntity) = dao.saveProgress(entity)

    suspend fun saveCustomization(tractorId: String, custom: TractorCustomization) =
        dao.saveCustomization(TractorCustomEntity(tractorId, custom.toSerialized()))

    suspend fun recordMissionCompletion(missionId: Int, stars: Int, timeSec: Int) {
        val existing = dao.getMissionRecord(missionId)
        val bestStars = maxOf(existing?.bestStars ?: 0, stars)
        val bestTime = if (existing == null || existing.bestTimeSec == 0) timeSec else minOf(existing.bestTimeSec, timeSec)
        val count = (existing?.completedCount ?: 0) + 1
        dao.saveMissionRecord(MissionRecordEntity(missionId, bestStars, bestTime, count))
    }

    suspend fun resetAllProgress() {
        dao.saveProgress(PlayerProgressEntity())
        dao.clearMissionRecords()
    }
}
