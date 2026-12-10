package com.tapocdev.packpulse.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.tapocdev.packpulse.data.local.PackPulseSeedData
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.ui.components.DogProfileEditorDialog
import com.tapocdev.packpulse.ui.theme.PackPulseTheme
import java.text.DateFormat
import java.util.Date
import kotlinx.serialization.Serializable

enum class PackPulseDestination(
    val label: String,
    val icon: ImageVector
) {
    PACK("Pack", Icons.Default.Pets),
    LOGS("Logs", Icons.AutoMirrored.Filled.EventNote),
    GROWTH("Growth", Icons.Default.CameraAlt),
    RECORDS("Records", Icons.Default.Description)
}

@Serializable
private data object PackListKey : NavKey

@Serializable
private data class DogDetailKey(val dogId: Long) : NavKey

@Composable
fun PackPulseApp(
    viewModel: PackPulseViewModel
) {
    val dogs by viewModel.dogs.collectAsStateWithLifecycle()
    val activeMedications by viewModel.activeMedications.collectAsStateWithLifecycle()
    val recentBathroomLogs by viewModel.recentBathroomLogs.collectAsStateWithLifecycle()
    val recentCoughLogs by viewModel.recentCoughLogs.collectAsStateWithLifecycle()
    val medicalRecords by viewModel.allMedicalRecords.collectAsStateWithLifecycle()

    var editingDogId by rememberSaveable { mutableStateOf<Long?>(null) }

    PackPulseShell(
        dogs = dogs,
        activeMedications = activeMedications,
        recentBathroomLogs = recentBathroomLogs,
        recentCoughLogs = recentCoughLogs,
        medicalRecords = medicalRecords,
        observeDogDetail = { dogId ->
            viewModel.observeDogDetail(dogId).collectAsStateWithLifecycle(initialValue = null).value
        },
        onEditDog = { dog -> editingDogId = dog.id },
        onQuickBathroomLog = { dogId, type -> viewModel.logBathroom(dogId, type) },
        onQuickCoughLog = { dogId, fatigue -> viewModel.logCough(dogId, fatigue, episodeTag = "Quick log") }
    )

    val dogToEdit = editingDogId?.let { id -> dogs.find { it.id == id } }
    if (dogToEdit != null) {
        DogProfileEditorDialog(
            dog = dogToEdit,
            onDismiss = { editingDogId = null },
            onSave = { updated ->
                viewModel.saveDogProfile(updated)
                editingDogId = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun PackPulseShell(
    dogs: List<DogProfile>,
    activeMedications: List<MedicationSchedule>,
    recentBathroomLogs: List<BathroomLog>,
    recentCoughLogs: List<CoughLog>,
    medicalRecords: List<MedicalRecord>,
    observeDogDetail: @Composable (Long) -> DogDetailState?,
    onEditDog: (DogProfile) -> Unit,
    onQuickBathroomLog: (Long, String) -> Unit,
    onQuickCoughLog: (Long, String) -> Unit
) {
    var currentDestination by rememberSaveable { mutableStateOf(PackPulseDestination.PACK) }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            PackPulseDestination.entries.forEach { destination ->
                item(
                    icon = {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = destination.label
                        )
                    },
                    label = { Text(destination.label) },
                    selected = currentDestination == destination,
                    onClick = { currentDestination = destination }
                )
            }
        }
    ) {
        when (currentDestination) {
            PackPulseDestination.PACK -> PackAdaptiveSection(
                dogs = dogs,
                activeMedications = activeMedications,
                observeDogDetail = observeDogDetail,
                onEditDog = onEditDog,
                onQuickBathroomLog = onQuickBathroomLog,
                onQuickCoughLog = onQuickCoughLog
            )

            PackPulseDestination.LOGS -> LogsOverviewScreen(
                dogs = dogs,
                recentBathroomLogs = recentBathroomLogs,
                recentCoughLogs = recentCoughLogs,
                onQuickBathroomLog = onQuickBathroomLog,
                onQuickCoughLog = onQuickCoughLog
            )

            PackPulseDestination.GROWTH -> ModulePlaceholderScreen(
                title = "Facial Growth Photo Log",
                subtitle = "Scheduled CameraX capture with semi-transparent ghost overlay and chronological photo comparison.",
                dogs = dogs,
                icon = Icons.Default.CameraAlt
            )

            PackPulseDestination.RECORDS -> RecordsOverviewScreen(
                dogs = dogs,
                medicalRecords = medicalRecords
            )
        }
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun PackAdaptiveSection(
    dogs: List<DogProfile>,
    activeMedications: List<MedicationSchedule>,
    observeDogDetail: @Composable (Long) -> DogDetailState?,
    onEditDog: (DogProfile) -> Unit,
    onQuickBathroomLog: (Long, String) -> Unit,
    onQuickCoughLog: (Long, String) -> Unit
) {
    val backStack = rememberNavBackStack(PackListKey)
    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val directive = remember(windowAdaptiveInfo) {
        calculatePaneScaffoldDirective(windowAdaptiveInfo)
    }
    val isSinglePane = directive.maxHorizontalPartitions <= 1
    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>(directive = directive)

    val selectedDogId = (backStack.lastOrNull() as? DogDetailKey)?.dogId

    NavDisplay(
        backStack = backStack,
        onBack = {
            if (backStack.size > 1) {
                backStack.removeAt(backStack.lastIndex)
            }
        },
        sceneStrategy = listDetailStrategy,
        entryProvider = entryProvider {
            entry<PackListKey>(
                metadata = ListDetailSceneStrategy.listPane(
                    detailPlaceholder = {
                        DogDetailPlaceholderPane(dogCount = dogs.size)
                    }
                )
            ) {
                PackListPane(
                    dogs = dogs,
                    selectedDogId = selectedDogId,
                    activeMedications = activeMedications,
                    onSelectDog = { dogId ->
                        val targetKey = DogDetailKey(dogId)
                        if (backStack.lastOrNull() is DogDetailKey) {
                            backStack[backStack.lastIndex] = targetKey
                        } else {
                            backStack.add(targetKey)
                        }
                    },
                    onEditDog = onEditDog
                )
            }

            entry<DogDetailKey>(
                metadata = ListDetailSceneStrategy.detailPane()
            ) { key ->
                val detail = observeDogDetail(key.dogId)
                DogDetailPane(
                    detail = detail,
                    showBackButton = isSinglePane,
                    onBack = {
                        if (backStack.size > 1) {
                            backStack.removeAt(backStack.lastIndex)
                        }
                    },
                    onEditDog = onEditDog,
                    onQuickBathroomLog = onQuickBathroomLog,
                    onQuickCoughLog = onQuickCoughLog
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PackListPane(
    dogs: List<DogProfile>,
    selectedDogId: Long?,
    activeMedications: List<MedicationSchedule>,
    onSelectDog: (Long) -> Unit,
    onEditDog: (DogProfile) -> Unit
) {
    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = "PackPulse", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${dogs.size} dogs • Local-first health hub",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(dogs, key = { it.id }) { dog ->
                val dogMeds = activeMedications.filter { it.dogId == dog.id }
                DogSummaryCard(
                    dog = dog,
                    medications = dogMeds,
                    selected = dog.id == selectedDogId,
                    onClick = { onSelectDog(dog.id) },
                    onEditClick = { onEditDog(dog) }
                )
            }
        }
    }
}

@Composable
private fun DogSummaryCard(
    dog: DogProfile,
    medications: List<MedicationSchedule>,
    selected: Boolean,
    onClick: () -> Unit,
    onEditClick: () -> Unit
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Pets,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dog.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = dog.breed.ifBlank { "Breed not set" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEditClick) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit ${dog.name}"
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Weight: ${dog.weightKg?.let { "$it kg" } ?: "--"}",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "Height: ${dog.heightCm?.let { "$it cm" } ?: "--"}",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (dog.notes.isNotBlank()) {
                Text(
                    text = dog.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (medications.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Medication,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = medications.joinToString { "${it.medicationName} (${it.timesPerDay}x/day)" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DogDetailPlaceholderPane(dogCount: Int) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Pets,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Select a Dog Profile",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Choose any of your $dogCount dogs on the left to edit measurements, view prescriptions, or record quick bathroom and cough logs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DogDetailPane(
    detail: DogDetailState?,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onEditDog: (DogProfile) -> Unit,
    onQuickBathroomLog: (Long, String) -> Unit,
    onQuickCoughLog: (Long, String) -> Unit
) {
    if (detail == null) {
        DogDetailPlaceholderPane(dogCount = 3)
        return
    }

    val dog = detail.dog

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = dog.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = dog.breed.ifBlank { "Dog Profile" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to pack list"
                            )
                        }
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { onEditDog(dog) },
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Profile & Baseline Measurements",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column {
                            Text("Weight", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = dog.weightKg?.let { "$it kg" } ?: "Not set",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Column {
                            Text("Height", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = dog.heightCm?.let { "$it cm" } ?: "Not set",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                    if (dog.notes.isNotBlank()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = dog.notes,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Quick Log Actions",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                onQuickBathroomLog(dog.id, BathroomLog.TYPE_NORMAL_URINATION)
                            },
                            label = { Text("Normal Urination") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.WaterDrop,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                        AssistChip(
                            onClick = {
                                onQuickBathroomLog(dog.id, BathroomLog.TYPE_FREQUENT_SMALL_VOLUME)
                            },
                            label = { Text("Small / Frequent") }
                        )
                        AssistChip(
                            onClick = {
                                onQuickCoughLog(dog.id, CoughLog.FATIGUE_MILD)
                            },
                            label = { Text("Log Cough (Mild)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.MonitorHeart,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Medications (${detail.medications.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (detail.medications.isEmpty()) {
                        Text(
                            text = "No prescriptions configured yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        detail.medications.forEach { med ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${med.medicationName} • ${med.dosage}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${med.timesPerDay}x/day • ${if (med.active) "Active" else "Paused"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (med.scheduleNotes.isNotBlank()) {
                                    Text(
                                        text = med.scheduleNotes,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Module Activity Summary",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Bathroom logs: ${detail.bathroomLogs.size}", style = MaterialTheme.typography.bodyMedium)
                    Text("Cough / fatigue logs: ${detail.coughLogs.size}", style = MaterialTheme.typography.bodyMedium)
                    Text("Measurements logged: ${detail.measurements.size}", style = MaterialTheme.typography.bodyMedium)
                    Text("Growth photos: ${detail.growthPhotos.size}", style = MaterialTheme.typography.bodyMedium)
                    Text("Medical records: ${detail.medicalRecords.size}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogsOverviewScreen(
    dogs: List<DogProfile>,
    recentBathroomLogs: List<BathroomLog>,
    recentCoughLogs: List<CoughLog>,
    onQuickBathroomLog: (Long, String) -> Unit,
    onQuickCoughLog: (Long, String) -> Unit
) {
    val dogById = remember(dogs) { dogs.associateBy { it.id } }
    val dateFormatter = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Bathroom & Cough Logs") })
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Fast Household Logging",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        dogs.forEach { dog ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = dog.name, style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AssistChip(
                                        onClick = {
                                            onQuickBathroomLog(dog.id, BathroomLog.TYPE_NORMAL_URINATION)
                                        },
                                        label = { Text("+ Urination") }
                                    )
                                    AssistChip(
                                        onClick = {
                                            onQuickCoughLog(dog.id, CoughLog.FATIGUE_MILD)
                                        },
                                        label = { Text("+ Cough") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Recent Bathroom Logs (${recentBathroomLogs.size})",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            if (recentBathroomLogs.isEmpty()) {
                item {
                    Text(
                        text = "No bathroom logs yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(recentBathroomLogs.take(10), key = { "bath_${it.id}" }) { log ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${dogById[log.dogId]?.name ?: "Dog #${log.dogId}"} • ${log.bathroomType}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = dateFormatter.format(Date(log.timestampEpochMs)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Recent Cough Logs (${recentCoughLogs.size})",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            if (recentCoughLogs.isEmpty()) {
                item {
                    Text(
                        text = "No cough episodes logged yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(recentCoughLogs.take(10), key = { "cough_${it.id}" }) { log ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${dogById[log.dogId]?.name ?: "Dog #${log.dogId}"} • Fatigue: ${log.fatigueLevel}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = dateFormatter.format(Date(log.timestampEpochMs)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordsOverviewScreen(
    dogs: List<DogProfile>,
    medicalRecords: List<MedicalRecord>
) {
    val dogById = remember(dogs) { dogs.associateBy { it.id } }
    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Medical Records") })
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (medicalRecords.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Banfield Medical Record Hub",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Room storage is ready for imported Banfield PDFs and parsed visit records across your ${dogs.size} dogs.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(medicalRecords, key = { it.id }) { record ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = record.title,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${dogById[record.dogId]?.name ?: "Dog #${record.dogId}"} • ${record.sourceType}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (record.summary.isNotBlank()) {
                                Text(text = record.summary, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModulePlaceholderScreen(
    title: String,
    subtitle: String,
    dogs: List<DogProfile>,
    icon: ImageVector
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(title) })
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(text = title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Tracking ${dogs.size} profiles in local Room storage.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Preview(name = "Phone (Note20 5G / Fold Cover)", device = Devices.PHONE, showBackground = true)
@Preview(name = "Foldable (Z Fold 5 Unfolded)", device = Devices.FOLDABLE, showBackground = true)
@Composable
private fun PackPulseShellPreview() {
    val sampleDogs = PackPulseSeedData.initialDogs.mapIndexed { index, dog ->
        dog.copy(id = (index + 1).toLong())
    }
    val sampleMeds = listOf(
        MedicationSchedule(
            id = 1L,
            dogId = 1L,
            medicationName = "Proin (Phenylpropanolamine)",
            dosage = "25 mg chewable",
            timesPerDay = 2,
            scheduleNotes = "With morning and evening meals.",
            active = true
        )
    )
    PackPulseTheme(dynamicColor = false) {
        PackPulseShell(
            dogs = sampleDogs,
            activeMedications = sampleMeds,
            recentBathroomLogs = emptyList(),
            recentCoughLogs = emptyList(),
            medicalRecords = emptyList(),
            observeDogDetail = { id ->
                sampleDogs.find { it.id == id }?.let { dog ->
                    DogDetailState(
                        dog = dog,
                        medications = sampleMeds.filter { it.dogId == dog.id }
                    )
                }
            },
            onEditDog = {},
            onQuickBathroomLog = { _, _ -> },
            onQuickCoughLog = { _, _ -> }
        )
    }
}
