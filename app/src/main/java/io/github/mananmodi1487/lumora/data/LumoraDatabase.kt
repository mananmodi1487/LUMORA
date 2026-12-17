package io.github.mananmodi1487.lumora.data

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
import io.github.mananmodi1487.lumora.domain.model.CapturedPhotoItem
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "captured_media")
data class CapturedMediaEntity(
    @PrimaryKey val id: String,
    val mediaStoreUri: String,
    val originalBackupPath: String?,
    val displayName: String,
    val timestampMs: Long,
    val width: Int,
    val height: Int,
    val profileId: String,
    val profileName: String,
    val profileIntensity: Float,
    val modeUsed: String,
    val iso: Int?,
    val shutterSpeedNs: Long?,
    val focalLengthMm: Float?,
    val isVideo: Boolean,
    val durationMs: Long,
    val editRecipeJson: String?,
    val superResMethod: String? = null,
    val zoomUsed: Float = 1f,
    val isDigitalZoom: Boolean = false,
    val dngUri: String? = null
)

@Entity(tableName = "custom_profiles")
data class CustomProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val jsonPayload: String,
    val updatedAtMs: Long
)

@Dao
interface LumoraDao {
    @Query("SELECT * FROM captured_media ORDER BY timestampMs DESC")
    fun observeAllMedia(): Flow<List<CapturedMediaEntity>>

    @Query("SELECT * FROM captured_media WHERE id = :id LIMIT 1")
    suspend fun getMediaById(id: String): CapturedMediaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMedia(entity: CapturedMediaEntity)

    @Query("DELETE FROM captured_media WHERE id = :id")
    suspend fun deleteMediaById(id: String)

    @Query("SELECT * FROM custom_profiles ORDER BY updatedAtMs DESC")
    fun observeCustomProfiles(): Flow<List<CustomProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(entity: CustomProfileEntity)

    @Query("DELETE FROM custom_profiles WHERE id = :id")
    suspend fun deleteProfileById(id: String)
}

@Database(
    entities = [CapturedMediaEntity::class, CustomProfileEntity::class],
    version = 2,
    exportSchema = false
)
abstract class LumoraDatabase : RoomDatabase() {
    abstract fun lumoraDao(): LumoraDao

    companion object {
        @Volatile
        private var instance: LumoraDatabase? = null

        fun getInstance(context: Context): LumoraDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LumoraDatabase::class.java,
                    "lumora_camera.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

class CustomProfileRepository(private val dao: LumoraDao) {

    fun observeProfiles(): Flow<List<ColorGradeParams>> =
        dao.observeCustomProfiles().map { entities ->
            entities.mapNotNull { entity ->
                ProfileSerialization.fromJson(entity.jsonPayload)?.copy(
                    profileId = entity.id,
                    name = entity.name,
                    isBuiltIn = false,
                    updatedAtMs = entity.updatedAtMs
                )
            }
        }

    suspend fun saveProfile(params: ColorGradeParams) {
        val now = System.currentTimeMillis()
        val clean = params.copy(isBuiltIn = false, updatedAtMs = now)
        dao.upsertProfile(
            CustomProfileEntity(
                id = clean.profileId,
                name = clean.name,
                jsonPayload = ProfileSerialization.toJson(clean),
                updatedAtMs = now
            )
        )
    }

    suspend fun deleteProfile(profileId: String) {
        dao.deleteProfileById(profileId)
    }
}

fun CapturedMediaEntity.toDomain(): CapturedPhotoItem = CapturedPhotoItem(
    id = id,
    mediaStoreUri = mediaStoreUri,
    originalBackupPath = originalBackupPath,
    displayName = displayName,
    timestampMs = timestampMs,
    width = width,
    height = height,
    profileId = profileId,
    profileName = profileName,
    profileIntensity = profileIntensity,
    modeUsed = modeUsed,
    iso = iso,
    shutterSpeedNs = shutterSpeedNs,
    focalLengthMm = focalLengthMm,
    isVideo = isVideo,
    durationMs = durationMs,
    editRecipeJson = editRecipeJson,
    superResMethod = superResMethod,
    zoomUsed = zoomUsed,
    isDigitalZoom = isDigitalZoom,
    dngUri = dngUri
)

fun CapturedPhotoItem.toEntity(): CapturedMediaEntity = CapturedMediaEntity(
    id = id,
    mediaStoreUri = mediaStoreUri,
    originalBackupPath = originalBackupPath,
    displayName = displayName,
    timestampMs = timestampMs,
    width = width,
    height = height,
    profileId = profileId,
    profileName = profileName,
    profileIntensity = profileIntensity,
    modeUsed = modeUsed,
    iso = iso,
    shutterSpeedNs = shutterSpeedNs,
    focalLengthMm = focalLengthMm,
    isVideo = isVideo,
    durationMs = durationMs,
    editRecipeJson = editRecipeJson,
    superResMethod = superResMethod,
    zoomUsed = zoomUsed,
    isDigitalZoom = isDigitalZoom,
    dngUri = dngUri
)
