package com.tapocdev.packpulse.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.tapocdev.packpulse.data.storage.CameraCaptureTarget
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import java.io.File

class CameraMediaController(
    private val onLaunchPhoto: () -> Unit,
    private val onLaunchVideo: () -> Unit
) {
    fun openPhotoCamera() = onLaunchPhoto()
    fun openVideoCamera() = onLaunchVideo()
}

@Composable
fun rememberCameraMediaController(
    prefix: String,
    onPhotoCaptured: (File) -> Unit,
    onVideoCaptured: (File) -> Unit = {},
    onError: (String) -> Unit = {}
): CameraMediaController {
    val context = LocalContext.current
    var pendingPhotoTarget by remember { mutableStateOf<CameraCaptureTarget?>(null) }
    var pendingVideoTarget by remember { mutableStateOf<CameraCaptureTarget?>(null) }
    var pendingModeAfterPermission by remember { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val target = pendingPhotoTarget
        pendingPhotoTarget = null
        if (success && target != null && target.file.exists() && target.file.length() > 0L) {
            onPhotoCaptured(target.file)
        } else {
            target?.file?.delete()
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val target = pendingVideoTarget
        pendingVideoTarget = null
        if (success && target != null && target.file.exists() && target.file.length() > 0L) {
            onVideoCaptured(target.file)
        } else {
            target?.file?.delete()
        }
    }

    fun launchPhotoNow() {
        try {
            val target = DogMediaStorage.createCameraPhotoTarget(context, prefix)
            pendingPhotoTarget = target
            takePictureLauncher.launch(target.contentUri)
        } catch (e: Exception) {
            pendingPhotoTarget?.file?.delete()
            pendingPhotoTarget = null
            onError(e.message ?: "Unable to open camera for photo capture.")
        }
    }

    fun launchVideoNow() {
        try {
            val target = DogMediaStorage.createCameraVideoTarget(context, prefix)
            pendingVideoTarget = target
            captureVideoLauncher.launch(target.contentUri)
        } catch (e: Exception) {
            pendingVideoTarget?.file?.delete()
            pendingVideoTarget = null
            onError(e.message ?: "Unable to open camera for video capture.")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val mode = pendingModeAfterPermission
        pendingModeAfterPermission = null
        if (granted) {
            if (mode == "video") launchVideoNow() else launchPhotoNow()
        } else {
            onError("Camera permission is required to capture photos or videos.")
        }
    }

    fun requestOrLaunch(mode: String) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (mode == "video") launchVideoNow() else launchPhotoNow()
        } else {
            pendingModeAfterPermission = mode
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    return remember(context, prefix) {
        CameraMediaController(
            onLaunchPhoto = { requestOrLaunch("photo") },
            onLaunchVideo = { requestOrLaunch("video") }
        )
    }
}
