package com.tapocdev.packpulse.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.tapocdev.packpulse.PackPulseApplication
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import com.tapocdev.packpulse.ui.components.DogAvatar
import com.tapocdev.packpulse.ui.components.rememberLocalImageBitmap
import com.tapocdev.packpulse.ui.theme.PackPulseTheme
import com.tapocdev.packpulse.widget.PackPulseWidgetUpdater
import com.tapocdev.packpulse.widget.formatWidgetTimestamp
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class GrowthPhotoCaptureActivity : ComponentActivity() {

    private var requestedDogId by mutableLongStateOf(NO_DOG_ID)
    private var launchedFromReminder by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyIntentExtras(intent)

        val app = application as PackPulseApplication

        setContent {
            PackPulseTheme {
                GrowthPhotoCaptureScreen(
                    requestedDogId = requestedDogId,
                    launchedFromReminder = launchedFromReminder,
                    app = app,
                    onDone = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIntentExtras(intent)
    }

    private fun applyIntentExtras(intent: Intent?) {
        requestedDogId = intent?.getLongExtra(EXTRA_DOG_ID, NO_DOG_ID) ?: NO_DOG_ID
        launchedFromReminder = intent?.getBooleanExtra(EXTRA_LAUNCHED_FROM_REMINDER, false) == true
        if (requestedDogId != NO_DOG_ID) {
            val app = application as PackPulseApplication
            app.selectedDogStore.selectDog(requestedDogId)
            lifecycleScope.launch {
                PackPulseWidgetUpdater.selectDogAndRefresh(this@GrowthPhotoCaptureActivity, requestedDogId)
            }
        }
    }

    companion object {
        const val EXTRA_DOG_ID = "com.tapocdev.packpulse.extra.GROWTH_CAPTURE_DOG_ID"
        const val EXTRA_LAUNCHED_FROM_REMINDER = "com.tapocdev.packpulse.extra.LAUNCHED_FROM_REMINDER"
        private const val NO_DOG_ID = -1L

        fun createIntent(
            context: Context,
            dogId: Long? = null,
            launchedFromReminder: Boolean = false
        ): Intent {
            return Intent(context, GrowthPhotoCaptureActivity::class.java).apply {
                val idSegment = dogId?.toString() ?: "default"
                data = "packpulse://growth-camera/$idSegment".toUri()
                if (dogId != null) {
                    putExtra(EXTRA_DOG_ID, dogId)
                }
                putExtra(EXTRA_LAUNCHED_FROM_REMINDER, launchedFromReminder)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun GrowthPhotoCaptureScreen(
    requestedDogId: Long,
    launchedFromReminder: Boolean,
    app: PackPulseApplication,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val isWideScreen = remember(windowAdaptiveInfo) {
        calculatePaneScaffoldDirective(windowAdaptiveInfo).maxHorizontalPartitions > 1
    }

    var dog by remember { mutableStateOf<DogProfile?>(null) }
    var previousPhotos by remember { mutableStateOf<List<GrowthPhotoLog>>(emptyList()) }
    var isLoadingContext by remember { mutableStateOf(true) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by rememberSaveable { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    var referencePhotoIndex by rememberSaveable(requestedDogId) { mutableIntStateOf(0) }
    var overlayEnabled by rememberSaveable(requestedDogId) { mutableStateOf(true) }
    var overlayAlpha by rememberSaveable(requestedDogId) { mutableFloatStateOf(0.35f) }
    var lensFacing by rememberSaveable { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashMode by rememberSaveable { mutableIntStateOf(ImageCapture.FLASH_MODE_AUTO) }
    var torchEnabled by rememberSaveable { mutableStateOf(false) }

    var capturedTempPath by rememberSaveable(requestedDogId) { mutableStateOf<String?>(null) }
    var capturedTimestampMs by rememberSaveable(requestedDogId) { mutableLongStateOf(0L) }
    var notes by rememberSaveable(requestedDogId) { mutableStateOf("") }
    var isCapturing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var statusError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(requestedDogId) {
        isLoadingContext = true
        app.repository.ensureSeeded()
        val dogs = app.repository.observeDogs().first { it.isNotEmpty() }
        val resolvedDog = when {
            requestedDogId > 0L -> dogs.find { it.id == requestedDogId }
            else -> {
                val activeTrackers = app.repository.observeAllActiveTrackers().first()
                val growthDogId = activeTrackers
                    .firstOrNull { it.builtInKey == HealthTracker.BUILTIN_FACIAL_GROWTH }
                    ?.dogId
                dogs.find { it.id == growthDogId }
                    ?: dogs.find { it.id == app.selectedDogStore.selectedDogId.value }
            }
        } ?: dogs.firstOrNull()

        dog = resolvedDog
        if (resolvedDog != null) {
            app.selectedDogStore.selectDog(resolvedDog.id)
            previousPhotos = app.repository.observeGrowthPhotos(resolvedDog.id).first()
                .filter { it.photoPath.isNotBlank() && File(it.photoPath).exists() }
        }
        isLoadingContext = false
    }

    LaunchedEffect(hasCameraPermission, permissionRequestedOnce, isLoadingContext) {
        if (!isLoadingContext && !hasCameraPermission && !permissionRequestedOnce) {
            permissionRequestedOnce = true
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetDog = dog ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            statusError = null
            isCapturing = true
            scope.launch {
                val tempFile = DogMediaStorage.createTempGrowthCaptureFile(context, targetDog.id)
                val copied = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        tempFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    tempFile.exists() && tempFile.length() > 0L
                }.getOrDefault(false)
                if (copied) {
                    capturedTempPath = tempFile.absolutePath
                    capturedTimestampMs = System.currentTimeMillis()
                } else {
                    tempFile.delete()
                    statusError = "Could not import selected photo."
                }
                isCapturing = false
            }
        }
    }

    val safeReferenceIndex = referencePhotoIndex.coerceIn(0, (previousPhotos.size - 1).coerceAtLeast(0))
    val referencePhoto = previousPhotos.getOrNull(safeReferenceIndex)
    val referenceBitmap by rememberLocalImageBitmap(referencePhoto?.photoPath, maxDimensionPx = 1280)
    val capturedBitmap by rememberLocalImageBitmap(capturedTempPath, maxDimensionPx = 1280)

    fun discardCapturedTemp() {
        capturedTempPath?.let { path ->
            runCatching { File(path).delete() }
        }
        capturedTempPath = null
        capturedTimestampMs = 0L
        statusError = null
    }

    fun saveCapturedPhoto() {
        val targetDog = dog ?: return
        val tempPath = capturedTempPath ?: return
        val tempFile = File(tempPath)
        if (!tempFile.exists()) {
            statusError = "Captured photo is no longer available. Please retake."
            return
        }
        isSaving = true
        statusError = null
        scope.launch {
            val savedPath = DogMediaStorage.saveGrowthPhotoFromFile(
                context = context,
                dogId = targetDog.id,
                sourceFile = tempFile,
                deleteSourceAfterCopy = true
            )
            if (savedPath == null) {
                statusError = "Could not save photo into growth_photos storage."
                isSaving = false
                return@launch
            }
            val timestamp = if (capturedTimestampMs > 0L) capturedTimestampMs else System.currentTimeMillis()
            app.repository.addGrowthPhoto(
                GrowthPhotoLog(
                    dogId = targetDog.id,
                    timestampEpochMs = timestamp,
                    photoPath = savedPath,
                    notes = notes.trim()
                )
            )
            PackPulseWidgetUpdater.selectDogAndRefresh(
                context = context,
                dogId = targetDog.id,
                feedback = "Growth photo saved • ${formatWidgetTimestamp(timestamp, timestamp)}",
                nowEpochMs = timestamp
            )
            isSaving = false
            onDone()
        }
    }

    if (isLoadingContext) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    val currentDog = dog
    if (currentDog == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Facial Growth Photo") },
                    navigationIcon = {
                        IconButton(onClick = onDone) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("No dog profiles available.")
            }
        }
        return
    }

    // Review & Save mode once a photo has been captured or imported
    if (capturedTempPath != null) {
        GrowthPhotoReviewScreen(
            dog = currentDog,
            capturedBitmap = capturedBitmap,
            capturedTimestampMs = capturedTimestampMs,
            referencePhoto = referencePhoto,
            referenceBitmap = referenceBitmap,
            notes = notes,
            onNotesChange = { notes = it },
            isSaving = isSaving,
            errorMessage = statusError,
            isWideScreen = isWideScreen,
            onRetake = ::discardCapturedTemp,
            onSave = ::saveCapturedPhoto,
            onClose = {
                discardCapturedTemp()
                onDone()
            }
        )
        return
    }

    // Camera permission gate with Gallery fallback
    if (!hasCameraPermission) {
        CameraPermissionGate(
            dog = currentDog,
            launchedFromReminder = launchedFromReminder,
            onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    "package:${context.packageName}".toUri()
                )
                context.startActivity(intent)
            },
            onPickFromGallery = {
                galleryPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onClose = onDone
        )
        return
    }

    // Live CameraX viewfinder with toggleable semi-transparent ghost overlay
    GrowthPhotoCameraXView(
        dog = currentDog,
        launchedFromReminder = launchedFromReminder,
        previousPhotos = previousPhotos,
        referencePhotoIndex = safeReferenceIndex,
        referenceBitmap = referenceBitmap,
        overlayEnabled = overlayEnabled && referenceBitmap != null,
        overlayAlpha = overlayAlpha,
        lensFacing = lensFacing,
        flashMode = flashMode,
        torchEnabled = torchEnabled,
        isCapturing = isCapturing,
        errorMessage = statusError,
        isWideScreen = isWideScreen,
        onToggleOverlay = { overlayEnabled = !overlayEnabled },
        onOverlayAlphaChange = { overlayAlpha = it },
        onCycleReferencePhoto = {
            if (previousPhotos.size > 1) {
                referencePhotoIndex = (safeReferenceIndex + 1) % previousPhotos.size
            }
        },
        onToggleLens = {
            torchEnabled = false
            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                CameraSelector.LENS_FACING_FRONT
            } else {
                CameraSelector.LENS_FACING_BACK
            }
        },
        onCycleFlash = {
            flashMode = when (flashMode) {
                ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_OFF
                else -> ImageCapture.FLASH_MODE_AUTO
            }
        },
        onToggleTorch = { torchEnabled = !torchEnabled },
        onPickFromGallery = {
            galleryPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onCaptureResult = { file, error ->
            isCapturing = false
            if (file != null) {
                statusError = null
                capturedTempPath = file.absolutePath
                capturedTimestampMs = System.currentTimeMillis()
            } else {
                statusError = error ?: "Failed to capture photo."
            }
        },
        onCaptureStart = {
            statusError = null
            isCapturing = true
        },
        onClose = onDone
    )
}

@Composable
private fun GrowthPhotoCameraXView(
    dog: DogProfile,
    launchedFromReminder: Boolean,
    previousPhotos: List<GrowthPhotoLog>,
    referencePhotoIndex: Int,
    referenceBitmap: ImageBitmap?,
    overlayEnabled: Boolean,
    overlayAlpha: Float,
    lensFacing: Int,
    flashMode: Int,
    torchEnabled: Boolean,
    isCapturing: Boolean,
    errorMessage: String?,
    isWideScreen: Boolean,
    onToggleOverlay: () -> Unit,
    onOverlayAlphaChange: (Float) -> Unit,
    onCycleReferencePhoto: () -> Unit,
    onToggleLens: () -> Unit,
    onCycleFlash: () -> Unit,
    onToggleTorch: () -> Unit,
    onPickFromGallery: () -> Unit,
    onCaptureStart: () -> Unit,
    onCaptureResult: (File?, String?) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var canSwitchLens by remember { mutableStateOf(false) }
    var cameraBindError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, lensFacing) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var providerRef: ProcessCameraProvider? = null

        val bindListener = Runnable {
            runCatching {
                val provider = providerFuture.get()
                providerRef = provider
                val hasBack = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                val hasFront = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                canSwitchLens = hasBack && hasFront

                val selector = if (lensFacing == CameraSelector.LENS_FACING_FRONT && hasFront) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setFlashMode(flashMode)
                    .build()

                provider.unbindAll()
                val viewPort = previewView.viewPort
                val camera = if (viewPort != null) {
                    val useCaseGroup = UseCaseGroup.Builder()
                        .addUseCase(preview)
                        .addUseCase(capture)
                        .setViewPort(viewPort)
                        .build()
                    provider.bindToLifecycle(lifecycleOwner, selector, useCaseGroup)
                } else {
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                }

                boundCamera = camera
                imageCapture = capture
                cameraBindError = null
            }.onFailure { err ->
                cameraBindError = err.localizedMessage ?: "Unable to start CameraX preview."
            }
        }

        providerFuture.addListener(bindListener, mainExecutor)

        onDispose {
            boundCamera?.cameraControl?.enableTorch(false)
            providerRef?.unbindAll()
            boundCamera = null
            imageCapture = null
        }
    }

    LaunchedEffect(flashMode, imageCapture) {
        imageCapture?.flashMode = flashMode
    }

    LaunchedEffect(torchEnabled, boundCamera) {
        val camera = boundCamera ?: return@LaunchedEffect
        if (camera.cameraInfo.hasFlashUnit()) {
            camera.cameraControl.enableTorch(torchEnabled)
        }
    }

    val referencePhoto = previousPhotos.getOrNull(referencePhotoIndex)
    val referenceDateLabel = remember(referencePhoto?.timestampEpochMs) {
        referencePhoto?.timestampEpochMs?.let {
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))
        }
    }

    fun triggerCapture() {
        val capture = imageCapture
        if (capture == null) {
            onCaptureResult(null, "Camera is still initializing.")
            return
        }
        onCaptureStart()
        val outputFile = DogMediaStorage.createTempGrowthCaptureFile(context, dog.id)
        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    onCaptureResult(outputFile, null)
                }

                override fun onError(exception: ImageCaptureException) {
                    outputFile.delete()
                    onCaptureResult(null, exception.localizedMessage ?: "Photo capture failed.")
                }
            }
        )
    }

    PackPulseTheme(darkTheme = true) {
        val hudContainerColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.62f)
        val hudContentColor = MaterialTheme.colorScheme.onSurface
        val controlsSurfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest

        val viewfinderContent: @Composable (Modifier) -> Unit = { modifier ->
            Box(
                modifier = modifier
                    .background(MaterialTheme.colorScheme.scrim)
            ) {
                AndroidView(
                    factory = {
                        previewView.apply {
                            setOnTouchListener { view, event ->
                                if (event.action == MotionEvent.ACTION_UP) {
                                    val factory = meteringPointFactory
                                    val point = factory.createPoint(event.x, event.y)
                                    val action = FocusMeteringAction.Builder(point)
                                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                        .build()
                                    boundCamera?.cameraControl?.startFocusAndMetering(action)
                                    view.performClick()
                                }
                                true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Faint semi-transparent ghost overlay of the previous growth photo
                if (overlayEnabled && referenceBitmap != null) {
                    Image(
                        bitmap = referenceBitmap,
                        contentDescription = "Previous growth photo alignment overlay",
                        contentScale = ContentScale.Crop,
                        alpha = overlayAlpha,
                        modifier = Modifier.fillMaxSize()
                    )
                    AlignmentGuideReticle(
                        guideTint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Top floating HUD
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = hudContainerColor,
                            contentColor = hudContentColor,
                            shape = MaterialTheme.shapes.extraLarge
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close camera"
                                    )
                                }
                                DogAvatar(dog = dog, size = 28.dp, selected = true)
                                Column {
                                    Text(
                                        text = "${dog.name} • Growth Photo",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (launchedFromReminder) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.NotificationsActive,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Scheduled check-in",
                                                color = MaterialTheme.colorScheme.tertiary,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                                FilledIconButton(
                                    onClick = onToggleTorch,
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = if (torchEnabled) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            hudContainerColor
                                        },
                                        contentColor = if (torchEnabled) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            hudContentColor
                                        }
                                    ),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Highlight,
                                        contentDescription = if (torchEnabled) "Turn torch off" else "Turn torch on"
                                    )
                                }
                            }
                            FilledIconButton(
                                onClick = onCycleFlash,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = hudContainerColor,
                                    contentColor = hudContentColor
                                ),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = when (flashMode) {
                                        ImageCapture.FLASH_MODE_ON -> Icons.Default.FlashOn
                                        ImageCapture.FLASH_MODE_OFF -> Icons.Default.FlashOff
                                        else -> Icons.Default.FlashAuto
                                    },
                                    contentDescription = "Flash mode"
                                )
                            }
                            if (canSwitchLens) {
                                FilledIconButton(
                                    onClick = onToggleLens,
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = hudContainerColor,
                                        contentColor = hudContentColor
                                    ),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Cameraswitch,
                                        contentDescription = "Switch camera"
                                    )
                                }
                            }
                        }
                    }

                    if (overlayEnabled && referenceDateLabel != null) {
                        Surface(
                            color = hudContainerColor,
                            contentColor = hudContentColor,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clickable(enabled = previousPhotos.size > 1, onClick = onCycleReferencePhoto)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                val countSuffix = if (previousPhotos.size > 1) {
                                    " (${referencePhotoIndex + 1}/${previousPhotos.size} • tap to switch)"
                                } else {
                                    ""
                                }
                                Text(
                                    text = "Aligning with $referenceDateLabel$countSuffix",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    } else if (previousPhotos.isEmpty()) {
                        Surface(
                            color = hudContainerColor,
                            contentColor = hudContentColor,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = "Baseline photo — future captures will overlay this frame",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    val combinedError = errorMessage ?: cameraBindError
                    if (combinedError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = combinedError,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        val controlsPanel: @Composable (Modifier) -> Unit = { modifier ->
            Surface(
                color = controlsSurfaceColor,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = modifier
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (referenceBitmap != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            FilterChip(
                                selected = overlayEnabled,
                                onClick = onToggleOverlay,
                                label = {
                                    Text(
                                        text = if (overlayEnabled) "Ghost Overlay: ON" else "Ghost Overlay: OFF",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (overlayEnabled) Icons.Default.Layers else Icons.Default.LayersClear,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )

                            if (overlayEnabled) {
                                Text(
                                    text = "${(overlayAlpha * 100).toInt()}%",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        if (overlayEnabled) {
                            Slider(
                                value = overlayAlpha,
                                onValueChange = onOverlayAlphaChange,
                                valueRange = 0.10f..0.70f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {}
                                .clip(MaterialTheme.shapes.medium)
                                .clickable(enabled = !isCapturing, onClick = onPickFromGallery)
                                .padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = "Gallery",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        // CameraX shutter button
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .border(4.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCapturing) {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                .semantics(mergeDescendants = true) {}
                                .clickable(enabled = !isCapturing && imageCapture != null) {
                                    triggerCapture()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCapturing) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Take growth photo",
                                    tint = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        if (previousPhotos.size > 1) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .semantics(mergeDescendants = true) {}
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable(onClick = onCycleReferencePhoto)
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Compare,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = "Ref #${referencePhotoIndex + 1}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(56.dp))
                        }
                    }
                }
            }
        }

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                viewfinderContent(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .fillMaxHeight()
                        .background(controlsSurfaceColor),
                    contentAlignment = Alignment.Center
                ) {
                    controlsPanel(Modifier.fillMaxWidth())
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                viewfinderContent(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                controlsPanel(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun AlignmentGuideReticle(
    guideTint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        val cornerLen = 28.dp.toPx()
        val insetX = size.width * 0.14f
        val insetY = size.height * 0.18f
        val left = insetX
        val right = size.width - insetX
        val top = insetY
        val bottom = size.height - insetY
        val guideColor = guideTint.copy(alpha = 0.55f)

        // Top-left
        drawLine(guideColor, Offset(left, top), Offset(left + cornerLen, top), stroke)
        drawLine(guideColor, Offset(left, top), Offset(left, top + cornerLen), stroke)
        // Top-right
        drawLine(guideColor, Offset(right, top), Offset(right - cornerLen, top), stroke)
        drawLine(guideColor, Offset(right, top), Offset(right, top + cornerLen), stroke)
        // Bottom-left
        drawLine(guideColor, Offset(left, bottom), Offset(left + cornerLen, bottom), stroke)
        drawLine(guideColor, Offset(left, bottom), Offset(left, bottom - cornerLen), stroke)
        // Bottom-right
        drawLine(guideColor, Offset(right, bottom), Offset(right - cornerLen, bottom), stroke)
        drawLine(guideColor, Offset(right, bottom), Offset(right, bottom - cornerLen), stroke)

        // Subtle center crosshair
        val cx = size.width / 2f
        val cy = size.height / 2f
        val cross = 10.dp.toPx()
        val crossColor = guideTint.copy(alpha = 0.35f)
        drawLine(crossColor, Offset(cx - cross, cy), Offset(cx + cross, cy), stroke)
        drawLine(crossColor, Offset(cx, cy - cross), Offset(cx, cy + cross), stroke)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GrowthPhotoReviewScreen(
    dog: DogProfile,
    capturedBitmap: ImageBitmap?,
    capturedTimestampMs: Long,
    referencePhoto: GrowthPhotoLog?,
    referenceBitmap: ImageBitmap?,
    notes: String,
    onNotesChange: (String) -> Unit,
    isSaving: Boolean,
    errorMessage: String?,
    isWideScreen: Boolean,
    onRetake: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit
) {
    var compareBlendMode by rememberSaveable { mutableStateOf(false) }
    var blendRatio by rememberSaveable { mutableFloatStateOf(0.5f) }
    val dateFormatter = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val shortDateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Review Growth Photo",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${dog.name} • ${dateFormatter.format(Date(capturedTimestampMs))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose, enabled = !isSaving) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = if (isWideScreen) 860.dp else 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (referenceBitmap != null && capturedBitmap != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !compareBlendMode,
                            onClick = { compareBlendMode = false },
                            label = { Text("Side-by-Side") }
                        )
                        FilterChip(
                            selected = compareBlendMode,
                            onClick = { compareBlendMode = true },
                            label = { Text("Overlay Blend") }
                        )
                    }

                    if (compareBlendMode) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(4f / 3f)
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(MaterialTheme.colorScheme.scrim)
                                ) {
                                    Image(
                                        bitmap = referenceBitmap,
                                        contentDescription = "Previous growth photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Image(
                                        bitmap = capturedBitmap,
                                        contentDescription = "Newly captured growth photo",
                                        contentScale = ContentScale.Crop,
                                        alpha = blendRatio,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Previous (${shortDateFormatter.format(Date(referencePhoto!!.timestampEpochMs))})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "New (${(blendRatio * 100).toInt()}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Slider(
                                    value = blendRatio,
                                    onValueChange = { blendRatio = it },
                                    valueRange = 0f..1f
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Previous • ${shortDateFormatter.format(Date(referencePhoto!!.timestampEpochMs))}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Image(
                                    bitmap = referenceBitmap,
                                    contentDescription = "Previous growth photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(3f / 4f)
                                        .clip(MaterialTheme.shapes.medium)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "New Capture",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Image(
                                    bitmap = capturedBitmap,
                                    contentDescription = "New growth photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(3f / 4f)
                                        .clip(MaterialTheme.shapes.medium)
                                )
                            }
                        }
                    }
                } else if (capturedBitmap != null) {
                    Image(
                        bitmap = capturedBitmap,
                        contentDescription = "Captured facial growth photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clip(MaterialTheme.shapes.large)
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = onNotesChange,
                    label = { Text("Notes (size, color, texture, lighting)") },
                    placeholder = { Text("e.g., Looks ~7.5 mm, no redness or swelling") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRetake,
                        enabled = !isSaving,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retake")
                    }
                    Button(
                        onClick = onSave,
                        enabled = !isSaving && capturedBitmap != null,
                        modifier = Modifier.weight(1.4f)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Saving...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Growth Photo")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CameraPermissionGate(
    dog: DogProfile,
    launchedFromReminder: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickFromGallery: () -> Unit,
    onClose: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Facial Growth Photo • ${dog.name}") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.widthIn(max = 500.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = if (launchedFromReminder) {
                            "Camera needed for ${dog.name}'s scheduled growth photo"
                        } else {
                            "Allow Camera access for aligned growth photos"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "PackPulse uses CameraX with a faint overlay of the previous photo to keep angle and distance consistent over time. Photos are stored privately in app storage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onRequestPermission,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Allow Camera")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenSettings,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("App Settings")
                        }
                        FilledTonalButton(
                            onClick = onPickFromGallery,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gallery")
                        }
                    }
                }
            }
        }
    }
}
