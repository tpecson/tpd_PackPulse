package com.tapocdev.packpulse.ui.sheets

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
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.medical.VetSummaryExportOptions
import com.tapocdev.packpulse.data.medical.VetSummaryGeneratedReport
import com.tapocdev.packpulse.data.medical.VetSummaryPdfGenerator
import com.tapocdev.packpulse.data.repository.DogSummarySnapshot
import com.tapocdev.packpulse.data.settings.UnitSystem
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VetSummaryExportSheet(
    dog: DogProfile,
    unitSystem: UnitSystem,
    loadSnapshot: suspend (Long) -> DogSummarySnapshot?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedWindowDays by remember { mutableStateOf<Int?>(30) }
    var snapshot by remember(dog.id) { mutableStateOf<DogSummarySnapshot?>(null) }
    var isLoadingSnapshot by remember(dog.id) { mutableStateOf(true) }
    var isGenerating by remember { mutableStateOf(false) }
    var generatedReport by remember { mutableStateOf<VetSummaryGeneratedReport?>(null) }
    var previewReport by remember { mutableStateOf<VetSummaryGeneratedReport?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(dog.id) {
        isLoadingSnapshot = true
        snapshot = loadSnapshot(dog.id)
        isLoadingSnapshot = false
    }

    // Invalidate cached PDF if timeframe changes
    LaunchedEffect(selectedWindowDays) {
        generatedReport = null
    }

    fun generateAndPerform(action: (VetSummaryGeneratedReport) -> Unit) {
        val currentSnapshot = snapshot ?: return
        val cached = generatedReport
        if (cached != null && cached.pdfFile.exists()) {
            action(cached)
            return
        }
        isGenerating = true
        errorMessage = null
        scope.launch {
            runCatching {
                VetSummaryPdfGenerator.generatePdf(
                    context = context,
                    snapshot = currentSnapshot,
                    unitSystem = unitSystem,
                    options = VetSummaryExportOptions(recentDaysWindow = selectedWindowDays)
                )
            }.onSuccess { report ->
                generatedReport = report
                action(report)
            }.onFailure { err ->
                errorMessage = err.message ?: "Failed to generate Vet Summary PDF."
            }
            isGenerating = false
        }
    }

    val windowChoices: List<Pair<Int?, String>> = listOf(
        30 to "Last 30 Days",
        90 to "Last 90 Days",
        null to "All History"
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Share / Export Vet Summary",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Readable PDF report for ${dog.name} (${dog.breed.ifBlank { "Dog" }})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Recent Logs Window",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    windowChoices.forEach { (days, label) ->
                        FilterChip(
                            selected = selectedWindowDays == days,
                            onClick = { selectedWindowDays = days },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Included in PDF Summary",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isLoadingSnapshot) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Gathering ${dog.name}'s health records...", style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (snapshot != null) {
                        val s = snapshot!!
                        val cutoff = selectedWindowDays?.let { System.currentTimeMillis() - it * 86_400_000L }
                        val bathCount = s.bathroomLogs.count { cutoff == null || it.timestampEpochMs >= cutoff }
                        val coughCount = s.coughLogs.count { cutoff == null || it.timestampEpochMs >= cutoff }

                        ExportSectionItem("Profile details, vitals & ${s.measurements.size} measurement(s)")
                        ExportSectionItem("${s.medications.size} medication schedule(s) & 7-day dose count")
                        ExportSectionItem("$bathCount recent bathroom / urinary log(s)")
                        ExportSectionItem("$coughCount recent cough & fatigue episode(s)")
                        ExportSectionItem("${s.growthPhotos.size} facial growth photo date(s)")
                        ExportSectionItem("${s.medicalRecords.size} Vet Clinic / medical record(s) & ${s.labValues.size} lab metric(s)")
                    }
                }
            }

            if (generatedReport != null) {
                Text(
                    text = "Generated ${generatedReport!!.pdfFile.name} (${generatedReport!!.pageCount} page${if (generatedReport!!.pageCount == 1) "" else "s"}).",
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    enabled = !isLoadingSnapshot && !isGenerating && snapshot != null,
                    onClick = {
                        generateAndPerform { report ->
                            previewReport = report
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview PDF")
                }

                Button(
                    enabled = !isLoadingSnapshot && !isGenerating && snapshot != null,
                    onClick = {
                        generateAndPerform { report ->
                            val shareIntent = VetSummaryPdfGenerator.createSharePdfIntent(context, report)
                            runCatching { context.startActivity(shareIntent) }
                                .onFailure {
                                    errorMessage = "No sharing app available on this device."
                                }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share PDF")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (previewReport != null) {
        PdfPagePreviewDialog(
            pdfFile = previewReport!!.pdfFile,
            title = "Vet Summary — ${dog.name}",
            onDismiss = { previewReport = null }
        )
    }
}

@Composable
private fun ExportSectionItem(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircleOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
