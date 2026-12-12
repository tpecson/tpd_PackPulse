package com.tapocdev.packpulse.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DogProfileEditorDialog(
    dog: DogProfile,
    unitSystem: UnitSystem = UnitSystem.METRIC,
    onDismiss: () -> Unit,
    onSave: (DogProfile) -> Unit
) {
    var name by rememberSaveable(dog.id) { mutableStateOf(dog.name) }
    var breed by rememberSaveable(dog.id) { mutableStateOf(dog.breed) }
    var gender by rememberSaveable(dog.id) { mutableStateOf(dog.gender) }
    var birthDateEpochMs by rememberSaveable(dog.id) { mutableStateOf(dog.birthDateEpochMs) }
    var showBirthDatePicker by rememberSaveable(dog.id) { mutableStateOf(false) }

    val initialHeightText = dog.heightCm?.let {
        MeasurementUnitConverter.formatNumber(
            MeasurementUnitConverter.heightCmToDisplay(it, unitSystem)
        )
    }.orEmpty()
    val initialWeightText = dog.weightKg?.let {
        MeasurementUnitConverter.formatNumber(
            MeasurementUnitConverter.weightKgToDisplay(it, unitSystem)
        )
    }.orEmpty()
    var heightText by rememberSaveable(dog.id, unitSystem) {
        mutableStateOf(initialHeightText)
    }
    var weightText by rememberSaveable(dog.id, unitSystem) {
        mutableStateOf(initialWeightText)
    }
    var notes by rememberSaveable(dog.id) { mutableStateOf(dog.notes) }

    val parsedHeightDisplay = heightText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val parsedWeightDisplay = weightText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val heightInvalid = heightText.trim().isNotEmpty() && parsedHeightDisplay == null
    val weightInvalid = weightText.trim().isNotEmpty() && parsedWeightDisplay == null
    val canSave = name.trim().isNotEmpty() && !heightInvalid && !weightInvalid

    val lengthUnit = MeasurementUnitConverter.lengthUnitLabel(unitSystem)
    val weightUnit = MeasurementUnitConverter.weightUnitLabel(unitSystem)

    val previewAgeText = birthDateEpochMs?.let {
        dog.copy(birthDateEpochMs = it).formattedAge()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = if (dog.id == 0L) "Add Dog Profile" else "Edit ${dog.name}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name *") },
                    singleLine = true,
                    isError = name.trim().isEmpty(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = breed,
                    onValueChange = { breed = it },
                    label = { Text("Breed") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Gender",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DogProfile.genderOptions.forEach { option ->
                            val selected = gender.equals(option, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    gender = if (selected) "" else option
                                },
                                label = { Text(option) }
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Birthdate",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showBirthDatePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = birthDateEpochMs?.let { epoch ->
                                    val dateStr = DogProfile.formatBirthDate(epoch)
                                    if (!previewAgeText.isNullOrBlank()) {
                                        "$dateStr ($previewAgeText)"
                                    } else {
                                        dateStr
                                    }
                                } ?: "Select Birthdate"
                            )
                        }
                        if (birthDateEpochMs != null) {
                            IconButton(onClick = { birthDateEpochMs = null }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear birthdate"
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it },
                        label = { Text("Height ($lengthUnit)") },
                        singleLine = true,
                        isError = heightInvalid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Weight ($weightUnit)") },
                        singleLine = true,
                        isError = weightInvalid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Health Focus & Notes") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    val canonicalHeightCm = if (heightText.trim() == initialHeightText.trim()) {
                        dog.heightCm
                    } else {
                        parsedHeightDisplay?.let {
                            MeasurementUnitConverter.displayHeightToCm(it, unitSystem)
                        }
                    }
                    val canonicalWeightKg = if (weightText.trim() == initialWeightText.trim()) {
                        dog.weightKg
                    } else {
                        parsedWeightDisplay?.let {
                            MeasurementUnitConverter.displayWeightToKg(it, unitSystem)
                        }
                    }
                    onSave(
                        dog.copy(
                            name = name.trim(),
                            breed = breed.trim(),
                            gender = gender.trim(),
                            birthDateEpochMs = birthDateEpochMs,
                            heightCm = canonicalHeightCm,
                            weightKg = canonicalWeightKg,
                            notes = notes.trim()
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (showBirthDatePicker) {
        val initialPickerMillis = birthDateEpochMs
            ?: LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialPickerMillis)
        DatePickerDialog(
            onDismissRequest = { showBirthDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { birthDateEpochMs = it }
                        showBirthDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBirthDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
