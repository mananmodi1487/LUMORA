package io.github.mananmodi1487.lumora.domain.model

data class CapturedPhotoItem(
    val id: String,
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
    val iso: Int? = null,
    val shutterSpeedNs: Long? = null,
    val focalLengthMm: Float? = null,
    val isVideo: Boolean = false,
    val durationMs: Long = 0L,
    val editRecipeJson: String? = null,
    val superResMethod: String? = null,
    val zoomUsed: Float = 1f,
    val isDigitalZoom: Boolean = false,
    val dngUri: String? = null
)
