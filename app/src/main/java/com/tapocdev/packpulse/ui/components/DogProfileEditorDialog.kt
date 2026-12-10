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

@Composable
fun DogProfileEditorDialog(
    dog: DogProfile,
    onDismiss: () -> Unit,
    onSave: (DogProfile) -> Unit
) {
    var name by rememberSaveable(dog.id) { mutableStateOf(dog.name) }
    var breed by rememberSaveable(dog.id) { mutableStateOf(dog.breed) }
    var heightText by rememberSaveable(dog.id) {
        mutableStateOf(dog.heightCm?.toString().orEmpty())
    }
    var weightText by rememberSaveable(dog.id) {
        mutableStateOf(dog.weightKg?.toString().orEmpty())
    }
    var notes by rememberSaveable(dog.id) { mutableStateOf(dog.notes) }

    val parsedHeight = heightText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val parsedWeight = weightText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val heightInvalid = heightText.trim().isNotEmpty() && parsedHeight == null
    val weightInvalid = weightText.trim().isNotEmpty() && parsedWeight == null
    val canSave = name.trim().isNotEmpty() && !heightInvalid && !weightInvalid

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
                        label = { Text("Height (cm)") },
                        singleLine = true,
                        isError = heightInvalid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Weight (kg)") },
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
                    onSave(
                        dog.copy(
                            name = name.trim(),
                            breed = breed.trim(),
                            heightCm = parsedHeight,
                            weightKg = parsedWeight,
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
