package com.tapocdev.packpulse.ui.sheets

import android.Manifest
import android.app.AlarmManager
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
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExposurePlus1
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.ai.AiApiConfigStore
import com.tapocdev.packpulse.data.ai.MedicationAiSummaryProvider
import com.tapocdev.packpulse.data.ai.MedicationAiSummaryResult
import com.tapocdev.packpulse.data.ai.PrescriptionTranscriber
import com.tapocdev.packpulse.data.ai.PrescriptionTranscriptionResult
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MedicationAiSummary
import com.tapocdev.packpulse.data.local.entity.MedicationIntervalUnit
import com.tapocdev.packpulse.data.local.entity.MedicationReminderOrdinal
import com.tapocdev.packpulse.data.local.entity.MedicationReminderRuleType
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.settings.AppSettingsState
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.QuickChooseMedicationPreset
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import com.tapocdev.packpulse.reminders.MedicationReminderNotificationManager
import com.tapocdev.packpulse.ui.components.AvatarPresetBadge
import com.tapocdev.packpulse.ui.components.DogAvatar
import com.tapocdev.packpulse.ui.components.rememberCameraMediaController
import com.tapocdev.packpulse.ui.components.rememberLocalImageBitmap
import com.tapocdev.packpulse.ui.viewmodel.SymptomTrackerTemplate
import java.io.File
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfilePictureSheet(
    dog: DogProfile,
    onDismiss: () -> Unit,
    onSaveAvatar: (avatarPath: String?, avatarPreset: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedPath by rememberSaveable(dog.id) { mutableStateOf(dog.avatarPath) }
    var selectedPreset by rememberSaveable(dog.id) { mutableStateOf(dog.avatarPreset) }
    var isSavingPhoto by rememberSaveable(dog.id) { mutableStateOf(false) }
    var cameraError by rememberSaveable(dog.id) { mutableStateOf<String?>(null) }

    val cameraController = rememberCameraMediaController(
        prefix = "avatar_${dog.id}",
        onPhotoCaptured = { file ->
            cameraError = null
            isSavingPhoto = true
            scope.launch {
                val savedPath = DogMediaStorage.saveDogAvatarFromFile(context, dog.id, file)
                if (savedPath != null) {
                    selectedPath = savedPath
                } else {
                    cameraError = "Could not save captured profile photo."
                }
                isSavingPhoto = false
            }
        },
        onError = { msg -> cameraError = msg }
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            cameraError = null
            isSavingPhoto = true
            scope.launch {
                val savedPath = DogMediaStorage.saveDogAvatarFromUri(context, dog.id, uri)
                if (savedPath != null) {
                    selectedPath = savedPath
                }
                isSavingPhoto = false
            }
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Change ${dog.name}'s Picture",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth()
            )

            DogAvatar(
                dog = dog.copy(avatarPath = selectedPath, avatarPreset = selectedPreset),
                size = 96.dp,
                selected = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    enabled = !isSavingPhoto,
                    onClick = { cameraController.openPhotoCamera() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Take Photo")
                }

                OutlinedButton(
                    enabled = !isSavingPhoto,
                    onClick = {
                        photoPickerLauncher.launch(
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
                    Text(if (isSavingPhoto) "Saving..." else "Gallery")
                }
            }

            if (cameraError != null) {
                Text(
                    text = cameraError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!selectedPath.isNullOrBlank()) {
                TextButton(
                    onClick = { selectedPath = null }
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset to Default Avatar")
                }
            }

            HorizontalDivider()

            Text(
                text = "Default Avatar Style",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DogProfile.defaultPresets.forEach { preset ->
                    AvatarPresetBadge(
                        preset = preset,
                        selected = selectedPath == null && selectedPreset == preset,
                        onClick = {
                            selectedPreset = preset
                            selectedPath = null
                        }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = !isSavingPhoto,
                    onClick = { onSaveAvatar(selectedPath, selectedPreset) }
                ) {
                    Text("Save Avatar")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MeasurementEntrySheet(
    dog: DogProfile,
    unitSystem: UnitSystem = UnitSystem.METRIC,
    measurementTypes: List<String> = AppSettingsState.defaultMeasurementTypes(),
    initialMeasurementLabel: String = "",
    onDismiss: () -> Unit,
    onSave: (
        weightKg: Double?,
        heightCm: Double?,
        measurementLabel: String,
        measurementValue: String,
        notes: String,
        updateBaseline: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val weightUnit = MeasurementUnitConverter.weightUnitLabel(unitSystem)
    val lengthUnit = MeasurementUnitConverter.lengthUnitLabel(unitSystem)

    var weightText by rememberSaveable(dog.id, unitSystem, initialMeasurementLabel) {
        mutableStateOf(
            if (initialMeasurementLabel.isNotBlank()) {
                ""
            } else {
                dog.weightKg?.let {
                    MeasurementUnitConverter.formatNumber(
                        MeasurementUnitConverter.weightKgToDisplay(it, unitSystem)
                    )
                }.orEmpty()
            }
        )
    }
    var heightText by rememberSaveable(dog.id, unitSystem, initialMeasurementLabel) {
        mutableStateOf(
            if (initialMeasurementLabel.isNotBlank()) {
                ""
            } else {
                dog.heightCm?.let {
                    MeasurementUnitConverter.formatNumber(
                        MeasurementUnitConverter.heightCmToDisplay(it, unitSystem)
                    )
                }.orEmpty()
            }
        )
    }
    var customLabel by rememberSaveable(dog.id, initialMeasurementLabel) {
        mutableStateOf(initialMeasurementLabel)
    }
    var customValue by rememberSaveable(dog.id) { mutableStateOf("") }
    var notes by rememberSaveable(dog.id) { mutableStateOf("") }
    var updateBaseline by rememberSaveable(dog.id) { mutableStateOf(true) }

    val parsedWeight = weightText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val parsedHeight = heightText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val weightInvalid = weightText.trim().isNotEmpty() && parsedWeight == null
    val heightInvalid = heightText.trim().isNotEmpty() && parsedHeight == null
    val hasAnyValue = parsedWeight != null || parsedHeight != null ||
        (customLabel.trim().isNotEmpty() && customValue.trim().isNotEmpty())
    val canSave = hasAnyValue && !weightInvalid && !heightInvalid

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
                text = "Log Measurement for ${dog.name}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("Weight ($weightUnit)") },
                    singleLine = true,
                    isError = weightInvalid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = it },
                    label = { Text("Height ($lengthUnit)") },
                    singleLine = true,
                    isError = heightInvalid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = updateBaseline,
                    onCheckedChange = { updateBaseline = it }
                )
                Text(
                    text = "Update ${dog.name}'s current profile weight & height",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            HorizontalDivider()

            Text(
                text = "Body / Growth Measurement",
                style = MaterialTheme.typography.titleSmall
            )
            if (measurementTypes.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    measurementTypes.forEach { preset ->
                        FilterChip(
                            selected = customLabel.equals(preset, ignoreCase = true),
                            onClick = { customLabel = preset },
                            label = { Text(preset) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = customLabel,
                onValueChange = { customLabel = it },
                label = { Text("Measurement Label") },
                placeholder = { Text("e.g., Back, Chest, Facial growth diameter") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = customValue,
                onValueChange = { customValue = it },
                label = { Text("Value & Unit") },
                placeholder = { Text(if (unitSystem == UnitSystem.IMPERIAL) "e.g., 18.5 in" else "e.g., 47 cm") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes") },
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
                        val canonicalWeightKg = parsedWeight?.let {
                            MeasurementUnitConverter.displayWeightToKg(it, unitSystem)
                        }
                        val canonicalHeightCm = parsedHeight?.let {
                            MeasurementUnitConverter.displayHeightToCm(it, unitSystem)
                        }
                        onSave(
                            canonicalWeightKg,
                            canonicalHeightCm,
                            customLabel,
                            customValue,
                            notes,
                            updateBaseline
                        )
                    }
                ) {
                    Text("Save Measurement")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MedicationEditorSheet(
    dogName: String,
    initialSchedule: MedicationSchedule,
    quickChooseMedications: List<QuickChooseMedicationPreset> = AppSettingsState.defaultMedicationQuickPresets(),
    prescriptionTranscriber: PrescriptionTranscriber? = null,
    medicationAiSummaryService: MedicationAiSummaryProvider? = null,
    aiApiConfigStore: AiApiConfigStore? = null,
    onOpenExactAlarmSettings: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (MedicationSchedule) -> Unit,
    onDelete: ((MedicationSchedule) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = initialSchedule.id != 0L

    var medicationName by rememberSaveable(initialSchedule.id) { mutableStateOf(initialSchedule.medicationName) }
    var dosage by rememberSaveable(initialSchedule.id) { mutableStateOf(initialSchedule.dosage) }
    var timesPerDayText by rememberSaveable(initialSchedule.id) {
        mutableStateOf(initialSchedule.timesPerDay.coerceAtLeast(1).toString())
    }
    var intervalValueText by rememberSaveable(initialSchedule.id) {
        mutableStateOf(initialSchedule.normalizedIntervalValue().toString())
    }
    var intervalUnitKey by rememberSaveable(initialSchedule.id) {
        mutableStateOf(initialSchedule.resolvedIntervalUnit().storageKey)
    }
    var intervalMenuExpanded by rememberSaveable(initialSchedule.id) { mutableStateOf(false) }

    var reminderEnabled by rememberSaveable(initialSchedule.id) {
        mutableStateOf(initialSchedule.reminderEnabled)
    }
    var reminderAlarmEnabled by rememberSaveable(initialSchedule.id) {
        mutableStateOf(initialSchedule.reminderAlarmEnabled)
    }
    var reminderRuleKey by rememberSaveable(initialSchedule.id) {
        mutableStateOf(
            initialSchedule.resolvedReminderRuleType()
                .takeIf { it != MedicationReminderRuleType.NONE }
                ?.storageKey
                ?: MedicationReminderRuleType.DAILY.storageKey
        )
    }
    var reminderDaysCsv by rememberSaveable(initialSchedule.id) {
        mutableStateOf(
            initialSchedule.reminderDaysOfWeek.ifBlank {
                MedicationSchedule.encodeDaysOfWeek(setOf(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY))
            }
        )
    }
    var reminderDayOfMonth by rememberSaveable(initialSchedule.id) {
        mutableIntStateOf(initialSchedule.reminderDayOfMonth.coerceIn(1, 31))
    }
    var reminderOrdinalWeek by rememberSaveable(initialSchedule.id) {
        mutableIntStateOf(initialSchedule.reminderOrdinalWeek)
    }
    var reminderOrdinalDayOfWeek by rememberSaveable(initialSchedule.id) {
        mutableIntStateOf(initialSchedule.reminderOrdinalDayOfWeek.coerceIn(1, 7))
    }
    var reminderHour by rememberSaveable(initialSchedule.id) {
        mutableIntStateOf(initialSchedule.reminderHour.coerceIn(0, 23))
    }
    var reminderMinute by rememberSaveable(initialSchedule.id) {
        mutableIntStateOf(initialSchedule.reminderMinute.coerceIn(0, 59))
    }
    var dayOfMonthMenuExpanded by rememberSaveable(initialSchedule.id) { mutableStateOf(false) }
    var ordinalWeekMenuExpanded by rememberSaveable(initialSchedule.id) { mutableStateOf(false) }
    var ordinalWeekdayMenuExpanded by rememberSaveable(initialSchedule.id) { mutableStateOf(false) }
    var hasNotificationPermission by remember {
        mutableStateOf(MedicationReminderNotificationManager.hasNotificationPermission(context))
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }
    val canScheduleExactAlarms = remember(context, reminderAlarmEnabled) {
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
    }

    var scheduleNotes by rememberSaveable(initialSchedule.id) { mutableStateOf(initialSchedule.scheduleNotes) }
    var active by rememberSaveable(initialSchedule.id) { mutableStateOf(initialSchedule.active) }
    var prescriptionPhotoPath by rememberSaveable(initialSchedule.id) {
        mutableStateOf(initialSchedule.prescriptionPhotoPath)
    }
    var prescriptionTranscript by rememberSaveable(initialSchedule.id) {
        mutableStateOf(initialSchedule.prescriptionTranscript)
    }

    var isTranscribing by rememberSaveable(initialSchedule.id) { mutableStateOf(false) }
    var aiStatusMessage by rememberSaveable(initialSchedule.id) { mutableStateOf<String?>(null) }
    var aiErrorMessage by rememberSaveable(initialSchedule.id) { mutableStateOf<String?>(null) }
    var scannedViaAiCard by rememberSaveable(initialSchedule.id) { mutableStateOf(false) }
    var photoUploadedManually by rememberSaveable(initialSchedule.id) { mutableStateOf(false) }
    var isUploadingManualPhoto by rememberSaveable(initialSchedule.id) { mutableStateOf(false) }
    var manualPhotoStatus by rememberSaveable(initialSchedule.id) { mutableStateOf<String?>(null) }
    var manualPhotoError by rememberSaveable(initialSchedule.id) { mutableStateOf<String?>(null) }
    val unsavedPhotoPaths = remember(initialSchedule.id) { linkedSetOf<String>() }

    fun replacePrescriptionPhoto(newPath: String?, fromManualUpload: Boolean) {
        val previous = prescriptionPhotoPath
        if (previous != null && previous != newPath && unsavedPhotoPaths.remove(previous)) {
            runCatching { File(previous).delete() }
        }
        if (!newPath.isNullOrBlank() && newPath != initialSchedule.prescriptionPhotoPath) {
            unsavedPhotoPaths += newPath
        }
        prescriptionPhotoPath = newPath
        when {
            newPath.isNullOrBlank() -> {
                scannedViaAiCard = false
                photoUploadedManually = false
            }

            fromManualUpload -> {
                photoUploadedManually = true
                scannedViaAiCard = false
            }

            else -> {
                scannedViaAiCard = true
                photoUploadedManually = false
            }
        }
    }

    fun handleDismiss() {
        unsavedPhotoPaths.toList().forEach { path ->
            runCatching { File(path).delete() }
        }
        unsavedPhotoPaths.clear()
        onDismiss()
    }
    var showApiKeyPanel by rememberSaveable(initialSchedule.id) { mutableStateOf(false) }
    var hasApiKey by rememberSaveable(initialSchedule.id) {
        mutableStateOf(aiApiConfigStore?.hasApiKey() == true)
    }
    var apiKeyInput by rememberSaveable(initialSchedule.id) {
        mutableStateOf(aiApiConfigStore?.getApiKey().orEmpty())
    }
    var modelNameInput by rememberSaveable(initialSchedule.id) {
        mutableStateOf(aiApiConfigStore?.getModelName() ?: AiApiConfigStore.DEFAULT_MODEL)
    }

    var aiMedicationSummary by remember(initialSchedule.id) { mutableStateOf<MedicationAiSummary?>(null) }
    var aiSummaryFromCache by remember(initialSchedule.id) { mutableStateOf(false) }
    var isLoadingAiSummary by remember(initialSchedule.id) { mutableStateOf(false) }
    var aiSummaryError by remember(initialSchedule.id) { mutableStateOf<String?>(null) }
    var showDetailedSummary by rememberSaveable(initialSchedule.id) { mutableStateOf(false) }
    var summaryRefreshNonce by remember(initialSchedule.id) { mutableIntStateOf(0) }
    var handledRefreshNonce by remember(initialSchedule.id) { mutableIntStateOf(0) }

    LaunchedEffect(medicationName, hasApiKey, summaryRefreshNonce, medicationAiSummaryService) {
        val isForcedRefresh = summaryRefreshNonce != handledRefreshNonce
        handledRefreshNonce = summaryRefreshNonce

        if (!hasApiKey || medicationAiSummaryService == null) {
            aiMedicationSummary = null
            aiSummaryError = null
            isLoadingAiSummary = false
            showDetailedSummary = false
            return@LaunchedEffect
        }

        val trimmedName = medicationName.trim()
        if (trimmedName.length < 3) {
            aiMedicationSummary = null
            aiSummaryError = null
            isLoadingAiSummary = false
            showDetailedSummary = false
            return@LaunchedEffect
        }

        if (!isForcedRefresh) {
            delay(450)
            showDetailedSummary = false
        }

        isLoadingAiSummary = true
        aiSummaryError = null
        when (
            val result = medicationAiSummaryService.getOrGenerateSummary(
                medicationName = trimmedName,
                dosage = dosage.trim(),
                forceRefresh = isForcedRefresh
            )
        ) {
            is MedicationAiSummaryResult.Success -> {
                aiMedicationSummary = result.summary
                aiSummaryFromCache = result.fromCache
                aiSummaryError = null
            }

            MedicationAiSummaryResult.MissingApiKey -> {
                hasApiKey = false
                aiMedicationSummary = null
                aiSummaryError = null
            }

            is MedicationAiSummaryResult.Error -> {
                if (!isForcedRefresh) {
                    aiMedicationSummary = null
                }
                aiSummaryError = result.message
            }
        }
        isLoadingAiSummary = false
    }

    fun transcribeSavedPhoto(savedPath: String) {
        replacePrescriptionPhoto(savedPath, fromManualUpload = false)
        manualPhotoStatus = null
        manualPhotoError = null
        val transcriber = prescriptionTranscriber
        if (transcriber == null) {
            isTranscribing = false
            aiStatusMessage = "Prescription photo saved."
            aiErrorMessage = null
            return
        }
        isTranscribing = true
        aiErrorMessage = null
        aiStatusMessage = "Transcribing prescription label with Cloud AI..."
        scope.launch {
            when (val result = transcriber.transcribePrescriptionImage(savedPath)) {
                is PrescriptionTranscriptionResult.Success -> {
                    val rx = result.prescription
                    if (rx.medicationName.isNotBlank()) medicationName = rx.medicationName
                    if (rx.dosage.isNotBlank()) dosage = rx.dosage
                    timesPerDayText = rx.timesPerDay.coerceAtLeast(1).toString()
                    intervalValueText = rx.intervalValue.coerceAtLeast(1).toString()
                    intervalUnitKey = MedicationIntervalUnit.fromKey(rx.intervalUnit).storageKey
                    if (rx.scheduleNotes.isNotBlank()) scheduleNotes = rx.scheduleNotes
                    prescriptionTranscript = rx.rawTranscript
                    aiStatusMessage = "Prescription photo saved & transcribed! Review fields below and save."
                    aiErrorMessage = null
                }

                PrescriptionTranscriptionResult.MissingApiKey -> {
                    aiStatusMessage = null
                    aiErrorMessage = "Photo saved. Add a Gemini Cloud AI API key below (or GEMINI_API_KEY in local.properties) to auto-transcribe."
                    showApiKeyPanel = true
                }

                is PrescriptionTranscriptionResult.Error -> {
                    aiStatusMessage = null
                    aiErrorMessage = "Photo saved, but AI transcription failed: ${result.message}"
                }
            }
            isTranscribing = false
        }
    }

    val cameraController = rememberCameraMediaController(
        prefix = "rx_${initialSchedule.dogId}",
        onPhotoCaptured = { file ->
            aiErrorMessage = null
            isTranscribing = true
            aiStatusMessage = "Saving captured prescription photo..."
            scope.launch {
                val savedPath = DogMediaStorage.savePrescriptionPhotoFromFile(
                    context = context,
                    dogId = initialSchedule.dogId,
                    sourceFile = file
                )
                if (savedPath != null) {
                    transcribeSavedPhoto(savedPath)
                } else {
                    isTranscribing = false
                    aiStatusMessage = null
                    aiErrorMessage = "Could not save captured prescription photo."
                }
            }
        },
        onError = { msg -> aiErrorMessage = msg }
    )

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            aiErrorMessage = null
            isTranscribing = true
            aiStatusMessage = "Importing prescription photo..."
            scope.launch {
                val savedPath = DogMediaStorage.savePrescriptionPhotoFromUri(
                    context = context,
                    dogId = initialSchedule.dogId,
                    sourceUri = uri
                )
                if (savedPath != null) {
                    transcribeSavedPhoto(savedPath)
                } else {
                    isTranscribing = false
                    aiStatusMessage = null
                    aiErrorMessage = "Could not import prescription photo."
                }
            }
        }
    }

    val manualCameraController = rememberCameraMediaController(
        prefix = "rx_manual_${initialSchedule.dogId}",
        onPhotoCaptured = { file ->
            manualPhotoError = null
            isUploadingManualPhoto = true
            manualPhotoStatus = "Saving prescription photo..."
            scope.launch {
                val savedPath = DogMediaStorage.savePrescriptionPhotoFromFile(
                    context = context,
                    dogId = initialSchedule.dogId,
                    sourceFile = file
                )
                if (savedPath != null) {
                    replacePrescriptionPhoto(savedPath, fromManualUpload = true)
                    manualPhotoStatus = "Prescription image saved for $dogName."
                } else {
                    manualPhotoStatus = null
                    manualPhotoError = "Could not save prescription photo."
                }
                isUploadingManualPhoto = false
            }
        },
        onError = { msg -> manualPhotoError = msg }
    )

    val manualGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            manualPhotoError = null
            isUploadingManualPhoto = true
            manualPhotoStatus = "Uploading prescription image..."
            scope.launch {
                val savedPath = DogMediaStorage.savePrescriptionPhotoFromUri(
                    context = context,
                    dogId = initialSchedule.dogId,
                    sourceUri = uri
                )
                if (savedPath != null) {
                    replacePrescriptionPhoto(savedPath, fromManualUpload = true)
                    manualPhotoStatus = "Prescription image saved for $dogName."
                } else {
                    manualPhotoStatus = null
                    manualPhotoError = "Could not import prescription image."
                }
                isUploadingManualPhoto = false
            }
        }
    }

    val parsedTimes = timesPerDayText.trim().toIntOrNull()
    val timesInvalid = parsedTimes == null || parsedTimes <= 0
    val parsedIntervalValue = intervalValueText.trim().toIntOrNull()
    val intervalValueInvalid = parsedIntervalValue == null || parsedIntervalValue <= 0
    val selectedIntervalUnit = MedicationIntervalUnit.fromKey(intervalUnitKey)
    val selectedReminderRule = MedicationReminderRuleType.fromKey(reminderRuleKey)
        .takeIf { it != MedicationReminderRuleType.NONE }
        ?: MedicationReminderRuleType.DAILY
    val selectedReminderDays = MedicationSchedule.decodeDaysOfWeek(reminderDaysCsv)
    val reminderInvalid = reminderEnabled &&
        selectedReminderRule == MedicationReminderRuleType.WEEKLY_DAYS &&
        selectedReminderDays.isEmpty()
    val canSave = !isTranscribing &&
        !isUploadingManualPhoto &&
        medicationName.trim().isNotEmpty() &&
        dosage.trim().isNotEmpty() &&
        !timesInvalid &&
        !intervalValueInvalid &&
        !reminderInvalid
    val prescriptionPreviewBitmap by rememberLocalImageBitmap(prescriptionPhotoPath)
    val showManualPhotoUpload = !scannedViaAiCard &&
        (prescriptionPhotoPath.isNullOrBlank() || photoUploadedManually)

    ModalBottomSheet(
        onDismissRequest = ::handleDismiss,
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
                text = if (isEditing) "Edit Medication" else "Add Medication for $dogName",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Scan Prescription (Cloud AI)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (aiApiConfigStore != null) {
                            TextButton(onClick = { showApiKeyPanel = !showApiKeyPanel }) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (hasApiKey) "API Key" else "Set Key")
                            }
                        }
                    }

                    Text(
                        text = "Capture a prescription bottle or vet label with the camera to transcribe and auto-fill medication details.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            enabled = !isTranscribing,
                            onClick = { cameraController.openPhotoCamera() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Camera Scan")
                        }
                        OutlinedButton(
                            enabled = !isTranscribing,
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

                    if (isTranscribing) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = aiStatusMessage ?: "Transcribing...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else if (aiStatusMessage != null) {
                        Text(
                            text = aiStatusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (aiErrorMessage != null) {
                        Text(
                            text = aiErrorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (showApiKeyPanel && aiApiConfigStore != null) {
                        HorizontalDivider()
                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = { apiKeyInput = it },
                            label = { Text("Gemini Cloud AI API Key") },
                            placeholder = { Text("Paste API key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = modelNameInput,
                            onValueChange = { modelNameInput = it },
                            label = { Text("Model Name") },
                            placeholder = { Text(AiApiConfigStore.DEFAULT_MODEL) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                        ) {
                            val capturedPath = prescriptionPhotoPath
                            if (!capturedPath.isNullOrBlank()) {
                                OutlinedButton(
                                    enabled = !isTranscribing,
                                    onClick = {
                                        aiApiConfigStore.saveApiKey(apiKeyInput)
                                        aiApiConfigStore.saveModelName(modelNameInput)
                                        hasApiKey = aiApiConfigStore.hasApiKey()
                                        showApiKeyPanel = false
                                        transcribeSavedPhoto(capturedPath)
                                    }
                                ) {
                                    Text("Save & Retry Scan")
                                }
                            }
                            Button(
                                onClick = {
                                    aiApiConfigStore.saveApiKey(apiKeyInput)
                                    aiApiConfigStore.saveModelName(modelNameInput)
                                    hasApiKey = aiApiConfigStore.hasApiKey()
                                    showApiKeyPanel = false
                                    aiStatusMessage = "Cloud AI API settings saved."
                                    aiErrorMessage = null
                                }
                            ) {
                                Text("Save Key")
                            }
                        }
                    }

                    if (!photoUploadedManually) {
                        prescriptionPreviewBitmap?.let { bmp ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Captured prescription photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(130.dp)
                                        .clip(MaterialTheme.shapes.small)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            replacePrescriptionPhoto(null, fromManualUpload = false)
                                            aiStatusMessage = "Prescription photo removed."
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Remove Photo")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isEditing) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Quick Choose",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickChooseMedications.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    medicationName = preset.medicationName
                                    dosage = preset.dosage
                                    timesPerDayText = preset.timesPerDay.coerceAtLeast(1).toString()
                                    intervalValueText = preset.intervalValue.coerceAtLeast(1).toString()
                                    intervalUnitKey = MedicationIntervalUnit.fromKey(preset.intervalUnit).storageKey
                                    scheduleNotes = preset.scheduleNotes
                                },
                                label = { Text(preset.chipLabel()) }
                            )
                        }
                        AssistChip(
                            onClick = {
                                timesPerDayText = "2"
                                intervalValueText = "8"
                                intervalUnitKey = MedicationIntervalUnit.HOURS.storageKey
                            },
                            label = { Text("2 every 8 hrs") }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = medicationName,
                onValueChange = { medicationName = it },
                label = { Text("Medication Name *") },
                placeholder = { Text("e.g., Simparica Trio or Proin") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = dosage,
                onValueChange = { dosage = it },
                label = { Text("Dosage *") },
                placeholder = { Text("e.g., 25 mg chewable or 1 tablet") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = timesPerDayText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.all { it.isDigit() }) {
                            timesPerDayText = input
                        }
                    },
                    label = { Text("Doses *") },
                    placeholder = { Text("1") },
                    singleLine = true,
                    isError = timesInvalid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.85f)
                )
                OutlinedTextField(
                    value = intervalValueText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.all { it.isDigit() }) {
                            intervalValueText = input
                        }
                    },
                    label = { Text("Every *") },
                    placeholder = { Text("1") },
                    singleLine = true,
                    isError = intervalValueInvalid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.85f)
                )
                ExposedDropdownMenuBox(
                    expanded = intervalMenuExpanded,
                    onExpandedChange = { intervalMenuExpanded = !intervalMenuExpanded },
                    modifier = Modifier.weight(1.3f)
                ) {
                    OutlinedTextField(
                        value = selectedIntervalUnit.dropdownLabel,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Interval *") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = intervalMenuExpanded)
                        },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = intervalMenuExpanded,
                        onDismissRequest = { intervalMenuExpanded = false }
                    ) {
                        MedicationIntervalUnit.entries.forEach { unit ->
                            DropdownMenuItem(
                                text = { Text(unit.dropdownLabel) },
                                onClick = {
                                    intervalUnitKey = unit.storageKey
                                    intervalMenuExpanded = false
                                },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                            )
                        }
                    }
                }
            }

            if (!timesInvalid && !intervalValueInvalid) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Schedule: ${
                            MedicationSchedule.formatScheduleSummary(
                                doseCount = parsedTimes ?: 1,
                                intervalValue = parsedIntervalValue ?: 1,
                                intervalUnit = selectedIntervalUnit
                            )
                        }",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (reminderAlarmEnabled && reminderEnabled) {
                                    Icons.Default.Alarm
                                } else {
                                    Icons.Default.NotificationsActive
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Dosage Schedule Notification",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "e.g., Every Tuesday & Wednesday, 1st of month, or last Thursday",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { enabled ->
                                reminderEnabled = enabled
                                if (enabled) {
                                    if (reminderRuleKey == MedicationSchedule.REMINDER_RULE_NONE) {
                                        reminderRuleKey = when (selectedIntervalUnit) {
                                            MedicationIntervalUnit.WEEK -> MedicationReminderRuleType.WEEKLY_DAYS.storageKey
                                            MedicationIntervalUnit.MONTH -> MedicationReminderRuleType.MONTHLY_DAY.storageKey
                                            else -> MedicationReminderRuleType.DAILY.storageKey
                                        }
                                    }
                                    if (!hasNotificationPermission) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            }
                        )
                    }

                    if (reminderEnabled) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MedicationReminderRuleType.selectableRules.forEach { rule ->
                                FilterChip(
                                    selected = selectedReminderRule == rule,
                                    onClick = { reminderRuleKey = rule.storageKey },
                                    label = { Text(rule.displayLabel) }
                                )
                            }
                        }

                        when (selectedReminderRule) {
                            MedicationReminderRuleType.NONE,
                            MedicationReminderRuleType.DAILY -> Unit

                            MedicationReminderRuleType.WEEKLY_DAYS -> {
                                val orderedDays = listOf(
                                    DayOfWeek.SUNDAY,
                                    DayOfWeek.MONDAY,
                                    DayOfWeek.TUESDAY,
                                    DayOfWeek.WEDNESDAY,
                                    DayOfWeek.THURSDAY,
                                    DayOfWeek.FRIDAY,
                                    DayOfWeek.SATURDAY
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    orderedDays.forEach { day ->
                                        val isSelected = day in selectedReminderDays
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                val updated = if (isSelected) {
                                                    selectedReminderDays - day
                                                } else {
                                                    selectedReminderDays + day
                                                }
                                                reminderDaysCsv = MedicationSchedule.encodeDaysOfWeek(updated)
                                            },
                                            label = {
                                                Text(day.getDisplayName(TextStyle.SHORT, Locale.US))
                                            }
                                        )
                                    }
                                }
                                if (selectedReminderDays.isEmpty()) {
                                    Text(
                                        text = "Choose at least one day of the week.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            MedicationReminderRuleType.MONTHLY_DAY -> {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(1, 15, 28, 31).forEach { quickDay ->
                                        FilterChip(
                                            selected = reminderDayOfMonth == quickDay,
                                            onClick = { reminderDayOfMonth = quickDay },
                                            label = { Text(MedicationSchedule.formatOrdinalDay(quickDay)) }
                                        )
                                    }
                                }
                                ExposedDropdownMenuBox(
                                    expanded = dayOfMonthMenuExpanded,
                                    onExpandedChange = { dayOfMonthMenuExpanded = !dayOfMonthMenuExpanded },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = "Every ${MedicationSchedule.formatOrdinalDay(reminderDayOfMonth)} of the Month",
                                        onValueChange = {},
                                        readOnly = true,
                                        singleLine = true,
                                        label = { Text("Day of Month") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = dayOfMonthMenuExpanded)
                                        },
                                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                        modifier = Modifier
                                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = dayOfMonthMenuExpanded,
                                        onDismissRequest = { dayOfMonthMenuExpanded = false }
                                    ) {
                                        (1..31).forEach { dayNum ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text("Every ${MedicationSchedule.formatOrdinalDay(dayNum)} of the Month")
                                                },
                                                onClick = {
                                                    reminderDayOfMonth = dayNum
                                                    dayOfMonthMenuExpanded = false
                                                },
                                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                            )
                                        }
                                    }
                                }
                            }

                            MedicationReminderRuleType.MONTHLY_ORDINAL_WEEKDAY -> {
                                val selectedOrdinal = MedicationReminderOrdinal.fromValue(reminderOrdinalWeek)
                                val selectedWeekday = DayOfWeek.of(reminderOrdinalDayOfWeek.coerceIn(1, 7))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ExposedDropdownMenuBox(
                                        expanded = ordinalWeekMenuExpanded,
                                        onExpandedChange = { ordinalWeekMenuExpanded = !ordinalWeekMenuExpanded },
                                        modifier = Modifier.weight(0.95f)
                                    ) {
                                        OutlinedTextField(
                                            value = selectedOrdinal.displayLabel.replaceFirstChar { it.uppercase() },
                                            onValueChange = {},
                                            readOnly = true,
                                            singleLine = true,
                                            label = { Text("Week") },
                                            trailingIcon = {
                                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = ordinalWeekMenuExpanded)
                                            },
                                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                            modifier = Modifier
                                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                                .fillMaxWidth()
                                        )
                                        ExposedDropdownMenu(
                                            expanded = ordinalWeekMenuExpanded,
                                            onDismissRequest = { ordinalWeekMenuExpanded = false }
                                        ) {
                                            MedicationReminderOrdinal.entries.forEach { ordinal ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(ordinal.displayLabel.replaceFirstChar { it.uppercase() })
                                                    },
                                                    onClick = {
                                                        reminderOrdinalWeek = ordinal.value
                                                        ordinalWeekMenuExpanded = false
                                                    },
                                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                                )
                                            }
                                        }
                                    }

                                    ExposedDropdownMenuBox(
                                        expanded = ordinalWeekdayMenuExpanded,
                                        onExpandedChange = { ordinalWeekdayMenuExpanded = !ordinalWeekdayMenuExpanded },
                                        modifier = Modifier.weight(1.35f)
                                    ) {
                                        OutlinedTextField(
                                            value = selectedWeekday.getDisplayName(TextStyle.FULL, Locale.US),
                                            onValueChange = {},
                                            readOnly = true,
                                            singleLine = true,
                                            label = { Text("Day") },
                                            trailingIcon = {
                                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = ordinalWeekdayMenuExpanded)
                                            },
                                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                            modifier = Modifier
                                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                                .fillMaxWidth()
                                        )
                                        ExposedDropdownMenu(
                                            expanded = ordinalWeekdayMenuExpanded,
                                            onDismissRequest = { ordinalWeekdayMenuExpanded = false }
                                        ) {
                                            DayOfWeek.entries.forEach { day ->
                                                DropdownMenuItem(
                                                    text = { Text(day.getDisplayName(TextStyle.FULL, Locale.US)) },
                                                    onClick = {
                                                        reminderOrdinalDayOfWeek = day.value
                                                        ordinalWeekdayMenuExpanded = false
                                                    },
                                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Time presets + steppers
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Reminder Time: ${MedicationSchedule.formatTime12Hour(reminderHour, reminderMinute)}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    8 to 0,
                                    12 to 0,
                                    18 to 0,
                                    20 to 0
                                ).forEach { (presetHour, presetMinute) ->
                                    FilterChip(
                                        selected = reminderHour == presetHour && reminderMinute == presetMinute,
                                        onClick = {
                                            reminderHour = presetHour
                                            reminderMinute = presetMinute
                                        },
                                        label = {
                                            Text(MedicationSchedule.formatTime12Hour(presetHour, presetMinute))
                                        }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { reminderHour = (reminderHour + 23) % 24 },
                                    modifier = Modifier.weight(1f)
                                ) { Text("-1 hr") }
                                OutlinedButton(
                                    onClick = { reminderHour = (reminderHour + 1) % 24 },
                                    modifier = Modifier.weight(1f)
                                ) { Text("+1 hr") }
                                OutlinedButton(
                                    onClick = { reminderMinute = (reminderMinute + 15) % 60 },
                                    modifier = Modifier.weight(1f)
                                ) { Text("+15m") }
                            }
                        }

                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = MedicationSchedule.formatReminderSummary(
                                    ruleType = selectedReminderRule,
                                    daysOfWeek = selectedReminderDays,
                                    dayOfMonth = reminderDayOfMonth,
                                    ordinalWeek = reminderOrdinalWeek,
                                    ordinalDayOfWeek = DayOfWeek.of(reminderOrdinalDayOfWeek.coerceIn(1, 7)),
                                    hour = reminderHour,
                                    minute = reminderMinute,
                                    alarmEnabled = reminderAlarmEnabled
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = reminderAlarmEnabled,
                                onCheckedChange = { reminderAlarmEnabled = it }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable Alarm",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (reminderAlarmEnabled) {
                                        "Rings as a high-priority dosage alarm alert."
                                    } else {
                                        "Sends a standard dosage notification."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (reminderAlarmEnabled && !canScheduleExactAlarms) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Exact alarm permission recommended for on-time alarms.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenExactAlarmSettings) {
                                    Text("Allow")
                                }
                            }
                        }

                        if (!hasNotificationPermission) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Notifications permission is needed to show dosage alerts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                ) {
                                    Text("Enable")
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = scheduleNotes,
                onValueChange = { scheduleNotes = it },
                label = { Text("Dosing Schedule & Notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (prescriptionTranscript.isNotBlank()) {
                OutlinedTextField(
                    value = prescriptionTranscript,
                    onValueChange = { prescriptionTranscript = it },
                    label = { Text("AI Prescription Transcription") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Active Prescription",
                    style = MaterialTheme.typography.bodyLarge
                )
                Switch(
                    checked = active,
                    onCheckedChange = { active = it }
                )
            }

            if (showManualPhotoUpload) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Prescription Image",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Upload or capture a photo of the prescription or bottle label for $dogName.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (photoUploadedManually) {
                            prescriptionPreviewBitmap?.let { bmp ->
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "Uploaded prescription image",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(130.dp)
                                            .clip(MaterialTheme.shapes.small)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = {
                                                replacePrescriptionPhoto(null, fromManualUpload = true)
                                                manualPhotoStatus = "Prescription image removed."
                                                manualPhotoError = null
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Remove Image")
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                enabled = !isUploadingManualPhoto && !isTranscribing,
                                onClick = {
                                    manualGalleryPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isUploadingManualPhoto) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.UploadFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (photoUploadedManually && !prescriptionPhotoPath.isNullOrBlank()) {
                                        "Replace Prescription Image"
                                    } else {
                                        "Upload Prescription Image"
                                    }
                                )
                            }
                            OutlinedButton(
                                enabled = !isUploadingManualPhoto && !isTranscribing,
                                onClick = { manualCameraController.openPhotoCamera() }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Take prescription photo",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Camera")
                            }
                        }

                        if (manualPhotoStatus != null) {
                            Text(
                                text = manualPhotoStatus.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (manualPhotoError != null) {
                            Text(
                                text = manualPhotoError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEditing && onDelete != null) {
                    TextButton(onClick = { onDelete(initialSchedule) }) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row {
                    TextButton(onClick = ::handleDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = canSave,
                        onClick = {
                            unsavedPhotoPaths.clear()
                            onSave(
                                initialSchedule.copy(
                                    medicationName = medicationName.trim(),
                                    dosage = dosage.trim(),
                                    timesPerDay = parsedTimes ?: 1,
                                    intervalValue = parsedIntervalValue ?: 1,
                                    intervalUnit = selectedIntervalUnit.storageKey,
                                    scheduleNotes = scheduleNotes.trim(),
                                    active = active,
                                    prescriptionPhotoPath = prescriptionPhotoPath,
                                    prescriptionTranscript = prescriptionTranscript.trim(),
                                    reminderEnabled = reminderEnabled,
                                    reminderAlarmEnabled = reminderEnabled && reminderAlarmEnabled,
                                    reminderRuleType = if (reminderEnabled) {
                                        selectedReminderRule.storageKey
                                    } else {
                                        MedicationSchedule.REMINDER_RULE_NONE
                                    },
                                    reminderDaysOfWeek = if (
                                        reminderEnabled && selectedReminderRule == MedicationReminderRuleType.WEEKLY_DAYS
                                    ) {
                                        MedicationSchedule.encodeDaysOfWeek(selectedReminderDays)
                                    } else {
                                        ""
                                    },
                                    reminderDayOfMonth = reminderDayOfMonth.coerceIn(1, 31),
                                    reminderOrdinalWeek = reminderOrdinalWeek,
                                    reminderOrdinalDayOfWeek = reminderOrdinalDayOfWeek.coerceIn(1, 7),
                                    reminderHour = reminderHour.coerceIn(0, 23),
                                    reminderMinute = reminderMinute.coerceIn(0, 59)
                                )
                            )
                        }
                    ) {
                        Text("Save")
                    }
                }
            }

            if (hasApiKey && medicationAiSummaryService != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "AI Summary",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TextButton(
                                enabled = !isLoadingAiSummary && medicationName.trim().length >= 3,
                                onClick = { summaryRefreshNonce += 1 }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Refresh Summary")
                            }
                        }

                        when {
                            medicationName.trim().length < 3 -> {
                                Text(
                                    text = "Enter a medication name (such as Proin or Simparica Trio) to load an AI Summary.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            isLoadingAiSummary && aiMedicationSummary == null -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "Checking saved summaries and searching the web...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            aiMedicationSummary != null -> {
                                val summary = aiMedicationSummary!!
                                if (isLoadingAiSummary) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = "Refreshing summary via web search...",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else {
                                    Text(
                                        text = if (aiSummaryFromCache) {
                                            "Loaded from saved database • ${summary.shortSummaryWordCount()} words"
                                        } else {
                                            "Updated from web search & saved • ${summary.shortSummaryWordCount()} words"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = summary.shortSummary,
                                    style = MaterialTheme.typography.bodyMedium
                                )

                                OutlinedButton(
                                    onClick = { showDetailedSummary = !showDetailedSummary },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = if (showDetailedSummary) {
                                            Icons.Default.ExpandLess
                                        } else {
                                            Icons.Default.ExpandMore
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (showDetailedSummary) {
                                            "Hide Detailed Summary"
                                        } else {
                                            "Show Detailed Summary"
                                        }
                                    )
                                }

                                if (showDetailedSummary) {
                                    HorizontalDivider()
                                    Text(
                                        text = summary.detailedSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val sources = summary.sources()
                                    if (sources.isNotEmpty()) {
                                        Text(
                                            text = "Sources: ${sources.joinToString(" • ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (aiSummaryError != null) {
                            Text(
                                text = aiSummaryError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SymptomTrackerSheet(
    dogName: String,
    initialTracker: HealthTracker,
    availableTemplates: List<SymptomTrackerTemplate>,
    onDismiss: () -> Unit,
    onSave: (HealthTracker) -> Unit,
    onDelete: ((HealthTracker) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = initialTracker.id != 0L

    var name by rememberSaveable(initialTracker.id) { mutableStateOf(initialTracker.name) }
    var trackerType by rememberSaveable(initialTracker.id) {
        mutableStateOf(
            HealthTracker.normalizeSymptomType(
                initialTracker.trackerType.ifBlank { HealthTracker.TYPE_COUNTER }
            )
        )
    }
    var builtInKey by rememberSaveable(initialTracker.id) { mutableStateOf(initialTracker.builtInKey) }
    var unit by rememberSaveable(initialTracker.id) { mutableStateOf(initialTracker.unit) }
    var notes by rememberSaveable(initialTracker.id) { mutableStateOf(initialTracker.notes) }
    var active by rememberSaveable(initialTracker.id) { mutableStateOf(initialTracker.active) }

    val canSave = name.trim().isNotEmpty()
    val isTemplateMatch = availableTemplates.any { it.name.equals(name.trim(), ignoreCase = true) }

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
                text = if (isEditing) "Edit Symptom Tracker" else "Add Symptom Tracker for $dogName",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = "Select Symptom Tracker",
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableTemplates.forEach { template ->
                    val selected = name.trim().equals(template.name, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            name = template.name
                            trackerType = HealthTracker.normalizeSymptomType(template.trackerType)
                            builtInKey = template.builtInKey
                            unit = template.unit
                            if (notes.isBlank() || isTemplateMatch) {
                                notes = template.notes
                            }
                        },
                        label = { Text(template.name) }
                    )
                }
                if (!isEditing) {
                    FilterChip(
                        selected = !isTemplateMatch && name.isNotBlank(),
                        onClick = {
                            name = ""
                            builtInKey = null
                            unit = ""
                            notes = ""
                        },
                        label = { Text("+ New Symptom") }
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { updated ->
                    name = updated
                    val matched = availableTemplates.firstOrNull {
                        it.name.equals(updated.trim(), ignoreCase = true)
                    }
                    builtInKey = matched?.builtInKey
                },
                label = { Text("Tracker Name *") },
                placeholder = { Text("e.g., Cough Tracker, Urination Tracker, Sneezing") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Symptom Input Type",
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HealthTracker.symptomInputTypes.forEach { type ->
                    val icon = when (type) {
                        HealthTracker.TYPE_COUNTER -> Icons.Default.ExposurePlus1
                        HealthTracker.TYPE_NUMERICAL_INPUT -> Icons.Default.Pin
                        else -> Icons.Default.PermMedia
                    }
                    FilterChip(
                        selected = trackerType == type,
                        onClick = { trackerType = type },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(HealthTracker.displayTypeLabel(type)) }
                    )
                }
            }

            if (trackerType == HealthTracker.TYPE_NUMERICAL_INPUT) {
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unit (optional)") },
                    placeholder = { Text("e.g., mm, °F, breaths/min") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Tracking Guidance / Notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tracker Enabled",
                    style = MaterialTheme.typography.bodyLarge
                )
                Switch(
                    checked = active,
                    onCheckedChange = { active = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEditing && onDelete != null) {
                    TextButton(onClick = { onDelete(initialTracker) }) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = canSave,
                        onClick = {
                            onSave(
                                initialTracker.copy(
                                    name = name.trim(),
                                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                                    trackerType = trackerType,
                                    builtInKey = builtInKey,
                                    unit = if (trackerType == HealthTracker.TYPE_NUMERICAL_INPUT) unit.trim() else "",
                                    notes = notes.trim(),
                                    active = active
                                )
                            )
                        }
                    ) {
                        Text("Save")
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomTrackerSheet(
    dogName: String,
    initialTracker: HealthTracker,
    onDismiss: () -> Unit,
    onSave: (HealthTracker) -> Unit,
    onDelete: ((HealthTracker) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = initialTracker.id != 0L

    var name by rememberSaveable(initialTracker.id) { mutableStateOf(initialTracker.name) }
    var trackerType by rememberSaveable(initialTracker.id) {
        mutableStateOf(
            initialTracker.trackerType.ifBlank { HealthTracker.TYPE_LAB_INPUT }
        )
    }
    var unit by rememberSaveable(initialTracker.id) { mutableStateOf(initialTracker.unit) }
    var referenceRange by rememberSaveable(initialTracker.id) { mutableStateOf(initialTracker.referenceRange) }
    var notes by rememberSaveable(initialTracker.id) { mutableStateOf(initialTracker.notes) }
    var active by rememberSaveable(initialTracker.id) { mutableStateOf(initialTracker.active) }

    val canSave = name.trim().isNotEmpty()
    val customTypes = listOf(
        HealthTracker.TYPE_LAB_INPUT,
        HealthTracker.TYPE_NUMERIC,
        HealthTracker.TYPE_RATING,
        HealthTracker.TYPE_TEXT_NOTE
    )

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
                text = if (isEditing) "Edit Custom Tracker" else "Add Future Tracker for $dogName",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            if (!isEditing) {
                Text(
                    text = "Quick Templates",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = {
                            name = "White Blood Cell Count"
                            trackerType = HealthTracker.TYPE_LAB_INPUT
                            unit = "K/µL"
                            referenceRange = "5.5 - 16.9 K/µL"
                            notes = "Track CBC WBC values from Vet Clinic blood panels."
                        },
                        label = { Text("White Blood Cell Count (Lab Input)") }
                    )
                    AssistChip(
                        onClick = {
                            name = "BUN / Creatinine"
                            trackerType = HealthTracker.TYPE_LAB_INPUT
                            unit = "mg/dL"
                            referenceRange = "7 - 27 mg/dL"
                            notes = "Kidney panel lab monitoring."
                        },
                        label = { Text("BUN / Creatinine (Lab)") }
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Tracker Name *") },
                placeholder = { Text("e.g., White Blood Cell Count") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Tracker Type",
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                customTypes.forEach { type ->
                    FilterChip(
                        selected = trackerType == type,
                        onClick = { trackerType = type },
                        label = { Text(HealthTracker.displayTypeLabel(type)) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unit (optional)") },
                    placeholder = { Text("e.g., K/µL") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = referenceRange,
                    onValueChange = { referenceRange = it },
                    label = { Text("Normal Range") },
                    placeholder = { Text("e.g., 5.5 - 16.9") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes / Context") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tracker Active",
                    style = MaterialTheme.typography.bodyLarge
                )
                Switch(
                    checked = active,
                    onCheckedChange = { active = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEditing && onDelete != null) {
                    TextButton(onClick = { onDelete(initialTracker) }) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = canSave,
                        onClick = {
                            onSave(
                                initialTracker.copy(
                                    name = name.trim(),
                                    trackerCategory = HealthTracker.CATEGORY_CUSTOM,
                                    trackerType = trackerType,
                                    builtInKey = null,
                                    unit = unit.trim(),
                                    referenceRange = referenceRange.trim(),
                                    notes = notes.trim(),
                                    active = active
                                )
                            )
                        }
                    ) {
                        Text("Save Tracker")
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomTrackerLogSheet(
    tracker: HealthTracker,
    onDismiss: () -> Unit,
    onSave: (valueText: String, notes: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val effectiveType = if (tracker.trackerCategory == HealthTracker.CATEGORY_SYMPTOM) {
        HealthTracker.normalizeSymptomType(tracker.trackerType)
    } else {
        tracker.trackerType
    }

    var valueText by rememberSaveable(tracker.id) {
        mutableStateOf(if (effectiveType == HealthTracker.TYPE_COUNTER) "1" else "")
    }
    var notes by rememberSaveable(tracker.id) { mutableStateOf("") }
    var isImportingMedia by rememberSaveable(tracker.id) { mutableStateOf(false) }
    var cameraError by rememberSaveable(tracker.id) { mutableStateOf<String?>(null) }

    val cameraController = rememberCameraMediaController(
        prefix = "symptom_${tracker.dogId}",
        onPhotoCaptured = { file ->
            cameraError = null
            isImportingMedia = true
            scope.launch {
                val savedPath = DogMediaStorage.saveSymptomMediaFromFile(
                    context = context,
                    dogId = tracker.dogId,
                    sourceFile = file,
                    isVideo = false
                )
                if (savedPath != null) {
                    valueText = savedPath
                } else {
                    cameraError = "Could not save captured photo."
                }
                isImportingMedia = false
            }
        },
        onVideoCaptured = { file ->
            cameraError = null
            isImportingMedia = true
            scope.launch {
                val savedPath = DogMediaStorage.saveSymptomMediaFromFile(
                    context = context,
                    dogId = tracker.dogId,
                    sourceFile = file,
                    isVideo = true
                )
                if (savedPath != null) {
                    valueText = savedPath
                } else {
                    cameraError = "Could not save recorded video."
                }
                isImportingMedia = false
            }
        },
        onError = { msg -> cameraError = msg }
    )

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            cameraError = null
            isImportingMedia = true
            scope.launch {
                val savedPath = DogMediaStorage.saveSymptomMediaFromUri(context, tracker.dogId, uri)
                if (savedPath != null) {
                    valueText = savedPath
                }
                isImportingMedia = false
            }
        }
    }

    val keyboardType = when (effectiveType) {
        HealthTracker.TYPE_LAB_INPUT,
        HealthTracker.TYPE_NUMERIC,
        HealthTracker.TYPE_NUMERICAL_INPUT -> KeyboardType.Decimal
        HealthTracker.TYPE_COUNTER,
        HealthTracker.TYPE_RATING -> KeyboardType.Number
        else -> KeyboardType.Text
    }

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
                text = "Log ${tracker.name}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = buildString {
                    append(HealthTracker.displayTypeLabel(effectiveType))
                    if (tracker.referenceRange.isNotBlank()) {
                        append(" • Ref: ${tracker.referenceRange}")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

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

                HealthTracker.TYPE_IMAGE_MEDIA -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !isImportingMedia,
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
                            enabled = !isImportingMedia,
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
                        enabled = !isImportingMedia,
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
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            when {
                                isImportingMedia -> "Saving photo/video..."
                                valueText.isNotBlank() -> "Media attached — Choose from Gallery"
                                else -> "Choose Photo or Video from Gallery"
                            }
                        )
                    }
                    if (cameraError != null) {
                        Text(
                            text = cameraError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (valueText.isNotBlank()) {
                        val kind = if (DogMediaStorage.isVideoPath(valueText)) "Video" else "Photo"
                        Text(
                            text = "$kind saved locally: ${valueText.substringAfterLast('/')}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                else -> {
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        label = {
                            val unitLabel = if (tracker.unit.isNotBlank()) " (${tracker.unit})" else ""
                            Text("Value$unitLabel *")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes / Context") },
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
                    enabled = !isImportingMedia && valueText.trim().isNotEmpty(),
                    onClick = { onSave(valueText, notes) }
                ) {
                    Text("Save Entry")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
