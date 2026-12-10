package com.tapocdev.packpulse.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.tapocdev.packpulse.PackPulseApplication
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.ui.components.DogAvatar
import com.tapocdev.packpulse.ui.theme.PackPulseTheme
import com.tapocdev.packpulse.widget.PackPulseWidgetUpdater
import com.tapocdev.packpulse.widget.formatNumericalReading
import com.tapocdev.packpulse.widget.formatWidgetTimestamp
import com.tapocdev.packpulse.widget.isValidNumericalInput
import com.tapocdev.packpulse.widget.sanitizeNumericalInput
import java.math.BigDecimal
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

class WidgetNumericalLogActivity : ComponentActivity() {

    private var requestedDogId by mutableLongStateOf(NO_ID)
    private var requestedTrackerId by mutableLongStateOf(NO_ID)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyIntentExtras(intent)

        val app = application as PackPulseApplication

        setContent {
            PackPulseTheme {
                WidgetNumericalLogScreen(
                    dogId = requestedDogId,
                    trackerId = requestedTrackerId,
                    app = app,
                    onDone = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIntentExtras(intent)
    }

    private fun applyIntentExtras(intent: Intent?) {
        requestedDogId = intent?.getLongExtra(EXTRA_DOG_ID, NO_ID) ?: NO_ID
        requestedTrackerId = intent?.getLongExtra(EXTRA_TRACKER_ID, NO_ID) ?: NO_ID
        if (requestedDogId != NO_ID) {
            val app = application as PackPulseApplication
            app.selectedDogStore.selectDog(requestedDogId)
            lifecycleScope.launch {
                PackPulseWidgetUpdater.selectDogAndRefresh(this@WidgetNumericalLogActivity, requestedDogId)
            }
        }
    }

    companion object {
        const val EXTRA_DOG_ID = "com.tapocdev.packpulse.extra.NUMERICAL_DOG_ID"
        const val EXTRA_TRACKER_ID = "com.tapocdev.packpulse.extra.NUMERICAL_TRACKER_ID"
        private const val NO_ID = -1L

        fun createIntent(
            context: Context,
            dogId: Long,
            trackerId: Long
        ): Intent {
            return Intent(context, WidgetNumericalLogActivity::class.java).apply {
                data = "packpulse://numerical/$dogId/$trackerId".toUri()
                putExtra(EXTRA_DOG_ID, dogId)
                putExtra(EXTRA_TRACKER_ID, trackerId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WidgetNumericalLogScreen(
    dogId: Long,
    trackerId: Long,
    app: PackPulseApplication,
    onDone: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    var dog by remember { mutableStateOf<DogProfile?>(null) }
    var tracker by remember { mutableStateOf<HealthTracker?>(null) }
    var isLoadingContext by remember { mutableStateOf(true) }

    var valueText by rememberSaveable(dogId, trackerId) { mutableStateOf("") }
    var notes by rememberSaveable(dogId, trackerId) { mutableStateOf("") }
    var capturedTimestampMs by rememberSaveable(dogId, trackerId) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(dogId, trackerId) {
        isLoadingContext = true
        app.repository.ensureSeeded()
        dog = if (dogId > 0L) app.repository.getDogById(dogId) else null
        tracker = if (trackerId > 0L) app.repository.getTrackerById(trackerId) else null
        isLoadingContext = false
    }

    val recentEntries by remember(tracker?.id) {
        val id = tracker?.id
        if (id != null) {
            app.repository.observeCustomTrackerEntriesForTracker(id)
        } else {
            flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val latestEntry = recentEntries.firstOrNull()
    val canSave = !isSaving && dog != null && tracker != null && isValidNumericalInput(valueText)

    LaunchedEffect(isLoadingContext, tracker) {
        if (!isLoadingContext && tracker != null) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    fun submitValue() {
        val currentDog = dog ?: return
        val currentTracker = tracker ?: return
        val cleaned = valueText.trim()
        if (!isValidNumericalInput(cleaned) || isSaving) return
        isSaving = true
        scope.launch {
            app.repository.addCustomTrackerEntry(
                CustomTrackerEntry(
                    trackerId = currentTracker.id,
                    dogId = currentDog.id,
                    timestampEpochMs = capturedTimestampMs,
                    valueText = cleaned,
                    unit = currentTracker.unit,
                    notes = notes.trim()
                )
            )
            val reading = formatNumericalReading(cleaned, currentTracker.unit)
            PackPulseWidgetUpdater.selectDogAndRefresh(
                context = app,
                dogId = currentDog.id,
                feedback = "${currentTracker.name}: $reading",
                nowEpochMs = capturedTimestampMs
            )
            onDone()
        }
    }

    fun adjustNumericValue(delta: Double) {
        val base = valueText.trim().toDoubleOrNull()
            ?: latestEntry?.valueText?.trim()?.toDoubleOrNull()
            ?: 0.0
        val updated = BigDecimal.valueOf(base)
            .add(BigDecimal.valueOf(delta))
            .stripTrailingZeros()
            .toPlainString()
        valueText = updated
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val trackerName = tracker?.name ?: "Numerical Log"
                    Text(
                        text = if (dog != null) "$trackerName • ${dog!!.name}" else trackerName,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isLoadingContext) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (dog != null && tracker != null) {
                    val currentDog = dog!!
                    val currentTracker = tracker!!

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DogAvatar(dog = currentDog, size = 46.dp, selected = true)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentTracker.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val subtitle = buildString {
                                    append(currentDog.name)
                                    if (currentTracker.referenceRange.isNotBlank()) {
                                        append(" • Ref: ${currentTracker.referenceRange}")
                                    }
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccessTime,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = DateFormat.getTimeInstance(DateFormat.SHORT)
                                            .format(Date(capturedTimestampMs)),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Captured: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(capturedTimestampMs))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { capturedTimestampMs = System.currentTimeMillis() }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Now")
                        }
                    }

                    // Primary Numerical Input Box with quick steppers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = { adjustNumericValue(-1.0) }) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Decrease value by 1"
                            )
                        }
                        OutlinedTextField(
                            value = valueText,
                            onValueChange = { raw ->
                                valueText = sanitizeNumericalInput(raw)
                            },
                            label = {
                                val unitLabel = if (currentTracker.unit.isNotBlank()) {
                                    " (${currentTracker.unit})"
                                } else {
                                    ""
                                }
                                Text("${currentTracker.name}$unitLabel *")
                            },
                            placeholder = {
                                Text(latestEntry?.valueText?.takeIf { it.isNotBlank() } ?: "0.0")
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Pin,
                                    contentDescription = null
                                )
                            },
                            suffix = if (currentTracker.unit.isNotBlank()) {
                                { Text(currentTracker.unit) }
                            } else {
                                null
                            },
                            singleLine = true,
                            isError = valueText.isNotEmpty() && !isValidNumericalInput(valueText),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { submitValue() }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                        )
                        IconButton(onClick = { adjustNumericValue(1.0) }) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Increase value by 1"
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (latestEntry != null && isValidNumericalInput(latestEntry.valueText)) {
                            val formattedLast = formatNumericalReading(latestEntry.valueText, currentTracker.unit)
                            AssistChip(
                                onClick = { valueText = latestEntry.valueText.trim() },
                                label = { Text("Last: $formattedLast") }
                            )
                        }
                        AssistChip(
                            onClick = { adjustNumericValue(-0.5) },
                            label = { Text("-0.5") }
                        )
                        AssistChip(
                            onClick = { adjustNumericValue(0.5) },
                            label = { Text("+0.5") }
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDone,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            enabled = canSave,
                            onClick = { submitValue() },
                            modifier = Modifier.weight(1.6f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Reading")
                        }
                    }

                    if (recentEntries.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Recent Readings • ${currentTracker.name}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recentEntries.take(3).forEach { entry ->
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = formatNumericalReading(entry.valueText, entry.unit.ifBlank { currentTracker.unit }),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = formatWidgetTimestamp(entry.timestampEpochMs),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (entry.notes.isNotBlank()) {
                                            Text(
                                                text = entry.notes,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                } else {
                    Text(
                        text = "Tracker not found. Open PackPulse to manage trackers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onDone) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
