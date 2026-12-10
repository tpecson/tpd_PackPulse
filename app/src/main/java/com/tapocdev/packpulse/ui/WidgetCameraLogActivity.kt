package com.tapocdev.packpulse.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.tapocdev.packpulse.PackPulseApplication
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import com.tapocdev.packpulse.ui.components.DogAvatar
import com.tapocdev.packpulse.ui.components.rememberCameraMediaController
import com.tapocdev.packpulse.ui.components.rememberLocalImageBitmap
import com.tapocdev.packpulse.ui.theme.PackPulseTheme
import com.tapocdev.packpulse.widget.PackPulseWidgetUpdater
import com.tapocdev.packpulse.widget.formatWidgetTimestamp
import kotlinx.coroutines.launch

class WidgetCameraLogActivity : ComponentActivity() {

    private var requestedDogId by mutableLongStateOf(NO_ID)
    private var requestedTrackerId by mutableLongStateOf(NO_ID)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyIntentExtras(intent)

        val app = application as PackPulseApplication

        setContent {
            PackPulseTheme {
                WidgetCameraLogScreen(
                    dogId = requestedDogId,
                    trackerId = requestedTrackerId,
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
        requestedDogId = intent?.getLongExtra(EXTRA_DOG_ID, NO_ID) ?: NO_ID
        requestedTrackerId = intent?.getLongExtra(EXTRA_TRACKER_ID, NO_ID) ?: NO_ID
        if (requestedDogId != NO_ID) {
            val app = application as PackPulseApplication
            app.selectedDogStore.selectDog(requestedDogId)
            lifecycleScope.launch {
                PackPulseWidgetUpdater.selectDogAndRefresh(this@WidgetCameraLogActivity, requestedDogId)
            }
        }
    }

    companion object {
        const val EXTRA_DOG_ID = "com.tapocdev.packpulse.extra.CAMERA_DOG_ID"
        const val EXTRA_TRACKER_ID = "com.tapocdev.packpulse.extra.CAMERA_TRACKER_ID"
        private const val NO_ID = -1L

        fun createIntent(
            context: Context,
            dogId: Long,
            trackerId: Long
        ): Intent {
            return Intent(context, WidgetCameraLogActivity::class.java).apply {
                data = Uri.parse("packpulse://camera/$dogId/$trackerId")
                putExtra(EXTRA_DOG_ID, dogId)
                putExtra(EXTRA_TRACKER_ID, trackerId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetCameraLogScreen(
    dogId: Long,
    trackerId: Long,
    app: PackPulseApplication,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var dog by remember { mutableStateOf<DogProfile?>(null) }
    var tracker by remember { mutableStateOf<HealthTracker?>(null) }
    var isLoadingContext by remember { mutableStateOf(true) }
    var hasAutoLaunchedCamera by rememberSaveable(dogId, trackerId) { mutableStateOf(false) }

    var savedPath by rememberSaveable(dogId, trackerId) { mutableStateOf<String?>(null) }
    var savedLogId by rememberSaveable(dogId, trackerId) { mutableLongStateOf(-1L) }
    var savedTimestampMs by rememberSaveable(dogId, trackerId) { mutableLongStateOf(0L) }
    var notes by rememberSaveable(dogId, trackerId) { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var statusError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(dogId, trackerId) {
        isLoadingContext = true
        app.repository.ensureSeeded()
        val resolvedDog = if (dogId > 0L) app.repository.getDogById(dogId) else null
        val resolvedTracker = if (trackerId > 0L) app.repository.getTrackerById(trackerId) else null
        dog = resolvedDog
        tracker = resolvedTracker
        isLoadingContext = false
    }

    val isFacialGrowth = tracker?.builtInKey == HealthTracker.BUILTIN_FACIAL_GROWTH

    fun persistPhotoPath(path: String) {
        val targetDog = dog ?: return
        val now = System.currentTimeMillis()
        scope.launch {
            isSaving = true
            val insertedId = if (isFacialGrowth || tracker == null) {
                app.repository.addGrowthPhoto(
                    GrowthPhotoLog(
                        dogId = targetDog.id,
                        timestampEpochMs = now,
                        photoPath = path,
                        notes = notes.trim()
                    )
                )
            } else {
                val activeTracker = tracker!!
                app.repository.addCustomTrackerEntry(
                    CustomTrackerEntry(
                        trackerId = activeTracker.id,
                        dogId = targetDog.id,
                        timestampEpochMs = now,
                        valueText = path,
                        unit = activeTracker.unit,
                        notes = notes.trim()
                    )
                )
            }
            savedPath = path
            savedLogId = insertedId
            savedTimestampMs = now
            val label = tracker?.name ?: "Photo"
            PackPulseWidgetUpdater.selectDogAndRefresh(
                context = context,
                dogId = targetDog.id,
                feedback = "Photo logged ($label) • ${formatWidgetTimestamp(now, now)}",
                nowEpochMs = now
            )
            isSaving = false
        }
    }

    val cameraController = rememberCameraMediaController(
        prefix = "widget_img_${dogId}",
        onPhotoCaptured = { file ->
            val targetDog = dog ?: return@rememberCameraMediaController
            statusError = null
            isSaving = true
            scope.launch {
                val path = if (isFacialGrowth || tracker == null) {
                    DogMediaStorage.saveGrowthPhotoFromFile(context, targetDog.id, file)
                } else {
                    DogMediaStorage.saveSymptomMediaFromFile(context, targetDog.id, file, isVideo = false)
                }
                if (path != null) {
                    persistPhotoPath(path)
                } else {
                    statusError = "Could not save captured photo."
                    isSaving = false
                }
            }
        },
        onError = { message ->
            statusError = message
            isSaving = false
        }
    )

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetDog = dog
        if (uri != null && targetDog != null) {
            statusError = null
            isSaving = true
            scope.launch {
                val path = if (isFacialGrowth || tracker == null) {
                    DogMediaStorage.saveGrowthPhotoFromUri(context, targetDog.id, uri)
                } else {
                    DogMediaStorage.saveSymptomMediaFromUri(context, targetDog.id, uri)
                }
                if (path != null) {
                    persistPhotoPath(path)
                } else {
                    statusError = "Could not import selected photo."
                    isSaving = false
                }
            }
        }
    }

    // One-tap camera launch as soon as dog & tracker context finish loading
    LaunchedEffect(isLoadingContext, dog) {
        if (!isLoadingContext && dog != null && !hasAutoLaunchedCamera && savedPath == null) {
            hasAutoLaunchedCamera = true
            cameraController.openPhotoCamera()
        }
    }

    val previewBitmap by rememberLocalImageBitmap(savedPath)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val trackerTitle = tracker?.name ?: "Photo Log"
                    Text(
                        text = if (dog != null) "$trackerTitle • ${dog!!.name}" else trackerTitle,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close"
                        )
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
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val currentDog = dog
                if (isLoadingContext) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (currentDog != null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DogAvatar(dog = currentDog, size = 44.dp, selected = true)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tracker?.name ?: "Image Tracker",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = currentDog.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (statusError != null) {
                        Text(
                            text = statusError!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (isSaving) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Saving photo log...")
                        }
                    } else if (savedPath != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Logged at ${formatWidgetTimestamp(savedTimestampMs)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        previewBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = "Captured tracker photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp)
                                    .clip(MaterialTheme.shapes.large)
                            )
                        }

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Optional note (lighting, size, redness)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { cameraController.openPhotoCamera() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Another")
                            }
                            Button(
                                onClick = {
                                    val noteText = notes.trim()
                                    if (noteText.isNotEmpty() && savedLogId > 0L) {
                                        scope.launch {
                                            if (isFacialGrowth || tracker == null) {
                                                app.repository.updateGrowthPhoto(
                                                    GrowthPhotoLog(
                                                        id = savedLogId,
                                                        dogId = currentDog.id,
                                                        timestampEpochMs = savedTimestampMs,
                                                        photoPath = savedPath!!,
                                                        notes = noteText
                                                    )
                                                )
                                            } else {
                                                val activeTracker = tracker!!
                                                app.repository.updateCustomTrackerEntry(
                                                    CustomTrackerEntry(
                                                        id = savedLogId,
                                                        trackerId = activeTracker.id,
                                                        dogId = currentDog.id,
                                                        timestampEpochMs = savedTimestampMs,
                                                        valueText = savedPath!!,
                                                        unit = activeTracker.unit,
                                                        notes = noteText
                                                    )
                                                )
                                            }
                                            onDone()
                                        }
                                    } else {
                                        onDone()
                                    }
                                },
                                modifier = Modifier.weight(1.4f)
                            ) {
                                Text("Done")
                            }
                        }
                    } else {
                        Text(
                            text = "Capture a photo to log it directly to ${currentDog.name}'s timeline.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { cameraController.openPhotoCamera() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Camera")
                            }
                            OutlinedButton(
                                onClick = {
                                    galleryPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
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
}
