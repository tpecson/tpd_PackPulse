package com.tapocdev.packpulse.ui.sheets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import com.tapocdev.packpulse.ui.components.rememberCameraMediaController
import com.tapocdev.packpulse.ui.components.rememberLocalImageBitmap
import kotlinx.coroutines.launch

private sealed interface QuickSymptomOption {
    val key: String
    val label: String

    data object Urination : QuickSymptomOption {
        override val key: String = "builtin_urination"
        override val label: String = "Urination"
    }

    data object Cough : QuickSymptomOption {
        override val key: String = "builtin_cough"
        override val label: String = "Cough & Fatigue"
    }

    data object FacialGrowth : QuickSymptomOption {
        override val key: String = "builtin_growth"
        override val label: String = "Facial Growth"
    }

    data class CustomSymptom(val tracker: HealthTracker) : QuickSymptomOption {
        override val key: String = "tracker_${tracker.id}"
        override val label: String = tracker.name
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickSymptomEntrySheet(
    dog: DogProfile,
    symptomTrackers: List<HealthTracker>,
    initialTrackerId: Long? = null,
    onDismiss: () -> Unit,
    onLogBathroom: (bathroomType: String, notes: String) -> Unit,
    onLogCough: (fatigueLevel: String, episodeTag: String, notes: String) -> Unit,
    onLogGrowthPhoto: (photoPath: String, notes: String) -> Unit,
    onOpenGrowthPhotoCamera: () -> Unit = {},
    onLogCustomSymptom: (tracker: HealthTracker, valueText: String, notes: String) -> Unit,
    onCreateNewSymptomTracker: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val options = remember(symptomTrackers) {
        val list = mutableListOf<QuickSymptomOption>()
        val seenKeys = mutableSetOf<String>()

        // Put dog's active symptom trackers first
        symptomTrackers.filter { it.active }.forEach { tracker ->
            val option: QuickSymptomOption = when (tracker.builtInKey) {
                HealthTracker.BUILTIN_URINATION -> QuickSymptomOption.Urination
                HealthTracker.BUILTIN_COUGH -> QuickSymptomOption.Cough
                HealthTracker.BUILTIN_FACIAL_GROWTH -> QuickSymptomOption.FacialGrowth
                else -> QuickSymptomOption.CustomSymptom(tracker)
            }
            if (seenKeys.add(option.key)) list += option
        }

        // Always keep built-in quick options accessible
        listOf(
            QuickSymptomOption.Urination,
            QuickSymptomOption.Cough,
            QuickSymptomOption.FacialGrowth
        ).forEach { builtIn ->
            if (seenKeys.add(builtIn.key)) list += builtIn
        }

        // Also include inactive custom symptom trackers
        symptomTrackers.filter { !it.active && it.builtInKey == null }.forEach { tracker ->
            val option = QuickSymptomOption.CustomSymptom(tracker)
            if (seenKeys.add(option.key)) list += option
        }
        list
    }

    val initialOptionKey = remember(options, initialTrackerId, symptomTrackers) {
        val requestedTracker = initialTrackerId?.let { id -> symptomTrackers.find { it.id == id } }
        when (requestedTracker?.builtInKey) {
            HealthTracker.BUILTIN_URINATION -> QuickSymptomOption.Urination.key
            HealthTracker.BUILTIN_COUGH -> QuickSymptomOption.Cough.key
            HealthTracker.BUILTIN_FACIAL_GROWTH -> QuickSymptomOption.FacialGrowth.key
            null -> if (requestedTracker != null) {
                "tracker_${requestedTracker.id}"
            } else {
                options.firstOrNull()?.key ?: QuickSymptomOption.Urination.key
            }
            else -> options.firstOrNull()?.key ?: QuickSymptomOption.Urination.key
        }
    }

    var selectedKey by rememberSaveable(dog.id, initialTrackerId) { mutableStateOf(initialOptionKey) }
    val selectedOption = options.firstOrNull { it.key == selectedKey } ?: QuickSymptomOption.Urination

    // Bathroom state
    var bathroomType by rememberSaveable(dog.id) { mutableStateOf(BathroomLog.TYPE_NORMAL_URINATION) }

    // Cough state
    var fatigueLevel by rememberSaveable(dog.id) { mutableStateOf(CoughLog.FATIGUE_MILD) }
    var episodeTag by rememberSaveable(dog.id) { mutableStateOf("") }

    // Growth photo / custom media / numeric / counter state
    var valueText by rememberSaveable(dog.id, selectedKey) { mutableStateOf("") }
    var notes by rememberSaveable(dog.id) { mutableStateOf("") }
    var isSavingMedia by rememberSaveable(dog.id) { mutableStateOf(false) }
    var mediaError by rememberSaveable(dog.id) { mutableStateOf<String?>(null) }

    // Default Counter symptom value to "1"
    LaunchedEffect(selectedOption) {
        if (selectedOption is QuickSymptomOption.CustomSymptom) {
            val normalized = HealthTracker.normalizeSymptomType(selectedOption.tracker.trackerType)
            if (normalized == HealthTracker.TYPE_COUNTER && valueText.isBlank()) {
                valueText = "1"
            }
        }
    }

    val cameraController = rememberCameraMediaController(
        prefix = "quick_${dog.id}",
        onPhotoCaptured = { file ->
            mediaError = null
            isSavingMedia = true
            scope.launch {
                val path = if (selectedOption is QuickSymptomOption.FacialGrowth) {
                    DogMediaStorage.saveGrowthPhotoFromFile(context, dog.id, file)
                } else {
                    DogMediaStorage.saveSymptomMediaFromFile(context, dog.id, file, isVideo = false)
                }
                if (path != null) {
                    valueText = path
                } else {
                    mediaError = "Could not save captured photo."
                }
                isSavingMedia = false
            }
        },
        onVideoCaptured = { file ->
            mediaError = null
            isSavingMedia = true
            scope.launch {
                val path = DogMediaStorage.saveSymptomMediaFromFile(context, dog.id, file, isVideo = true)
                if (path != null) {
                    valueText = path
                } else {
                    mediaError = "Could not save recorded video."
                }
                isSavingMedia = false
            }
        },
        onError = { msg -> mediaError = msg }
    )

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            mediaError = null
            isSavingMedia = true
            scope.launch {
                val path = if (selectedOption is QuickSymptomOption.FacialGrowth) {
                    DogMediaStorage.saveGrowthPhotoFromUri(context, dog.id, uri)
                } else {
                    DogMediaStorage.saveSymptomMediaFromUri(context, dog.id, uri)
                }
                if (path != null) {
                    valueText = path
                }
                isSavingMedia = false
            }
        }
    }

    val canSave = !isSavingMedia && when (selectedOption) {
        is QuickSymptomOption.Urination -> true
        is QuickSymptomOption.Cough -> true
        is QuickSymptomOption.FacialGrowth -> valueText.isNotBlank() || notes.trim().isNotEmpty()
        is QuickSymptomOption.CustomSymptom -> valueText.trim().isNotEmpty()
    }

    val previewPath = if (
        (selectedOption is QuickSymptomOption.FacialGrowth ||
            (selectedOption is QuickSymptomOption.CustomSymptom &&
                HealthTracker.normalizeSymptomType(selectedOption.tracker.trackerType) == HealthTracker.TYPE_IMAGE_MEDIA)) &&
        valueText.isNotBlank() &&
        !DogMediaStorage.isVideoPath(valueText)
    ) {
        valueText
    } else {
        null
    }
    val previewBitmap by rememberLocalImageBitmap(previewPath)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Quick Symptom Entry • ${dog.name}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = "Select Symptom",
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                options.forEach { option ->
                    FilterChip(
                        selected = selectedOption.key == option.key,
                        onClick = {
                            if (selectedKey != option.key) {
                                selectedKey = option.key
                                valueText = ""
                                mediaError = null
                            }
                        },
                        label = { Text(option.label) }
                    )
                }
                AssistChip(
                    onClick = onCreateNewSymptomTracker,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("New Symptom") }
                )
            }

            HorizontalDivider()

            when (selectedOption) {
                is QuickSymptomOption.Urination -> {
                    val bathroomOptions = listOf(
                        BathroomLog.TYPE_NORMAL_URINATION to "Normal Urination",
                        BathroomLog.TYPE_FREQUENT_SMALL_VOLUME to "Frequent / Small",
                        BathroomLog.TYPE_ACCIDENT to "Accident",
                        BathroomLog.TYPE_BOWEL_MOVEMENT to "Bowel Movement"
                    )
                    Text(text = "Bathroom Type", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        bathroomOptions.forEach { (key, label) ->
                            FilterChip(
                                selected = bathroomType == key,
                                onClick = { bathroomType = key },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                is QuickSymptomOption.Cough -> {
                    val fatigueLevels = listOf(
                        CoughLog.FATIGUE_NONE to "None",
                        CoughLog.FATIGUE_MILD to "Mild",
                        CoughLog.FATIGUE_MODERATE to "Moderate",
                        CoughLog.FATIGUE_SEVERE to "Severe"
                    )
                    val tagPresets = listOf("After walk", "At rest", "Excitement", "Nighttime")

                    Text(text = "Fatigue Level", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        fatigueLevels.forEach { (key, label) ->
                            FilterChip(
                                selected = fatigueLevel == key,
                                onClick = { fatigueLevel = key },
                                label = { Text(label) }
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tagPresets.forEach { preset ->
                            AssistChip(
                                onClick = { episodeTag = preset },
                                label = { Text(preset) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = episodeTag,
                        onValueChange = { episodeTag = it },
                        label = { Text("Episode Context (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                is QuickSymptomOption.FacialGrowth -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !isSavingMedia,
                            onClick = { onOpenGrowthPhotoCamera() },
                            modifier = Modifier.weight(1.25f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Take Growth Photo")
                        }
                        OutlinedButton(
                            enabled = !isSavingMedia,
                            onClick = {
                                mediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(0.9f)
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

                is QuickSymptomOption.CustomSymptom -> {
                    val tracker = selectedOption.tracker
                    val effectiveType = HealthTracker.normalizeSymptomType(tracker.trackerType)
                    when (effectiveType) {
                        HealthTracker.TYPE_COUNTER -> {
                            val currentCount = valueText.trim().toIntOrNull() ?: 1
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                IconButton(
                                    onClick = { valueText = (currentCount - 1).coerceAtLeast(1).toString() }
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Decrease count")
                                }
                                OutlinedTextField(
                                    value = valueText,
                                    onValueChange = { valueText = it },
                                    label = { Text("Count *") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { valueText = (currentCount + 1).toString() }
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Increase count")
                                }
                            }
                        }

                        HealthTracker.TYPE_NUMERICAL_INPUT -> {
                            OutlinedTextField(
                                value = valueText,
                                onValueChange = { valueText = it },
                                label = {
                                    val unitSuffix = if (tracker.unit.isNotBlank()) " (${tracker.unit})" else ""
                                    Text("Value$unitSuffix *")
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    enabled = !isSavingMedia,
                                    onClick = { cameraController.openPhotoCamera() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Photo")
                                }
                                FilledTonalButton(
                                    enabled = !isSavingMedia,
                                    onClick = { cameraController.openVideoCamera() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Videocam,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Video")
                                }
                            }
                            OutlinedButton(
                                enabled = !isSavingMedia,
                                onClick = {
                                    mediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PermMedia,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Choose Photo or Video from Gallery")
                            }
                        }
                    }
                }
            }

            if (mediaError != null) {
                Text(
                    text = mediaError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap!!,
                    contentDescription = "Captured symptom preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(MaterialTheme.shapes.small)
                )
            } else if (
                (selectedOption is QuickSymptomOption.FacialGrowth ||
                    (selectedOption is QuickSymptomOption.CustomSymptom &&
                        HealthTracker.normalizeSymptomType(selectedOption.tracker.trackerType) == HealthTracker.TYPE_IMAGE_MEDIA)) &&
                valueText.isNotBlank()
            ) {
                val kind = if (DogMediaStorage.isVideoPath(valueText)) "Video" else "Photo"
                Text(
                    text = "$kind attached: ${valueText.substringAfterLast('/')}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = canSave,
                    onClick = {
                        when (selectedOption) {
                            is QuickSymptomOption.Urination -> onLogBathroom(bathroomType, notes)
                            is QuickSymptomOption.Cough -> onLogCough(fatigueLevel, episodeTag, notes)
                            is QuickSymptomOption.FacialGrowth -> onLogGrowthPhoto(valueText, notes)
                            is QuickSymptomOption.CustomSymptom -> onLogCustomSymptom(
                                selectedOption.tracker,
                                valueText,
                                notes
                            )
                        }
                    }
                ) {
                    Text("Log Symptom")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
