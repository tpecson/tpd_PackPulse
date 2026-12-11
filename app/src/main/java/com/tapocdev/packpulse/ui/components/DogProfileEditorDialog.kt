package com.tapocdev.packpulse.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem

@Composable
fun DogProfileEditorDialog(
    dog: DogProfile,
    unitSystem: UnitSystem = UnitSystem.METRIC,
    onDismiss: () -> Unit,
    onSave: (DogProfile) -> Unit
) {
    var name by rememberSaveable(dog.id) { mutableStateOf(dog.name) }
    var breed by rememberSaveable(dog.id) { mutableStateOf(dog.breed) }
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
}
