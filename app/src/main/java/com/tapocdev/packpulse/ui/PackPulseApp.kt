package com.tapocdev.packpulse.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.content.res.Configuration
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tapocdev.packpulse.data.ai.AiApiConfigStore
import com.tapocdev.packpulse.data.ai.MedicationAiSummaryProvider
import com.tapocdev.packpulse.data.ai.PrescriptionTranscriber
import com.tapocdev.packpulse.data.local.PackPulseSeedData
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementCategory
import com.tapocdev.packpulse.data.medical.MedicalRecordAiParser
import com.tapocdev.packpulse.ui.components.DogProfileEditorDialog
import com.tapocdev.packpulse.ui.screens.DogHistoryScreen
import com.tapocdev.packpulse.ui.screens.DogProfileScreen
import com.tapocdev.packpulse.ui.screens.TodayScreen
import com.tapocdev.packpulse.ui.sheets.BathroomLogSheet
import com.tapocdev.packpulse.ui.sheets.ClothingAndBootSizesSheet
import com.tapocdev.packpulse.ui.sheets.CoughLogSheet
import com.tapocdev.packpulse.ui.sheets.CustomTrackerLogSheet
import com.tapocdev.packpulse.ui.sheets.CustomTrackerSheet
import com.tapocdev.packpulse.ui.sheets.GrowthPhotoEntrySheet
import com.tapocdev.packpulse.ui.sheets.MeasurementTrendsSheet
import com.tapocdev.packpulse.ui.sheets.MedicalRecordEditorSheet
import com.tapocdev.packpulse.ui.sheets.MedicationEditorSheet
import com.tapocdev.packpulse.ui.sheets.ProfilePictureSheet
import com.tapocdev.packpulse.ui.sheets.QuickSymptomEntrySheet
import com.tapocdev.packpulse.ui.sheets.SettingsSheet
import com.tapocdev.packpulse.ui.sheets.SymptomTrackerSheet
import com.tapocdev.packpulse.ui.sheets.VetSummaryExportSheet
import com.tapocdev.packpulse.ui.theme.PackPulseTheme
import com.tapocdev.packpulse.ui.viewmodel.DailyMedicationStatus
import com.tapocdev.packpulse.ui.viewmodel.DogHistoryUiState
import com.tapocdev.packpulse.ui.viewmodel.DogHistoryViewModel
import com.tapocdev.packpulse.ui.viewmodel.DogProfileUiState
import com.tapocdev.packpulse.ui.viewmodel.DogProfileViewModel
import com.tapocdev.packpulse.ui.viewmodel.HistoryCategory
import com.tapocdev.packpulse.ui.viewmodel.TimelineEvent
import com.tapocdev.packpulse.ui.viewmodel.TodayUiState
import com.tapocdev.packpulse.ui.viewmodel.TodayViewModel

enum class PackPulseDestination(
    val label: String,
    val icon: ImageVector
) {
    TODAY("Today", Icons.Default.Today),
    HISTORY("History", Icons.Default.Timeline),
    PROFILES("Profiles", Icons.Default.Pets)
}

private enum class ActiveSheetType {
    NONE,
    SETTINGS,
    QUICK_SYMPTOM_ENTRY,
    AVATAR,
    EDIT_PROFILE,
    MEDICATION,
    SYMPTOM_TRACKER,
    CUSTOM_TRACKER,
    LOG_CUSTOM_TRACKER,
    LOG_BATHROOM,
    LOG_COUGH,
    ADD_GROWTH_PHOTO,
    MEDICAL_RECORD,
    VET_SUMMARY_EXPORT,
    CLOTHING_AND_BOOT_SIZES,
    MEASUREMENT_TRENDS
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun PackPulseApp(
    todayViewModel: TodayViewModel,
    profileViewModel: DogProfileViewModel,
    historyViewModel: DogHistoryViewModel,
    prescriptionTranscriber: PrescriptionTranscriber? = null,
    medicalRecordAiParser: MedicalRecordAiParser? = null,
    medicationAiSummaryService: MedicationAiSummaryProvider? = null,
    aiApiConfigStore: AiApiConfigStore? = null,
    onOpenExactAlarmSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val todayState by todayViewModel.uiState.collectAsStateWithLifecycle()
    val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val historyState by historyViewModel.uiState.collectAsStateWithLifecycle()

    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val isWideScreen = remember(windowAdaptiveInfo) {
        calculatePaneScaffoldDirective(windowAdaptiveInfo).maxHorizontalPartitions > 1
    }

    var currentDestination by rememberSaveable { mutableStateOf(PackPulseDestination.TODAY) }
    var activeSheet by rememberSaveable { mutableStateOf(ActiveSheetType.NONE) }
    var sheetTargetDogId by rememberSaveable { mutableStateOf<Long?>(null) }
    var sheetTargetEntityId by rememberSaveable { mutableStateOf<Long?>(null) }
    var sheetGraphCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var autoLaunchMedicalPicker by rememberSaveable { mutableStateOf(false) }

    fun dismissSheet() {
        activeSheet = ActiveSheetType.NONE
        sheetTargetDogId = null
        sheetTargetEntityId = null
        sheetGraphCategoryName = null
        autoLaunchMedicalPicker = false
    }

    fun launchGrowthPhotoCamera(dog: DogProfile) {
        context.startActivity(
            GrowthPhotoCaptureActivity.createIntent(
                context = context,
                dogId = dog.id
            )
        )
    }

    PackPulseShell(
        currentDestination = currentDestination,
        onSelectDestination = { destination ->
            if (destination == PackPulseDestination.TODAY) {
                todayViewModel.refreshTodayWindow()
            }
            currentDestination = destination
        },
        isWideScreen = isWideScreen,
        todayState = todayState,
        profileState = profileState,
        historyState = historyState,
        onSelectDog = { dogId -> todayViewModel.selectDog(dogId) },
        onOpenSettingsClick = {
            activeSheet = ActiveSheetType.SETTINGS
        },
        onOpenQuickEntry = { dog, trackerId ->
            val matchedTracker = trackerId?.let { id ->
                todayState.symptomTrackers.find { it.id == id }
                    ?: profileState.symptomTrackers.find { it.id == id }
            }
            if (matchedTracker?.builtInKey == HealthTracker.BUILTIN_FACIAL_GROWTH) {
                launchGrowthPhotoCamera(dog)
            } else {
                sheetTargetDogId = dog.id
                sheetTargetEntityId = trackerId
                activeSheet = ActiveSheetType.QUICK_SYMPTOM_ENTRY
            }
        },
        onOpenGrowthGallery = {
            historyViewModel.selectCategory(HistoryCategory.GROWTH_PHOTOS)
            currentDestination = PackPulseDestination.HISTORY
        },
        onGiveMedicationDose = todayViewModel::markMedicationDoseGiven,
        onUndoMedicationDose = todayViewModel::undoLastMedicationDoseToday,
        onChangeAvatarClick = { dog ->
            sheetTargetDogId = dog.id
            activeSheet = ActiveSheetType.AVATAR
        },
        onEditProfileClick = { dog ->
            sheetTargetDogId = dog.id
            activeSheet = ActiveSheetType.EDIT_PROFILE
        },
        onAddMedicationClick = { dog ->
            sheetTargetDogId = dog.id
            sheetTargetEntityId = null
            activeSheet = ActiveSheetType.MEDICATION
        },
        onEditMedicationClick = { med ->
            sheetTargetDogId = med.dogId
            sheetTargetEntityId = med.id
            activeSheet = ActiveSheetType.MEDICATION
        },
        onToggleMedication = profileViewModel::toggleMedication,
        onAddSymptomTrackerClick = { dog ->
            sheetTargetDogId = dog.id
            sheetTargetEntityId = null
            activeSheet = ActiveSheetType.SYMPTOM_TRACKER
        },
        onEditSymptomTrackerClick = { tracker ->
            sheetTargetDogId = tracker.dogId
            sheetTargetEntityId = tracker.id
            activeSheet = ActiveSheetType.SYMPTOM_TRACKER
        },
        onRemoveSymptomTracker = profileViewModel::deleteTracker,
        onLogSymptomTrackerClick = { tracker ->
            if (tracker.builtInKey == HealthTracker.BUILTIN_FACIAL_GROWTH) {
                val dog = profileState.dogs.find { it.id == tracker.dogId }
                    ?: todayState.dogs.find { it.id == tracker.dogId }
                if (dog != null) {
                    launchGrowthPhotoCamera(dog)
                }
            } else {
                sheetTargetDogId = tracker.dogId
                sheetTargetEntityId = tracker.id
                activeSheet = when (tracker.builtInKey) {
                    HealthTracker.BUILTIN_URINATION -> ActiveSheetType.LOG_BATHROOM
                    HealthTracker.BUILTIN_COUGH -> ActiveSheetType.LOG_COUGH
                    else -> ActiveSheetType.LOG_CUSTOM_TRACKER
                }
            }
        },
        onToggleTracker = profileViewModel::toggleTracker,
        onAddCustomTrackerClick = { dog ->
            sheetTargetDogId = dog.id
            sheetTargetEntityId = null
            activeSheet = ActiveSheetType.CUSTOM_TRACKER
        },
        onEditCustomTrackerClick = { tracker ->
            sheetTargetDogId = tracker.dogId
            sheetTargetEntityId = tracker.id
            activeSheet = ActiveSheetType.CUSTOM_TRACKER
        },
        onLogCustomTrackerClick = { tracker ->
            sheetTargetDogId = tracker.dogId
            sheetTargetEntityId = tracker.id
            activeSheet = ActiveSheetType.LOG_CUSTOM_TRACKER
        },
        onSelectHistoryCategory = historyViewModel::selectCategory,
        onSelectHistorySymptomTracker = historyViewModel::selectSymptomTracker,
        onAddBathroomLogClick = { dog ->
            sheetTargetDogId = dog.id
            activeSheet = ActiveSheetType.LOG_BATHROOM
        },
        onDeleteBathroomLog = historyViewModel::deleteBathroomLog,
        onAddCoughLogClick = { dog ->
            sheetTargetDogId = dog.id
            activeSheet = ActiveSheetType.LOG_COUGH
        },
        onDeleteCoughLog = historyViewModel::deleteCoughLog,
        onAddGrowthPhotoClick = { dog -> launchGrowthPhotoCamera(dog) },
        onUpdateGrowthPhotoNotes = historyViewModel::updateGrowthPhotoNotes,
        onDeleteGrowthPhoto = historyViewModel::deleteGrowthPhotoLog,
        onScheduleGrowthReminder = historyViewModel::scheduleGrowthReminder,
        onDisableGrowthReminder = historyViewModel::disableGrowthReminder,
        onOpenExactAlarmSettings = onOpenExactAlarmSettings,
        onAddMedicalRecordClick = { dog ->
            sheetTargetDogId = dog.id
            sheetTargetEntityId = null
            autoLaunchMedicalPicker = false
            activeSheet = ActiveSheetType.MEDICAL_RECORD
        },
        onImportVetClinicDocumentClick = { dog ->
            sheetTargetDogId = dog.id
            sheetTargetEntityId = null
            autoLaunchMedicalPicker = true
            activeSheet = ActiveSheetType.MEDICAL_RECORD
        },
        onShareVetSummaryClick = { dog ->
            sheetTargetDogId = dog.id
            sheetTargetEntityId = null
            activeSheet = ActiveSheetType.VET_SUMMARY_EXPORT
        },
        onOpenClothingAndBootSizesClick = { dog ->
            profileViewModel.selectDog(dog.id)
            sheetTargetDogId = dog.id
            sheetTargetEntityId = null
            activeSheet = ActiveSheetType.CLOTHING_AND_BOOT_SIZES
        },
        onOpenMeasurementGraphsClick = { dog, category ->
            profileViewModel.selectDog(dog.id)
            sheetTargetDogId = dog.id
            sheetTargetEntityId = null
            sheetGraphCategoryName = category?.name
            activeSheet = ActiveSheetType.MEASUREMENT_TRENDS
        },
        onEditMedicalRecordClick = { record ->
            sheetTargetDogId = record.dogId
            sheetTargetEntityId = record.id
            autoLaunchMedicalPicker = false
            activeSheet = ActiveSheetType.MEDICAL_RECORD
        },
        onDeleteMedicalRecord = historyViewModel::deleteMedicalRecord,
        onDeleteCustomTrackerEntry = historyViewModel::deleteCustomTrackerEntry
    )

    if (!profileState.firstLaunchDisclaimerAccepted) {
        FirstLaunchDisclaimerDialog(
            onAccept = profileViewModel::acceptFirstLaunchDisclaimer
        )
    }

    if (activeSheet == ActiveSheetType.SETTINGS) {
        SettingsSheet(
            unitSystem = profileState.unitSystem,
            allDogs = profileState.allDogsIncludingArchived,
            selectedDog = profileState.selectedDog ?: todayState.selectedDog,
            globalSymptomTemplates = profileState.availableSymptomTemplates,
            measurementTypes = profileState.measurementTypes,
            onSelectUnitSystem = profileViewModel::setUnitSystem,
            onCreateDog = profileViewModel::saveDogProfile,
            onSetDogArchived = profileViewModel::setDogArchived,
            onAddGlobalSymptomTracker = profileViewModel::addGlobalSymptomTracker,
            onRemoveGlobalSymptomTracker = profileViewModel::removeGlobalSymptomTracker,
            onAddMeasurementType = profileViewModel::addMeasurementType,
            onRemoveMeasurementType = profileViewModel::removeMeasurementType,
            onDismiss = ::dismissSheet
        )
    }

    val targetDog = profileState.dogs.find { it.id == sheetTargetDogId }
        ?: todayState.dogs.find { it.id == sheetTargetDogId }
        ?: profileState.selectedDog
        ?: todayState.selectedDog

    if (targetDog != null) {
        when (activeSheet) {
            ActiveSheetType.NONE,
            ActiveSheetType.SETTINGS -> Unit

            ActiveSheetType.QUICK_SYMPTOM_ENTRY -> {
                QuickSymptomEntrySheet(
                    dog = targetDog,
                    symptomTrackers = todayState.symptomTrackers.ifEmpty { profileState.symptomTrackers },
                    initialTrackerId = sheetTargetEntityId,
                    onDismiss = ::dismissSheet,
                    onLogBathroom = { type, notes ->
                        todayViewModel.addBathroomLog(targetDog.id, type, notes)
                        dismissSheet()
                    },
                    onLogCough = { fatigue, tag, notes ->
                        todayViewModel.addCoughLog(targetDog.id, fatigue, tag, notes)
                        dismissSheet()
                    },
                    onLogGrowthPhoto = { path, notes ->
                        todayViewModel.addGrowthPhotoLog(targetDog.id, path, notes)
                        dismissSheet()
                    },
                    onOpenGrowthPhotoCamera = {
                        dismissSheet()
                        launchGrowthPhotoCamera(targetDog)
                    },
                    onLogCustomSymptom = { tracker, valueText, notes ->
                        todayViewModel.logSymptomTrackerEntry(tracker, valueText, notes)
                        dismissSheet()
                    },
                    onCreateNewSymptomTracker = {
                        sheetTargetEntityId = null
                        activeSheet = ActiveSheetType.SYMPTOM_TRACKER
                    }
                )
            }

            ActiveSheetType.AVATAR -> {
                ProfilePictureSheet(
                    dog = targetDog,
                    onDismiss = ::dismissSheet,
                    onSaveAvatar = { path, preset ->
                        profileViewModel.updateDogAvatar(targetDog, path, preset)
                        dismissSheet()
                    }
                )
            }

            ActiveSheetType.EDIT_PROFILE -> {
                DogProfileEditorDialog(
                    dog = targetDog,
                    unitSystem = profileState.unitSystem,
                    onDismiss = ::dismissSheet,
                    onSave = { updated ->
                        profileViewModel.saveDogProfile(updated)
                        dismissSheet()
                    }
                )
            }

            ActiveSheetType.MEDICATION -> {
                val existing = sheetTargetEntityId?.let { id ->
                    profileState.medications.find { it.id == id }
                        ?: todayState.dailyMedications.map { it.schedule }.find { it.id == id }
                } ?: MedicationSchedule(
                    dogId = targetDog.id,
                    medicationName = "",
                    dosage = "",
                    timesPerDay = 1,
                    scheduleNotes = "",
                    active = true
                )
                MedicationEditorSheet(
                    dogName = targetDog.name,
                    initialSchedule = existing,
                    quickChooseMedications = profileState.medicationQuickPresets,
                    prescriptionTranscriber = prescriptionTranscriber,
                    medicationAiSummaryService = medicationAiSummaryService,
                    aiApiConfigStore = aiApiConfigStore,
                    onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                    onDismiss = ::dismissSheet,
                    onSave = { saved ->
                        profileViewModel.saveMedication(saved)
                        dismissSheet()
                    },
                    onDelete = { toDelete ->
                        profileViewModel.deleteMedication(toDelete)
                        dismissSheet()
                    }
                )
            }

            ActiveSheetType.SYMPTOM_TRACKER -> {
                val existing = sheetTargetEntityId?.let { id ->
                    profileState.symptomTrackers.find { it.id == id }
                } ?: HealthTracker(
                    dogId = targetDog.id,
                    name = "",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = null,
                    active = true
                )
                SymptomTrackerSheet(
                    dogName = targetDog.name,
                    initialTracker = existing,
                    availableTemplates = profileState.availableSymptomTemplates,
                    onDismiss = ::dismissSheet,
                    onSave = { saved ->
                        profileViewModel.saveTracker(saved)
                        dismissSheet()
                    },
                    onDelete = { toDelete ->
                        profileViewModel.deleteTracker(toDelete)
                        dismissSheet()
                    }
                )
            }

            ActiveSheetType.CUSTOM_TRACKER -> {
                val existing = sheetTargetEntityId?.let { id ->
                    profileState.customTrackers.find { it.id == id }
                } ?: HealthTracker(
                    dogId = targetDog.id,
                    name = "",
                    trackerCategory = HealthTracker.CATEGORY_CUSTOM,
                    trackerType = HealthTracker.TYPE_LAB_INPUT,
                    active = true
                )
                CustomTrackerSheet(
                    dogName = targetDog.name,
                    initialTracker = existing,
                    onDismiss = ::dismissSheet,
                    onSave = { saved ->
                        profileViewModel.saveTracker(saved)
                        dismissSheet()
                    },
                    onDelete = { toDelete ->
                        profileViewModel.deleteTracker(toDelete)
                        dismissSheet()
                    }
                )
            }

            ActiveSheetType.LOG_CUSTOM_TRACKER -> {
                val tracker = sheetTargetEntityId?.let { id ->
                    profileState.customTrackers.find { it.id == id }
                        ?: profileState.symptomTrackers.find { it.id == id }
                        ?: historyState.customTrackers.find { it.id == id }
                        ?: historyState.symptomTrackers.find { it.id == id }
                }
                if (tracker != null) {
                    CustomTrackerLogSheet(
                        tracker = tracker,
                        onDismiss = ::dismissSheet,
                        onSave = { valueText, notes ->
                            profileViewModel.logCustomTrackerEntry(tracker, valueText, notes)
                            dismissSheet()
                        }
                    )
                }
            }

            ActiveSheetType.LOG_BATHROOM -> {
                BathroomLogSheet(
                    dogName = targetDog.name,
                    onDismiss = ::dismissSheet,
                    onSave = { type, notes ->
                        historyViewModel.addBathroomLog(targetDog.id, type, notes)
                        dismissSheet()
                    }
                )
            }

            ActiveSheetType.LOG_COUGH -> {
                CoughLogSheet(
                    dogName = targetDog.name,
                    onDismiss = ::dismissSheet,
                    onSave = { fatigue, tag, notes ->
                        historyViewModel.addCoughLog(targetDog.id, fatigue, tag, notes)
                        dismissSheet()
                    }
                )
            }

            ActiveSheetType.ADD_GROWTH_PHOTO -> {
                GrowthPhotoEntrySheet(
                    dogId = targetDog.id,
                    dogName = targetDog.name,
                    onDismiss = ::dismissSheet,
                    onSave = { path, notes ->
                        historyViewModel.addGrowthPhotoLog(targetDog.id, path, notes)
                        dismissSheet()
                    }
                )
            }

            ActiveSheetType.MEDICAL_RECORD -> {
                val existing = sheetTargetEntityId?.let { id ->
                    historyState.medicalRecords.find { it.id == id }
                } ?: MedicalRecord(
                    dogId = targetDog.id,
                    sourceType = MedicalRecord.SOURCE_VET_CLINIC_PDF,
                    visitDateEpochMs = System.currentTimeMillis(),
                    title = ""
                )
                val existingLabs = if (existing.id != 0L) {
                    historyState.labValuesByRecordId[existing.id].orEmpty()
                } else {
                    emptyList()
                }
                MedicalRecordEditorSheet(
                    dogName = targetDog.name,
                    initialRecord = existing,
                    initialLabValues = existingLabs,
                    autoLaunchDocumentPicker = autoLaunchMedicalPicker,
                    medicalRecordAiParser = medicalRecordAiParser,
                    aiApiConfigStore = aiApiConfigStore,
                    onDismiss = ::dismissSheet,
                    onSave = { record, labValues ->
                        historyViewModel.saveMedicalRecordWithLabValues(record, labValues)
                        dismissSheet()
                    }
                )
            }

            ActiveSheetType.VET_SUMMARY_EXPORT -> {
                VetSummaryExportSheet(
                    dog = targetDog,
                    unitSystem = profileState.unitSystem,
                    loadSnapshot = historyViewModel::loadDogSummarySnapshot,
                    onDismiss = ::dismissSheet
                )
            }

            ActiveSheetType.CLOTHING_AND_BOOT_SIZES -> {
                ClothingAndBootSizesSheet(
                    dog = targetDog,
                    unitSystem = profileState.unitSystem,
                    onSelectUnitSystem = profileViewModel::setUnitSystem,
                    onOpenGraphClick = {
                        val hasClothing = targetDog.backLengthCm != null ||
                            targetDog.chestGirthCm != null ||
                            targetDog.neckCircumferenceCm != null ||
                            targetDog.bellyWaistGirthCm != null ||
                            targetDog.frontLegLengthCm != null
                        val hasPaw = targetDog.frontPawWidthCm != null ||
                            targetDog.frontPawLengthCm != null ||
                            targetDog.rearPawWidthCm != null ||
                            targetDog.rearPawLengthCm != null ||
                            targetDog.ankleCircumferenceCm != null
                        sheetGraphCategoryName = if (!hasClothing && hasPaw) {
                            TrackedMeasurementCategory.PAW_AND_BOOT.name
                        } else {
                            TrackedMeasurementCategory.CLOTHING_FIT.name
                        }
                        activeSheet = ActiveSheetType.MEASUREMENT_TRENDS
                    },
                    onDismiss = ::dismissSheet,
                    onSave = { sizes ->
                        profileViewModel.saveClothingAndBootSizes(targetDog, sizes)
                        dismissSheet()
                    }
                )
            }

            ActiveSheetType.MEASUREMENT_TRENDS -> {
                val initialCategory = sheetGraphCategoryName?.let { name ->
                    TrackedMeasurementCategory.entries.find { it.name == name }
                }
                MeasurementTrendsSheet(
                    dog = targetDog,
                    measurements = profileState.measurements.filter { it.dogId == targetDog.id },
                    unitSystem = profileState.unitSystem,
                    initialCategory = initialCategory,
                    onSelectUnitSystem = profileViewModel::setUnitSystem,
                    onDismiss = ::dismissSheet
                )
            }
        }
    }
}

@Composable
fun FirstLaunchDisclaimerDialog(
    onAccept: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        icon = {
            Icon(
                imageVector = Icons.Default.HealthAndSafety,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Important Health & Legal Notice",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "PackPulse is a personal organizational log only and does not provide veterinary, diagnostic, or medical advice.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Always consult a licensed veterinarian for medical decisions, diagnoses, treatment plans, and medication dosing (including prescriptions such as Proin).",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "PackPulse is provided \"AS IS\" without warranty. The app creator is not responsible or liable for any injuries, harm, missed reminders, data loss, or damages resulting from use of this app.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "See Settings → About anytime for full Terms & Conditions, License, and Disclaimer & Indemnity details.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onAccept) {
                Text("I Understand & Agree")
            }
        }
    )
}

@Composable
fun PackPulseShell(
    currentDestination: PackPulseDestination,
    onSelectDestination: (PackPulseDestination) -> Unit,
    isWideScreen: Boolean,
    todayState: TodayUiState,
    profileState: DogProfileUiState,
    historyState: DogHistoryUiState,
    onSelectDog: (Long) -> Unit,
    onOpenSettingsClick: () -> Unit,
    onOpenQuickEntry: (DogProfile, Long?) -> Unit,
    onOpenGrowthGallery: () -> Unit,
    onGiveMedicationDose: (MedicationSchedule) -> Unit,
    onUndoMedicationDose: (MedicationSchedule) -> Unit,
    onChangeAvatarClick: (DogProfile) -> Unit,
    onEditProfileClick: (DogProfile) -> Unit,
    onAddMedicationClick: (DogProfile) -> Unit,
    onEditMedicationClick: (MedicationSchedule) -> Unit,
    onToggleMedication: (MedicationSchedule) -> Unit,
    onAddSymptomTrackerClick: (DogProfile) -> Unit,
    onEditSymptomTrackerClick: (HealthTracker) -> Unit,
    onRemoveSymptomTracker: (HealthTracker) -> Unit,
    onLogSymptomTrackerClick: (HealthTracker) -> Unit,
    onToggleTracker: (HealthTracker) -> Unit,
    onAddCustomTrackerClick: (DogProfile) -> Unit,
    onEditCustomTrackerClick: (HealthTracker) -> Unit,
    onLogCustomTrackerClick: (HealthTracker) -> Unit,
    onSelectHistoryCategory: (HistoryCategory) -> Unit,
    onSelectHistorySymptomTracker: (Long?) -> Unit,
    onAddBathroomLogClick: (DogProfile) -> Unit,
    onDeleteBathroomLog: (BathroomLog) -> Unit,
    onAddCoughLogClick: (DogProfile) -> Unit,
    onDeleteCoughLog: (CoughLog) -> Unit,
    onAddGrowthPhotoClick: (DogProfile) -> Unit,
    onUpdateGrowthPhotoNotes: (GrowthPhotoLog, String) -> Unit,
    onDeleteGrowthPhoto: (GrowthPhotoLog) -> Unit,
    onScheduleGrowthReminder: (dogId: Long, intervalDays: Int, hourOfDay: Int, minute: Int) -> Unit,
    onDisableGrowthReminder: (dogId: Long) -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onAddMedicalRecordClick: (DogProfile) -> Unit,
    onImportVetClinicDocumentClick: (DogProfile) -> Unit = onAddMedicalRecordClick,
    onShareVetSummaryClick: (DogProfile) -> Unit = {},
    onOpenClothingAndBootSizesClick: (DogProfile) -> Unit = {},
    onOpenMeasurementGraphsClick: (DogProfile, TrackedMeasurementCategory?) -> Unit = { _, _ -> },
    onEditMedicalRecordClick: (MedicalRecord) -> Unit,
    onDeleteMedicalRecord: (MedicalRecord) -> Unit,
    onDeleteCustomTrackerEntry: (CustomTrackerEntry) -> Unit
) {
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
                    onClick = { onSelectDestination(destination) }
                )
            }
        }
    ) {
        when (currentDestination) {
            PackPulseDestination.TODAY -> TodayScreen(
                uiState = todayState,
                isWideScreen = isWideScreen,
                onSelectDog = onSelectDog,
                onOpenQuickEntry = onOpenQuickEntry,
                onTakeGrowthPhotoClick = onAddGrowthPhotoClick,
                onOpenGrowthGallery = onOpenGrowthGallery,
                onGiveMedicationDose = onGiveMedicationDose,
                onUndoMedicationDose = onUndoMedicationDose,
                onAddMedicationClick = onAddMedicationClick,
                onEditMedicationClick = onEditMedicationClick,
                onDeleteBathroomLog = onDeleteBathroomLog,
                onDeleteCoughLog = onDeleteCoughLog,
                onDeleteGrowthPhoto = onDeleteGrowthPhoto,
                onDeleteCustomTrackerEntry = onDeleteCustomTrackerEntry,
                onOpenFullHistory = { onSelectDestination(PackPulseDestination.HISTORY) },
                onOpenSettingsClick = onOpenSettingsClick,
                onShareVetSummaryClick = onShareVetSummaryClick
            )

            PackPulseDestination.HISTORY -> DogHistoryScreen(
                uiState = historyState,
                isWideScreen = isWideScreen,
                onSelectDog = onSelectDog,
                onSelectCategory = onSelectHistoryCategory,
                onSelectSymptomTracker = onSelectHistorySymptomTracker,
                onAddBathroomLogClick = onAddBathroomLogClick,
                onDeleteBathroomLog = onDeleteBathroomLog,
                onAddCoughLogClick = onAddCoughLogClick,
                onDeleteCoughLog = onDeleteCoughLog,
                onAddGrowthPhotoClick = onAddGrowthPhotoClick,
                onUpdateGrowthPhotoNotes = onUpdateGrowthPhotoNotes,
                onDeleteGrowthPhoto = onDeleteGrowthPhoto,
                onScheduleGrowthReminder = onScheduleGrowthReminder,
                onDisableGrowthReminder = onDisableGrowthReminder,
                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                onAddMedicalRecordClick = onAddMedicalRecordClick,
                onImportVetClinicDocumentClick = onImportVetClinicDocumentClick,
                onShareVetSummaryClick = onShareVetSummaryClick,
                onEditMedicalRecordClick = onEditMedicalRecordClick,
                onDeleteMedicalRecord = onDeleteMedicalRecord,
                onLogCustomTrackerClick = onLogCustomTrackerClick,
                onAddCustomTrackerClick = onAddCustomTrackerClick,
                onDeleteCustomTrackerEntry = onDeleteCustomTrackerEntry,
                onOpenSettingsClick = onOpenSettingsClick,
                unitSystem = profileState.unitSystem
            )

            PackPulseDestination.PROFILES -> DogProfileScreen(
                uiState = profileState,
                isWideScreen = isWideScreen,
                onSelectDog = onSelectDog,
                onOpenSettingsClick = onOpenSettingsClick,
                onChangeAvatarClick = onChangeAvatarClick,
                onEditProfileClick = onEditProfileClick,
                onAddMedicationClick = onAddMedicationClick,
                onEditMedicationClick = onEditMedicationClick,
                onToggleMedication = onToggleMedication,
                onAddSymptomTrackerClick = onAddSymptomTrackerClick,
                onEditSymptomTrackerClick = onEditSymptomTrackerClick,
                onRemoveSymptomTracker = onRemoveSymptomTracker,
                onLogSymptomTrackerClick = onLogSymptomTrackerClick,
                onToggleTracker = onToggleTracker,
                onAddCustomTrackerClick = onAddCustomTrackerClick,
                onEditCustomTrackerClick = onEditCustomTrackerClick,
                onLogCustomTrackerClick = onLogCustomTrackerClick,
                onShareVetSummaryClick = onShareVetSummaryClick,
                onUploadVetRecordsClick = onAddMedicalRecordClick,
                onOpenClothingAndBootSizesClick = onOpenClothingAndBootSizesClick,
                onOpenMeasurementGraphsClick = onOpenMeasurementGraphsClick
            )
        }
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Preview(name = "Today Home - Phone Light", device = Devices.PHONE, showBackground = true)
@Preview(
    name = "Today Home - Phone Dark",
    device = Devices.PHONE,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Preview(name = "Today Home - Foldable Light", device = Devices.FOLDABLE, showBackground = true)
@Preview(
    name = "Today Home - Foldable Dark",
    device = Devices.FOLDABLE,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun PackPulseTodayPreview() {
    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val isWideScreen = calculatePaneScaffoldDirective(windowAdaptiveInfo).maxHorizontalPartitions > 1
    val dogs = PackPulseSeedData.initialDogs.mapIndexed { i, dog -> dog.copy(id = (i + 1).toLong()) }
    val selected = dogs.first()
    val proin = MedicationSchedule(
        id = 1L,
        dogId = 1L,
        medicationName = "Proin (Phenylpropanolamine)",
        dosage = "25 mg chewable",
        timesPerDay = 2,
        scheduleNotes = "Morning and evening meals",
        active = true
    )
    val symptoms = listOf(
        HealthTracker(
            id = 1L,
            dogId = 1L,
            name = "Urination Tracker",
            trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
            trackerType = HealthTracker.TYPE_COUNTER,
            builtInKey = HealthTracker.BUILTIN_URINATION,
            active = true
        )
    )
    val sampleBathroom = BathroomLog(
        id = 1L,
        dogId = 1L,
        timestampEpochMs = 1_760_000_000_000L,
        bathroomType = BathroomLog.TYPE_NORMAL_URINATION,
        notes = "Good volume after morning Proin dose"
    )
    val previewToday = TodayUiState(
        dogs = dogs,
        selectedDog = selected,
        dayStartEpochMs = 1_759_968_000_000L,
        dailyMedications = listOf(DailyMedicationStatus(proin, emptyList())),
        symptomTrackers = symptoms,
        todaySymptomTimeline = listOf(TimelineEvent.Bathroom(sampleBathroom)),
        isLoading = false
    )
    val previewProfile = DogProfileUiState(
        dogs = dogs,
        selectedDog = selected,
        medications = listOf(proin),
        symptomTrackers = symptoms,
        isLoading = false
    )
    val previewHistory = DogHistoryUiState(
        dogs = dogs,
        selectedDog = selected,
        bathroomLogs = listOf(sampleBathroom),
        allChronologicalEvents = listOf(TimelineEvent.Bathroom(sampleBathroom)),
        isLoading = false
    )

    PackPulseTheme(dynamicColor = false) {
        PackPulseShell(
            currentDestination = PackPulseDestination.TODAY,
            onSelectDestination = {},
            isWideScreen = isWideScreen,
            todayState = previewToday,
            profileState = previewProfile,
            historyState = previewHistory,
            onSelectDog = {},
            onOpenSettingsClick = {},
            onOpenQuickEntry = { _, _ -> },
            onOpenGrowthGallery = {},
            onGiveMedicationDose = {},
            onUndoMedicationDose = {},
            onChangeAvatarClick = {},
            onEditProfileClick = {},
            onAddMedicationClick = {},
            onEditMedicationClick = {},
            onToggleMedication = {},
            onAddSymptomTrackerClick = {},
            onEditSymptomTrackerClick = {},
            onRemoveSymptomTracker = {},
            onLogSymptomTrackerClick = {},
            onToggleTracker = {},
            onAddCustomTrackerClick = {},
            onEditCustomTrackerClick = {},
            onLogCustomTrackerClick = {},
            onSelectHistoryCategory = {},
            onSelectHistorySymptomTracker = {},
            onAddBathroomLogClick = {},
            onDeleteBathroomLog = {},
            onAddCoughLogClick = {},
            onDeleteCoughLog = {},
            onAddGrowthPhotoClick = {},
            onUpdateGrowthPhotoNotes = { _, _ -> },
            onDeleteGrowthPhoto = {},
            onScheduleGrowthReminder = { _, _, _, _ -> },
            onDisableGrowthReminder = {},
            onOpenExactAlarmSettings = {},
            onAddMedicalRecordClick = {},
            onEditMedicalRecordClick = {},
            onDeleteMedicalRecord = {},
            onDeleteCustomTrackerEntry = {}
        )
    }
}
