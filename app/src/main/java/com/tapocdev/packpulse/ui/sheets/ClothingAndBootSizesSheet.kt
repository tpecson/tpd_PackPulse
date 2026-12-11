package com.tapocdev.packpulse.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.ClothingAndBootMeasurements
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClothingAndBootSizesSheet(
    dog: DogProfile,
    unitSystem: UnitSystem,
    onSelectUnitSystem: (UnitSystem) -> Unit,
    onOpenGraphClick: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (ClothingAndBootMeasurements) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeUnit by rememberSaveable(dog.id) { mutableStateOf(unitSystem) }

    val initial = remember(dog.id, dog.clothingAndBootMeasurements()) {
        dog.clothingAndBootMeasurements()
    }

    var backLengthText by rememberSaveable(dog.id) {
        mutableStateOf(MeasurementUnitConverter.formatEditableFineLength(initial.backLengthCm, activeUnit))
    }
    var chestGirthText by rememberSaveable(dog.id) {
        mutableStateOf(MeasurementUnitConverter.formatEditableFineLength(initial.chestGirthCm, activeUnit))
    }
    var neckCircumferenceText by rememberSaveable(dog.id) {
        mutableStateOf(MeasurementUnitConverter.formatEditableFineLength(initial.neckCircumferenceCm, activeUnit))
    }
    var bellyWaistGirthText by rememberSaveable(dog.id) {
        mutableStateOf(MeasurementUnitConverter.formatEditableFineLength(initial.bellyWaistGirthCm, activeUnit))
    }
    var frontLegLengthText by rememberSaveable(dog.id) {
        mutableStateOf(MeasurementUnitConverter.formatEditableFineLength(initial.frontLegLengthCm, activeUnit))
    }
    var frontPawWidthText by rememberSaveable(dog.id) {
        mutableStateOf(MeasurementUnitConverter.formatEditableFineLength(initial.frontPawWidthCm, activeUnit))
    }
    var frontPawLengthText by rememberSaveable(dog.id) {
        mutableStateOf(MeasurementUnitConverter.formatEditableFineLength(initial.frontPawLengthCm, activeUnit))
    }
    var rearPawWidthText by rememberSaveable(dog.id) {
        mutableStateOf(MeasurementUnitConverter.formatEditableFineLength(initial.rearPawWidthCm, activeUnit))
    }
    var rearPawLengthText by rememberSaveable(dog.id) {
        mutableStateOf(MeasurementUnitConverter.formatEditableFineLength(initial.rearPawLengthCm, activeUnit))
    }
    var ankleCircumferenceText by rememberSaveable(dog.id) {
        mutableStateOf(MeasurementUnitConverter.formatEditableFineLength(initial.ankleCircumferenceCm, activeUnit))
    }

    var validationError by remember { mutableStateOf<String?>(null) }

    fun convertFieldText(raw: String, fromUnit: UnitSystem, toUnit: UnitSystem): String {
        if (fromUnit == toUnit) return raw
        val parsed = raw.trim().toDoubleOrNull() ?: return raw
        val canonicalCm = MeasurementUnitConverter.displayLengthToCm(parsed, fromUnit)
        return MeasurementUnitConverter.formatEditableFineLength(canonicalCm, toUnit)
    }

    fun switchUnit(targetUnit: UnitSystem) {
        if (targetUnit == activeUnit) return
        val previous = activeUnit
        backLengthText = convertFieldText(backLengthText, previous, targetUnit)
        chestGirthText = convertFieldText(chestGirthText, previous, targetUnit)
        neckCircumferenceText = convertFieldText(neckCircumferenceText, previous, targetUnit)
        bellyWaistGirthText = convertFieldText(bellyWaistGirthText, previous, targetUnit)
        frontLegLengthText = convertFieldText(frontLegLengthText, previous, targetUnit)
        frontPawWidthText = convertFieldText(frontPawWidthText, previous, targetUnit)
        frontPawLengthText = convertFieldText(frontPawLengthText, previous, targetUnit)
        rearPawWidthText = convertFieldText(rearPawWidthText, previous, targetUnit)
        rearPawLengthText = convertFieldText(rearPawLengthText, previous, targetUnit)
        ankleCircumferenceText = convertFieldText(ankleCircumferenceText, previous, targetUnit)
        activeUnit = targetUnit
        onSelectUnitSystem(targetUnit)
    }

    fun parseFieldToCm(
        raw: String,
        originalCm: Double?,
        fieldLabel: String
    ): Pair<Double?, String?> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null to null
        // Preserve exact canonical value if the user did not modify the displayed number
        val untouchedText = MeasurementUnitConverter.formatEditableFineLength(originalCm, activeUnit)
        if (originalCm != null && trimmed == untouchedText) {
            return originalCm to null
        }
        val parsed = trimmed.toDoubleOrNull()
            ?: return null to "$fieldLabel must be a valid number."
        if (parsed < 0.0) return null to "$fieldLabel cannot be negative."
        return MeasurementUnitConverter.displayLengthToCm(parsed, activeUnit) to null
    }

    val unitSuffix = MeasurementUnitConverter.lengthUnitLabel(activeUnit)
    val unitChoices = listOf(
        UnitSystem.IMPERIAL to "Inches (in)",
        UnitSystem.METRIC to "Centimeters (cm)"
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Default.Checkroom,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Clothing & Boot Sizes",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${dog.name} • Changes are tracked over time",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onOpenGraphClick,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 12.dp,
                        vertical = 6.dp
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Graph", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Unit Switcher (in / cm)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                unitChoices.forEachIndexed { index, (system, label) ->
                    SegmentedButton(
                        selected = activeUnit == system,
                        onClick = { switchUnit(system) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = unitChoices.size
                        ),
                        label = { Text(label) }
                    )
                }
            }

            // Section 1: Clothing & Harness Fit
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Checkroom,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Body, Harness & Coat Fit",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SizeNumberField(
                            label = "Back Length",
                            value = backLengthText,
                            unitSuffix = unitSuffix,
                            supporting = "Neck base to tail",
                            onValueChange = {
                                backLengthText = it
                                validationError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SizeNumberField(
                            label = "Chest Girth",
                            value = chestGirthText,
                            unitSuffix = unitSuffix,
                            supporting = "Widest ribcage",
                            onValueChange = {
                                chestGirthText = it
                                validationError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SizeNumberField(
                            label = "Neck Circumference",
                            value = neckCircumferenceText,
                            unitSuffix = unitSuffix,
                            supporting = "Collar / base",
                            onValueChange = {
                                neckCircumferenceText = it
                                validationError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SizeNumberField(
                            label = "Belly / Waist Girth",
                            value = bellyWaistGirthText,
                            unitSuffix = unitSuffix,
                            supporting = "Narrowest waist",
                            onValueChange = {
                                bellyWaistGirthText = it
                                validationError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    SizeNumberField(
                        label = "Front Leg Length",
                        value = frontLegLengthText,
                        unitSuffix = unitSuffix,
                        supporting = "Chest / armpit to wrist for sleeved coats",
                        onValueChange = {
                            frontLegLengthText = it
                            validationError = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Section 2: Boot & Paw Fit
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Paw & Boot Fit",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SizeNumberField(
                            label = "Front Paw Width",
                            value = frontPawWidthText,
                            unitSuffix = unitSuffix,
                            supporting = "Weight-bearing",
                            onValueChange = {
                                frontPawWidthText = it
                                validationError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SizeNumberField(
                            label = "Front Paw Length",
                            value = frontPawLengthText,
                            unitSuffix = unitSuffix,
                            supporting = "Heel to nail tip",
                            onValueChange = {
                                frontPawLengthText = it
                                validationError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SizeNumberField(
                            label = "Rear Paw Width",
                            value = rearPawWidthText,
                            unitSuffix = unitSuffix,
                            supporting = "Weight-bearing",
                            onValueChange = {
                                rearPawWidthText = it
                                validationError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SizeNumberField(
                            label = "Rear Paw Length",
                            value = rearPawLengthText,
                            unitSuffix = unitSuffix,
                            supporting = "Heel to nail tip",
                            onValueChange = {
                                rearPawLengthText = it
                                validationError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    SizeNumberField(
                        label = "Ankle Circumference",
                        value = ankleCircumferenceText,
                        unitSuffix = unitSuffix,
                        supporting = "Narrowest point above paw for boot strap",
                        onValueChange = {
                            ankleCircumferenceText = it
                            validationError = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val fields = listOf(
                            parseFieldToCm(backLengthText, initial.backLengthCm, "Back Length"),
                            parseFieldToCm(chestGirthText, initial.chestGirthCm, "Chest Girth"),
                            parseFieldToCm(neckCircumferenceText, initial.neckCircumferenceCm, "Neck Circumference"),
                            parseFieldToCm(bellyWaistGirthText, initial.bellyWaistGirthCm, "Belly / Waist Girth"),
                            parseFieldToCm(frontLegLengthText, initial.frontLegLengthCm, "Front Leg Length"),
                            parseFieldToCm(frontPawWidthText, initial.frontPawWidthCm, "Front Paw Width"),
                            parseFieldToCm(frontPawLengthText, initial.frontPawLengthCm, "Front Paw Length"),
                            parseFieldToCm(rearPawWidthText, initial.rearPawWidthCm, "Rear Paw Width"),
                            parseFieldToCm(rearPawLengthText, initial.rearPawLengthCm, "Rear Paw Length"),
                            parseFieldToCm(ankleCircumferenceText, initial.ankleCircumferenceCm, "Ankle Circumference")
                        )
                        val firstError = fields.firstNotNullOfOrNull { it.second }
                        if (firstError != null) {
                            validationError = firstError
                            return@Button
                        }
                        onSave(
                            ClothingAndBootMeasurements(
                                backLengthCm = fields[0].first,
                                chestGirthCm = fields[1].first,
                                neckCircumferenceCm = fields[2].first,
                                bellyWaistGirthCm = fields[3].first,
                                frontLegLengthCm = fields[4].first,
                                frontPawWidthCm = fields[5].first,
                                frontPawLengthCm = fields[6].first,
                                rearPawWidthCm = fields[7].first,
                                rearPawLengthCm = fields[8].first,
                                ankleCircumferenceCm = fields[9].first
                            )
                        )
                    }
                ) {
                    Text("Save Sizes")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SizeNumberField(
    label: String,
    value: String,
    unitSuffix: String,
    supporting: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            if (input.isEmpty() || input.matches(Regex("""^\d*\.?\d*$"""))) {
                onValueChange(input)
            }
        },
        label = { Text(label) },
        suffix = { Text(unitSuffix) },
        supportingText = { Text(supporting) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}
