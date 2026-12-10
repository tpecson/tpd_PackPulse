package com.tapocdev.packpulse.ui.sheets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import com.tapocdev.packpulse.ui.components.rememberCameraMediaController
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BathroomLogSheet(
    dogName: String,
    onDismiss: () -> Unit,
    onSave: (bathroomType: String, notes: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedType by rememberSaveable { mutableStateOf(BathroomLog.TYPE_NORMAL_URINATION) }
    var notes by rememberSaveable { mutableStateOf("") }

    val options = listOf(
        BathroomLog.TYPE_NORMAL_URINATION to "Normal Urination",
        BathroomLog.TYPE_FREQUENT_SMALL_VOLUME to "Frequent / Small Volume",
        BathroomLog.TYPE_ACCIDENT to "Accident",
        BathroomLog.TYPE_BOWEL_MOVEMENT to "Bowel Movement"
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
                text = "Log Bathroom Event for $dogName",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (key, label) ->
                    FilterChip(
                        selected = selectedType == key,
                        onClick = { selectedType = key },
                        label = { Text(label) }
                    )
                }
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
                Button(onClick = { onSave(selectedType, notes) }) {
                    Text("Save Log")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CoughLogSheet(
    dogName: String,
    onDismiss: () -> Unit,
    onSave: (fatigueLevel: String, episodeTag: String, notes: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fatigueLevel by rememberSaveable { mutableStateOf(CoughLog.FATIGUE_MILD) }
    var episodeTag by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }

    val fatigueLevels = listOf(
        CoughLog.FATIGUE_NONE to "None",
        CoughLog.FATIGUE_MILD to "Mild",
        CoughLog.FATIGUE_MODERATE to "Moderate",
        CoughLog.FATIGUE_SEVERE to "Severe"
    )
    val tagPresets = listOf("After walk", "At rest", "Excitement", "Nighttime", "After drinking")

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
                text = "Log Cough & Fatigue for $dogName",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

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

            Text(text = "Episode Context", style = MaterialTheme.typography.labelLarge)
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
                label = { Text("Episode Tag") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (duration, sound, recovery)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = { onSave(fatigueLevel, episodeTag, notes) }) {
                    Text("Save Cough Log")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrowthPhotoEntrySheet(
    dogId: Long,
    dogName: String,
    onDismiss: () -> Unit,
    onSave: (photoPath: String, notes: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var savedPhotoPath by rememberSaveable(dogId) { mutableStateOf("") }
    var notes by rememberSaveable(dogId) { mutableStateOf("") }
    var isImporting by rememberSaveable(dogId) { mutableStateOf(false) }
    var cameraError by rememberSaveable(dogId) { mutableStateOf<String?>(null) }

    val cameraController = rememberCameraMediaController(
        prefix = "growth_$dogId",
        onPhotoCaptured = { file ->
            cameraError = null
            isImporting = true
            scope.launch {
                val path = DogMediaStorage.saveGrowthPhotoFromFile(context, dogId, file)
                if (path != null) {
                    savedPhotoPath = path
                } else {
                    cameraError = "Could not save captured photo."
                }
                isImporting = false
            }
        },
        onError = { msg -> cameraError = msg }
    )

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            cameraError = null
            isImporting = true
            scope.launch {
                val path = DogMediaStorage.saveGrowthPhotoFromUri(context, dogId, uri)
                if (path != null) {
                    savedPhotoPath = path
                }
                isImporting = false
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add Growth Photo for $dogName",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    enabled = !isImporting,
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
                    enabled = !isImporting,
                    onClick = {
                        picker.launch(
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
                    Text(if (isImporting) "Saving..." else "Gallery")
                }
            }

            if (cameraError != null) {
                Text(
                    text = cameraError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (savedPhotoPath.isNotBlank()) {
                Text(
                    text = "Saved locally: ${savedPhotoPath.substringAfterLast('/')}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Size, color, or framing notes") },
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
                    enabled = !isImporting && (savedPhotoPath.isNotBlank() || notes.trim().isNotEmpty()),
                    onClick = { onSave(savedPhotoPath, notes) }
                ) {
                    Text("Save Photo Log")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MedicalRecordEditorSheet(
    dogName: String,
    initialRecord: MedicalRecord,
    onDismiss: () -> Unit,
    onSave: (MedicalRecord) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var sourceType by rememberSaveable(initialRecord.id) {
        mutableStateOf(initialRecord.sourceType.ifBlank { MedicalRecord.SOURCE_BANFIELD_PDF })
    }
    var title by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.title) }
    var summary by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.summary) }
    var medicationsText by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.medicationsText) }
    var sourceUriOrPath by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.sourceUriOrPath) }

    val sources = listOf(
        MedicalRecord.SOURCE_BANFIELD_PDF to "Banfield PDF",
        MedicalRecord.SOURCE_VET_SUMMARY to "Vet Summary",
        MedicalRecord.SOURCE_MANUAL to "Manual Note"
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
                text = if (initialRecord.id == 0L) "Add Medical Record for $dogName" else "Edit Medical Record",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sources.forEach { (key, label) ->
                    FilterChip(
                        selected = sourceType == key,
                        onClick = { sourceType = key },
                        label = { Text(label) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Visit Title *") },
                placeholder = { Text("e.g., Banfield Comprehensive Exam") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = summary,
                onValueChange = { summary = it },
                label = { Text("Diagnoses / Visit Summary") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = medicationsText,
                onValueChange = { medicationsText = it },
                label = { Text("Prescribed Medications / Vaccines") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = sourceUriOrPath,
                onValueChange = { sourceUriOrPath = it },
                label = { Text("Original PDF Path / Reference (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = title.trim().isNotEmpty(),
                    onClick = {
                        onSave(
                            initialRecord.copy(
                                sourceType = sourceType,
                                title = title.trim(),
                                summary = summary.trim(),
                                medicationsText = medicationsText.trim(),
                                sourceUriOrPath = sourceUriOrPath.trim()
                            )
                        )
                    }
                ) {
                    Text("Save Record")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
