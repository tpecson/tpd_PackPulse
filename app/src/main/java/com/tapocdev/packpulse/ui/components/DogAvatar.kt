package com.tapocdev.packpulse.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.DogProfile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberLocalImageBitmap(
    path: String?,
    maxDimensionPx: Int = 512
): State<ImageBitmap?> = produceState<ImageBitmap?>(initialValue = null, path, maxDimensionPx) {
    value = if (path.isNullOrBlank()) {
        null
    } else {
        withContext(Dispatchers.IO) {
            decodeLocalBitmap(path, maxDimensionPx)
        }
    }
}

private fun decodeLocalBitmap(path: String, maxDimensionPx: Int): ImageBitmap? {
    val file = File(path)
    if (!file.exists() || !file.isFile) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return null

        var sampleSize = 1
        while (width / sampleSize > maxDimensionPx * 2 || height / sampleSize > maxDimensionPx * 2) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

fun avatarPresetIcon(preset: String): ImageVector = when (preset) {
    DogProfile.AVATAR_HEART -> Icons.Default.Favorite
    DogProfile.AVATAR_STAR -> Icons.Default.Star
    DogProfile.AVATAR_SUN -> Icons.Default.WbSunny
    DogProfile.AVATAR_SHIELD -> Icons.Default.Shield
    DogProfile.AVATAR_LEAF -> Icons.Default.Eco
    else -> Icons.Default.Pets
}

@Composable
fun avatarPresetContainerColor(preset: String): Color = when (preset) {
    DogProfile.AVATAR_HEART -> MaterialTheme.colorScheme.tertiaryContainer
    DogProfile.AVATAR_STAR -> MaterialTheme.colorScheme.secondaryContainer
    DogProfile.AVATAR_SUN -> MaterialTheme.colorScheme.tertiaryContainer
    DogProfile.AVATAR_SHIELD -> MaterialTheme.colorScheme.primaryContainer
    DogProfile.AVATAR_LEAF -> MaterialTheme.colorScheme.secondaryContainer
    else -> MaterialTheme.colorScheme.primaryContainer
}

@Composable
fun avatarPresetContentColor(preset: String): Color = when (preset) {
    DogProfile.AVATAR_HEART -> MaterialTheme.colorScheme.onTertiaryContainer
    DogProfile.AVATAR_STAR -> MaterialTheme.colorScheme.onSecondaryContainer
    DogProfile.AVATAR_SUN -> MaterialTheme.colorScheme.onTertiaryContainer
    DogProfile.AVATAR_SHIELD -> MaterialTheme.colorScheme.onPrimaryContainer
    DogProfile.AVATAR_LEAF -> MaterialTheme.colorScheme.onSecondaryContainer
    else -> MaterialTheme.colorScheme.onPrimaryContainer
}

@Composable
fun DogAvatar(
    dog: DogProfile,
    size: Dp,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    showEditBadge: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val bitmap = rememberLocalImageBitmap(dog.avatarPath).value
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val borderWidth = if (selected) 2.5.dp else 1.dp

    Box(
        modifier = modifier
            .size(size)
            .let { base ->
                if (onClick != null) base.clickable(onClick = onClick) else base
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(avatarPresetContainerColor(dog.avatarPreset))
                .border(borderWidth, borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "${dog.name} profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = avatarPresetIcon(dog.avatarPreset),
                    contentDescription = "${dog.name} default avatar",
                    tint = avatarPresetContentColor(dog.avatarPreset),
                    modifier = Modifier.size(size * 0.5f)
                )
            }
        }

        if (showEditBadge) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(26.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = "Change profile photo",
                    modifier = Modifier.padding(5.dp)
                )
            }
        }
    }
}

@Composable
fun AvatarPresetBadge(
    preset: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Box(
        modifier = modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(avatarPresetContainerColor(preset))
            .border(if (selected) 3.dp else 1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = avatarPresetIcon(preset),
            contentDescription = preset,
            tint = avatarPresetContentColor(preset),
            modifier = Modifier.size(26.dp)
        )
    }
}
