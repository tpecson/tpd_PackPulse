package com.tapocdev.packpulse.ui.sheets

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tapocdev.packpulse.data.ai.AiApiConfigStore
import com.tapocdev.packpulse.data.local.entity.MedicalLabValue
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.medical.VetClinicDocumentImporter
import com.tapocdev.packpulse.data.medical.VetClinicTextExtractor
import com.tapocdev.packpulse.data.medical.MedicalRecordAiParseResult
import com.tapocdev.packpulse.data.medical.MedicalRecordAiParser
import com.tapocdev.packpulse.data.medical.VetSummaryPdfGenerator
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import com.tapocdev.packpulse.ui.components.rememberLocalImageBitmap
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MedicalRecordEditorSheet(
    dogName: String,
    initialRecord: MedicalRecord,
    initialLabValues: List<MedicalLabValue> = emptyList(),
    autoLaunchDocumentPicker: Boolean = false,
    medicalRecordAiParser: MedicalRecordAiParser? = null,
    aiApiConfigStore: AiApiConfigStore? = null,
    onDismiss: () -> Unit,
    onSave: (MedicalRecord, List<MedicalLabValue>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

    var sourceType by rememberSaveable(initialRecord.id) {
        mutableStateOf(MedicalRecord.normalizeSourceType(initialRecord.sourceType))
    }
    var visitDateEpochMs by rememberSaveable(initialRecord.id) {
        mutableLongStateOf(initialRecord.visitDateEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis())
    }
    var title by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.title) }
    var summary by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.summary) }
    var diagnosesText by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.diagnosesText) }
    var vaccinesText by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.vaccinesText) }
    var medicationsText by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.medicationsText) }
    var extractedRawText by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.extractedRawText) }
    var sourceUriOrPath by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.sourceUriOrPath) }
    var originalFileName by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.originalFileName) }
    var originalMimeType by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.originalMimeType) }
    var originalSourceUri by rememberSaveable(initialRecord.id) { mutableStateOf(initialRecord.originalSourceUri) }
    var xrayPaths by remember(initialRecord.id) { mutableStateOf(initialRecord.xrayImagePaths()) }
    var labValues by remember(initialRecord.id, initialLabValues) { mutableStateOf(initialLabValues) }

    var isImporting by remember { mutableStateOf(false) }
    var isAiParsing by remember { mutableStateOf(false) }
    var activeImportJob by remember { mutableStateOf<Job?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showRawText by remember { mutableStateOf(false) }
    var showPdfPreview by remember { mutableStateOf(false) }
    var fullscreenXrayPath by remember { mutableStateOf<String?>(null) }
    var showAiKeyDialog by remember { mutableStateOf(false) }
    var showAddLabRow by remember { mutableStateOf(false) }
    var hasAutoLaunchedPicker by rememberSaveable(initialRecord.id) { mutableStateOf(false) }

    val initialXraySet = remember(initialRecord.id) { initialRecord.xrayImagePaths().toSet() }
    val unsavedImportedFiles = remember(initialRecord.id) { linkedSetOf<String>() }

    fun trackUnsavedFile(path: String) {
        if (path.isNotBlank() && path != initialRecord.sourceUriOrPath && path !in initialXraySet) {
            unsavedImportedFiles += path
        }
    }

    fun deleteUnsavedFile(path: String) {
        if (unsavedImportedFiles.remove(path)) {
            runCatching { File(path).delete() }
        }
    }

    fun cleanupAllUnsavedFiles() {
        unsavedImportedFiles.toList().forEach { path ->
            runCatching { File(path).delete() }
        }
        unsavedImportedFiles.clear()
    }

    fun cancelActiveImport() {
        val hadActiveWork = activeImportJob?.isActive == true || isImporting || isAiParsing
        activeImportJob?.cancel()
        activeImportJob = null
        isImporting = false
        isAiParsing = false
        if (hadActiveWork) {
            statusMessage = "Import cancelled."
            errorMessage = null
        }
    }

    fun handleDismiss() {
        activeImportJob?.cancel()
        activeImportJob = null
        isImporting = false
        isAiParsing = false
        cleanupAllUnsavedFiles()
        onDismiss()
    }

    DisposableEffect(Unit) {
        onDispose {
            activeImportJob?.cancel()
        }
    }

    // Manual lab value entry inputs
    var newLabMetric by remember { mutableStateOf("") }
    var newLabValue by remember { mutableStateOf("") }
    var newLabUnit by remember { mutableStateOf("") }
    var newLabRef by remember { mutableStateOf("") }

    fun currentRecordSnapshot(): MedicalRecord = initialRecord.copy(
        sourceType = sourceType,
        visitDateEpochMs = visitDateEpochMs,
        title = title.trim(),
        summary = summary.trim(),
        diagnosesText = diagnosesText.trim(),
        vaccinesText = vaccinesText.trim(),
        medicationsText = medicationsText.trim(),
        extractedRawText = extractedRawText,
        sourceUriOrPath = sourceUriOrPath.trim(),
        originalFileName = originalFileName.trim(),
        originalMimeType = originalMimeType.trim(),
        originalSourceUri = originalSourceUri.trim(),
        xrayImagePathsJson = MedicalRecord.encodeXrayImagePaths(xrayPaths)
    )

    fun runAiParse() {
        val parser = medicalRecordAiParser ?: return
        activeImportJob?.cancel()
        isAiParsing = true
        errorMessage = null
        statusMessage = "Parsing medical record & lab metrics with AI..."
        activeImportJob = scope.launch {
            try {
                when (
                    val result = parser.parseMedicalRecord(
                        extractedText = extractedRawText.ifBlank {
                            listOf(title, diagnosesText, vaccinesText, medicationsText, summary)
                                .filter { it.isNotBlank() }
                                .joinToString("\n")
                        },
                        filePath = sourceUriOrPath.takeIf { it.isNotBlank() },
                        mimeType = originalMimeType.takeIf { it.isNotBlank() },
                        dogName = dogName
                    )
                ) {
                    is MedicalRecordAiParseResult.Success -> {
                        val (mergedRecord, mergedLabs) = VetClinicDocumentImporter.mergeAiIntoDraft(
                            record = currentRecordSnapshot(),
                            existingLabs = labValues,
                            ai = result.parsed
                        )
                        sourceType = mergedRecord.sourceType
                        visitDateEpochMs = mergedRecord.visitDateEpochMs
                        title = mergedRecord.title
                        summary = mergedRecord.summary
                        diagnosesText = mergedRecord.diagnosesText
                        vaccinesText = mergedRecord.vaccinesText
                        medicationsText = mergedRecord.medicationsText
                        labValues = mergedLabs
                        statusMessage = "AI extracted ${mergedLabs.size} graphable lab metric(s) and updated record fields."
                    }

                    MedicalRecordAiParseResult.MissingApiKey -> {
                        statusMessage = null
                        showAiKeyDialog = true
                    }

                    is MedicalRecordAiParseResult.Error -> {
                        statusMessage = null
                        errorMessage = result.message
                    }
                }
            } catch (_: CancellationException) {
                // Handled by cancelActiveImport / handleDismiss
            } finally {
                isAiParsing = false
                activeImportJob = null
            }
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) {
            val hasAttachedFile = sourceUriOrPath.isNotBlank() && File(sourceUriOrPath).exists()
            if (autoLaunchDocumentPicker && !hasAttachedFile && initialRecord.id == 0L && title.isBlank()) {
                handleDismiss()
            }
            return@rememberLauncherForActivityResult
        }

        activeImportJob?.cancel()
        isImporting = true
        errorMessage = null
        statusMessage = "Copying original file & extracting Vet Clinic record..."
        activeImportJob = scope.launch {
            try {
                val imported = VetClinicDocumentImporter.importFromUri(
                    context = context,
                    dogId = initialRecord.dogId,
                    dogName = dogName,
                    sourceUri = uri,
                    aiParser = medicalRecordAiParser,
                    runAiParsing = aiApiConfigStore?.hasApiKey() == true
                )
                if (imported == null) {
                    errorMessage = "Could not import the selected document. Please try another file."
                    statusMessage = null
                } else {
                    val previousPath = sourceUriOrPath
                    if (previousPath.isNotBlank() && previousPath != imported.record.sourceUriOrPath) {
                        deleteUnsavedFile(previousPath)
                    }
                    trackUnsavedFile(imported.record.sourceUriOrPath)
                    imported.record.xrayImagePaths().forEach(::trackUnsavedFile)

                    sourceType = imported.record.sourceType
                    visitDateEpochMs = imported.record.visitDateEpochMs
                    title = imported.record.title
                    summary = imported.record.summary
                    diagnosesText = imported.record.diagnosesText
                    vaccinesText = imported.record.vaccinesText
                    medicationsText = imported.record.medicationsText
                    extractedRawText = imported.record.extractedRawText
                    sourceUriOrPath = imported.record.sourceUriOrPath
                    originalFileName = imported.record.originalFileName
                    originalMimeType = imported.record.originalMimeType
                    originalSourceUri = imported.record.originalSourceUri
                    xrayPaths = (xrayPaths + imported.record.xrayImagePaths()).distinct()
                    labValues = imported.labValues
                    statusMessage = imported.statusMessage
                }
            } catch (_: CancellationException) {
                // Handled by cancelActiveImport / handleDismiss
            } finally {
                isImporting = false
                activeImportJob = null
            }
        }
    }

    val xrayPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = DogMediaStorage.saveXrayImageFromUri(context, initialRecord.dogId, uri)
                if (savedPath != null) {
                    trackUnsavedFile(savedPath)
                    xrayPaths = (xrayPaths + savedPath).distinct()
                    if (title.isBlank()) {
                        title = "Radiograph / X-Ray Study"
                    }
                    statusMessage = "Attached X-ray image to record."
                } else {
                    errorMessage = "Could not copy selected X-ray image."
                }
            }
        }
    }

    LaunchedEffect(autoLaunchDocumentPicker) {
        if (autoLaunchDocumentPicker && !hasAutoLaunchedPicker && initialRecord.id == 0L) {
            hasAutoLaunchedPicker = true
            documentPickerLauncher.launch(VetClinicDocumentImporter.supportedOpenDocumentMimeTypes)
        }
    }

    val sources = listOf(
        MedicalRecord.SOURCE_VET_CLINIC_PDF to "Vet Clinic PDF",
        MedicalRecord.SOURCE_VET_CLINIC_TEXT to "Vet Clinic Doc",
        MedicalRecord.SOURCE_XRAY_IMAGE to "X-Ray",
        MedicalRecord.SOURCE_VET_SUMMARY to "Vet Summary",
        MedicalRecord.SOURCE_MANUAL to "Manual Note"
    )

    val hasLocalFile = sourceUriOrPath.isNotBlank() && File(sourceUriOrPath).exists()
    val isAttachedPdf = hasLocalFile && DogMediaStorage.isPdfPathOrMime(sourceUriOrPath, originalMimeType)

    ModalBottomSheet(
        onDismissRequest = ::handleDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (initialRecord.id == 0L) {
                        "Import / Add Medical Record — $dogName"
                    } else {
                        "Edit Medical Record — $dogName"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = ::handleDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancel and close"
                    )
                }
            }
            HorizontalDivider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

            // Document Import & Original File Retention Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DocumentScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Vet Clinic PDF, Text Export, or X-Ray Import",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Original file is always copied to app storage alongside editable entries.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            enabled = !isImporting && !isAiParsing,
                            onClick = {
                                documentPickerLauncher.launch(VetClinicDocumentImporter.supportedOpenDocumentMimeTypes)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isImporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (hasLocalFile) "Replace File" else "Import Document")
                        }

                        if (medicalRecordAiParser != null) {
                            OutlinedButton(
                                enabled = !isImporting && !isAiParsing,
                                onClick = ::runAiParse,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isAiParsing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Parse with AI")
                            }
                        }
                    }

                    if (isImporting || isAiParsing) {
                        OutlinedButton(
                            onClick = ::cancelActiveImport,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isAiParsing) "Cancel AI Parse" else "Cancel Import")
                        }
                    }

                    if (hasLocalFile) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isAttachedPdf) Icons.Default.PictureAsPdf else Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = originalFileName.ifBlank { sourceUriOrPath.substringAfterLast('/') },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Original file retained in local PackPulse storage",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (isAttachedPdf) {
                                        AssistChip(
                                            onClick = { showPdfPreview = true },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.PictureAsPdf,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = { Text("Preview PDF / Capture X-Ray") }
                                        )
                                    }
                                    AssistChip(
                                        onClick = {
                                            val intent = VetSummaryPdfGenerator.createViewFileIntent(
                                                context = context,
                                                localFilePath = sourceUriOrPath,
                                                mimeType = originalMimeType
                                            )
                                            if (intent != null) {
                                                runCatching { context.startActivity(intent) }
                                                    .onFailure {
                                                        if (isAttachedPdf) {
                                                            showPdfPreview = true
                                                        } else {
                                                            errorMessage = "No app found to open this file type."
                                                        }
                                                    }
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("Open Original") }
                                    )
                                    AssistChip(
                                        onClick = {
                                            val oldPath = sourceUriOrPath
                                            sourceUriOrPath = ""
                                            originalFileName = ""
                                            originalMimeType = ""
                                            originalSourceUri = ""
                                            deleteUnsavedFile(oldPath)
                                            statusMessage = "Removed attached file."
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("Remove File") }
                                    )
                                }
                            }
                        }
                    }

                    if (statusMessage != null) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Source type & Visit Date
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                sources.forEach { (key, label) ->
                    FilterChip(
                        selected = sourceType == key,
                        onClick = { sourceType = key },
                        label = { Text(label) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Visit / Study Date",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = dateFormatter.format(Date(visitDateEpochMs)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                OutlinedButton(onClick = { showDatePicker = true }) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Change Date")
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Visit / Record Title *") },
                placeholder = { Text("e.g., Vet Clinic Comprehensive Exam & Lab Panel") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = diagnosesText,
                onValueChange = { diagnosesText = it },
                label = { Text("Diagnoses / Radiology Findings") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = medicationsText,
                onValueChange = { medicationsText = it },
                label = { Text("Prescribed Medications / Rx") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = vaccinesText,
                onValueChange = { vaccinesText = it },
                label = { Text("Vaccines Administered") },
                minLines = 1,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = summary,
                onValueChange = { summary = it },
                label = { Text("Clinical Summary / Follow-Up Notes") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            // Graphable Lab Values Section
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                imageVector = Icons.Default.Science,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Graphable Lab Metrics (${labValues.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(onClick = { showAddLabRow = !showAddLabRow }) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Metric")
                        }
                    }

                    Text(
                        text = "Values like ALH, ALP, ALT, BUN, Creatinine, or VHS automatically graph over time in the History timeline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (showAddLabRow) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newLabMetric,
                                    onValueChange = { newLabMetric = it },
                                    label = { Text("Metric (e.g. ALH)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.2f)
                                )
                                OutlinedTextField(
                                    value = newLabValue,
                                    onValueChange = { newLabValue = it },
                                    label = { Text("Value") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newLabUnit,
                                    onValueChange = { newLabUnit = it },
                                    label = { Text("Unit (e.g. U/L)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newLabRef,
                                    onValueChange = { newLabRef = it },
                                    label = { Text("Ref (e.g. 20-120)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { showAddLabRow = false }) { Text("Done") }
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    enabled = newLabMetric.isNotBlank() && newLabValue.toDoubleOrNull() != null,
                                    onClick = {
                                        val parsedNum = newLabValue.toDoubleOrNull() ?: return@Button
                                        val refBounds = parseRefBounds(newLabRef)
                                        labValues = labValues + MedicalLabValue(
                                            dogId = initialRecord.dogId,
                                            medicalRecordId = initialRecord.id.takeIf { it != 0L },
                                            metricName = newLabMetric.trim(),
                                            numericValue = parsedNum,
                                            unit = newLabUnit.trim(),
                                            referenceMin = refBounds?.first,
                                            referenceMax = refBounds?.second,
                                            referenceRangeText = newLabRef.trim(),
                                            measuredAtEpochMs = visitDateEpochMs
                                        )
                                        newLabMetric = ""
                                        newLabValue = ""
                                        newLabUnit = ""
                                        newLabRef = ""
                                        showAddLabRow = false
                                    }
                                ) {
                                    Text("Add Value")
                                }
                            }
                        }
                    }

                    if (labValues.isNotEmpty()) {
                        HorizontalDivider()
                        labValues.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.metricName}: ${item.formattedValue()}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (item.isOutOfRange()) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (item.referenceRangeText.isNotBlank() || item.notes.isNotBlank()) {
                                        Text(
                                            text = listOfNotNull(
                                                item.referenceRangeText.takeIf { it.isNotBlank() }?.let { "Ref: $it" },
                                                item.notes.takeIf { it.isNotBlank() }
                                            ).joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        labValues = labValues.filterIndexed { i, _ -> i != index }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Remove lab value",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // X-Ray / Radiograph Images Section
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                imageVector = Icons.Default.MedicalInformation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "X-Ray / Radiograph Images (${xrayPaths.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = { xrayPickerLauncher.launch(arrayOf("image/*")) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Attach X-Ray")
                        }
                    }

                    if (xrayPaths.isEmpty()) {
                        Text(
                            text = "Attach radiograph images directly or capture pages from an imported Vet Clinic PDF to compare X-rays over time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(xrayPaths, key = { it }) { path ->
                                XrayThumbnailTile(
                                    imagePath = path,
                                    onClick = { fullscreenXrayPath = path },
                                    onRemove = {
                                        xrayPaths = xrayPaths.filterNot { it == path }
                                        deleteUnsavedFile(path)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Extracted Raw Text Preview (collapsible)
            if (extractedRawText.isNotBlank()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showRawText = !showRawText },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Extracted Raw Document Text (${extractedRawText.length} chars)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = if (showRawText) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showRawText) "Hide raw text" else "Show raw text"
                            )
                        }
                        if (showRawText) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = extractedRawText.take(3000),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
                Spacer(modifier = Modifier.height(8.dp))
            }

            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = ::handleDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = !isImporting && !isAiParsing && title.trim().isNotEmpty(),
                    onClick = {
                        unsavedImportedFiles.clear()
                        val finalRecord = currentRecordSnapshot()
                        val syncedLabs = labValues.map { it.copy(measuredAtEpochMs = visitDateEpochMs) }
                        onSave(finalRecord, syncedLabs)
                    }
                ) {
                    Text("Save Record")
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = visitDateEpochMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { visitDateEpochMs = it }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showPdfPreview && isAttachedPdf) {
        PdfPagePreviewDialog(
            pdfFile = File(sourceUriOrPath),
            title = originalFileName.ifBlank { title.ifBlank { "PDF Document" } },
            onDismiss = { showPdfPreview = false },
            onCapturePageAsXray = { bitmap, pageIndex ->
                scope.launch {
                    val savedPath = DogMediaStorage.saveXrayBitmap(
                        context = context,
                        dogId = initialRecord.dogId,
                        bitmap = bitmap,
                        suffix = "pdf_p${pageIndex + 1}"
                    )
                    if (savedPath != null) {
                        trackUnsavedFile(savedPath)
                        xrayPaths = (xrayPaths + savedPath).distinct()
                        statusMessage = "Saved PDF page ${pageIndex + 1} as an X-ray image."
                        showPdfPreview = false
                    }
                }
            }
        )
    }

    if (fullscreenXrayPath != null) {
        XrayFullScreenDialog(
            imagePath = fullscreenXrayPath.orEmpty(),
            caption = "${title.ifBlank { "X-Ray" }} • ${dateFormatter.format(Date(visitDateEpochMs))}",
            onDismiss = { fullscreenXrayPath = null }
        )
    }

    if (showAiKeyDialog && aiApiConfigStore != null) {
        MedicalAiConfigDialog(
            configStore = aiApiConfigStore,
            onDismiss = { showAiKeyDialog = false },
            onSaved = {
                showAiKeyDialog = false
                runAiParse()
            }
        )
    }
}

@Composable
private fun XrayThumbnailTile(
    imagePath: String,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val bitmap by rememberLocalImageBitmap(imagePath)
    Box(
        modifier = Modifier
            .size(110.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(Color.Black)
            .clickable(onClick = onClick)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = "X-ray thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MedicalInformation,
                    contentDescription = null,
                    tint = Color.White
                )
            }
        }
        Surface(
            color = Color.Black.copy(alpha = 0.65f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
        ) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove X-ray",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun PdfPagePreviewDialog(
    pdfFile: File,
    title: String,
    onDismiss: () -> Unit,
    onCapturePageAsXray: ((Bitmap, Int) -> Unit)? = null
) {
    var pageCount by remember(pdfFile.absolutePath) { mutableIntStateOf(0) }
    var currentPage by remember(pdfFile.absolutePath) { mutableIntStateOf(0) }
    var renderedBitmap by remember(pdfFile.absolutePath) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(pdfFile.absolutePath) {
        pageCount = VetClinicTextExtractor.getPdfPageCount(pdfFile)
        currentPage = 0
    }

    LaunchedEffect(pdfFile.absolutePath, currentPage, pageCount) {
        if (pageCount > 0) {
            isLoading = true
            renderedBitmap = VetClinicTextExtractor.renderPdfPageBitmap(pdfFile, currentPage)
            isLoading = false
        } else {
            isLoading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(12.dp),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (pageCount > 0) {
                            Text(
                                text = "Page ${currentPage + 1} of $pageCount",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close PDF preview")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(440.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoading -> CircularProgressIndicator()
                        renderedBitmap != null -> {
                            Image(
                                bitmap = renderedBitmap!!.asImageBitmap(),
                                contentDescription = "PDF page ${currentPage + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> Text(
                            text = "Unable to render PDF preview.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = currentPage > 0,
                            onClick = { currentPage-- }
                        ) { Text("Prev") }
                        OutlinedButton(
                            enabled = currentPage + 1 < pageCount,
                            onClick = { currentPage++ }
                        ) { Text("Next") }
                    }
                    if (onCapturePageAsXray != null && renderedBitmap != null) {
                        Button(
                            onClick = { onCapturePageAsXray(renderedBitmap!!, currentPage) }
                        ) {
                            Text("Save as X-Ray")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun XrayFullScreenDialog(
    imagePath: String,
    caption: String,
    onDismiss: () -> Unit
) {
    val bitmap by rememberLocalImageBitmap(imagePath)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color.Black,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    )
                } else {
                    Text(
                        text = "X-ray image file not found on device.",
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = caption,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close viewer",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MedicalAiConfigDialog(
    configStore: AiApiConfigStore,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var apiKey by remember { mutableStateOf(configStore.getApiKey()) }
    var modelName by remember { mutableStateOf(configStore.getModelName()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Key, contentDescription = null) },
        title = { Text("Configure Gemini AI Key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Add your Gemini API key to parse Vet Clinic PDFs, radiology reports, and lab tables into graphable metrics (like ALH, ALP, BUN, VHS). PackPulse still extracts local text offline without a key.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Gemini API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = apiKey.isNotBlank(),
                onClick = {
                    configStore.saveApiKey(apiKey)
                    configStore.saveModelName(modelName)
                    onSaved()
                }
            ) {
                Text("Save & Parse")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun parseRefBounds(refText: String): Pair<Double, Double>? {
    val match = Regex("""(\d+(?:\.\d+)?)\s*[-–to]+\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
        .find(refText) ?: return null
    val min = match.groupValues[1].toDoubleOrNull() ?: return null
    val max = match.groupValues[2].toDoubleOrNull() ?: return null
    return min to max
}
