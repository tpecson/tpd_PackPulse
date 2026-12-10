package com.tapocdev.packpulse.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.tapocdev.packpulse.PackPulseApplication
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.ui.components.DogAvatar
import com.tapocdev.packpulse.ui.theme.PackPulseTheme
import com.tapocdev.packpulse.widget.PackPulseWidgetUpdater
import com.tapocdev.packpulse.widget.formatWidgetFatigueLevel
import com.tapocdev.packpulse.widget.formatWidgetTimestamp
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

class CoughQuickLogActivity : ComponentActivity() {

    private var requestedDogIdState by mutableStateOf<Long?>(null)
    private var requestedFatigueState by mutableStateOf(CoughLog.FATIGUE_MILD)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyIntentExtras(intent)

        val app = application as PackPulseApplication

        setContent {
            PackPulseTheme {
                val dogs by app.repository.observeDogs().collectAsStateWithLifecycle(initialValue = emptyList())
                LaunchedEffect(Unit) {
                    app.repository.ensureSeeded()
                }

                val targetDog = remember(dogs, requestedDogIdState) {
                    val requestedId = requestedDogIdState
                    when {
                        dogs.isEmpty() -> null
                        requestedId != null -> dogs.firstOrNull { it.id == requestedId } ?: dogs.first()
                        else -> dogs.first()
                    }
                }

                val recentCoughs by remember(targetDog?.id) {
                    val dogId = targetDog?.id
                    if (dogId != null) {
                        app.repository.observeCoughLogs(dogId)
                    } else {
                        kotlinx.coroutines.flow.flowOf(emptyList())
                    }
                }.collectAsStateWithLifecycle(initialValue = emptyList())

                val scope = rememberCoroutineScope()

                CoughQuickLogScreen(
                    dogs = dogs,
                    selectedDog = targetDog,
                    recentCoughs = recentCoughs.take(3),
                    initialFatigueLevel = requestedFatigueState,
                    onSelectDog = { dog ->
                        requestedDogIdState = dog.id
                        app.selectedDogStore.selectDog(dog.id)
                        scope.launch {
                            PackPulseWidgetUpdater.selectDogAndRefresh(this@CoughQuickLogActivity, dog.id)
                        }
                    },
                    onSave = { dog, timestampMs, fatigueLevel, episodeTag, notes ->
                        scope.launch {
                            app.repository.addCoughLog(
                                CoughLog(
                                    dogId = dog.id,
                                    timestampEpochMs = timestampMs,
                                    fatigueLevel = fatigueLevel,
                                    episodeTag = episodeTag.trim(),
                                    notes = notes.trim()
                                )
                            )
                            val feedback = "Cough (${formatWidgetFatigueLevel(fatigueLevel)}) • ${formatWidgetTimestamp(timestampMs, timestampMs)}"
                            PackPulseWidgetUpdater.selectDogAndRefresh(
                                context = this@CoughQuickLogActivity,
                                dogId = dog.id,
                                feedback = feedback,
                                nowEpochMs = timestampMs
                            )
                            finish()
                        }
                    },
                    onClose = { finish() }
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
        val dogIdExtra = intent?.getLongExtra(EXTRA_DOG_ID, NO_DOG_ID) ?: NO_DOG_ID
        val resolvedDogId = if (dogIdExtra != NO_DOG_ID) dogIdExtra else null
        requestedDogIdState = resolvedDogId
        val initialFatigue = intent?.getStringExtra(EXTRA_INITIAL_FATIGUE)
        if (!initialFatigue.isNullOrBlank()) {
            requestedFatigueState = initialFatigue
        }

        if (resolvedDogId != null) {
            val app = application as PackPulseApplication
            app.selectedDogStore.selectDog(resolvedDogId)
            lifecycleScope.launch {
                PackPulseWidgetUpdater.selectDogAndRefresh(this@CoughQuickLogActivity, resolvedDogId)
            }
        }
    }

    companion object {
        const val EXTRA_DOG_ID = "com.tapocdev.packpulse.extra.DOG_ID"
        const val EXTRA_INITIAL_FATIGUE = "com.tapocdev.packpulse.extra.INITIAL_FATIGUE"
        private const val NO_DOG_ID = -1L

        fun createIntent(
            context: Context,
            dogId: Long,
            initialFatigueLevel: String? = null
        ): Intent {
            return Intent(context, CoughQuickLogActivity::class.java).apply {
                data = Uri.parse("packpulse://cough/$dogId/${initialFatigueLevel ?: "default"}")
                putExtra(EXTRA_DOG_ID, dogId)
                if (!initialFatigueLevel.isNullOrBlank()) {
                    putExtra(EXTRA_INITIAL_FATIGUE, initialFatigueLevel)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CoughQuickLogScreen(
    dogs: List<DogProfile>,
    selectedDog: DogProfile?,
    recentCoughs: List<CoughLog>,
    initialFatigueLevel: String,
    onSelectDog: (DogProfile) -> Unit,
    onSave: (DogProfile, Long, String, String, String) -> Unit,
    onClose: () -> Unit
) {
    var capturedTimestampMs by rememberSaveable(selectedDog?.id) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    var fatigueLevel by rememberSaveable(selectedDog?.id, initialFatigueLevel) {
        mutableStateOf(initialFatigueLevel)
    }
    var episodeTag by rememberSaveable(selectedDog?.id) { mutableStateOf("") }
    var notes by rememberSaveable(selectedDog?.id) { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val fatigueOptions = remember {
        listOf(
            CoughLog.FATIGUE_NONE to "None",
            CoughLog.FATIGUE_MILD to "Mild",
            CoughLog.FATIGUE_MODERATE to "Moderate",
            CoughLog.FATIGUE_SEVERE to "Severe"
        )
    }
    val episodePresets = remember {
        listOf("After walk", "At rest", "Excitement", "Nighttime", "Drinking water", "Lying down")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (selectedDog != null) {
                            "Cough & Fatigue • ${selectedDog.name}"
                        } else {
                            "Cough & Fatigue Logger"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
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
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (selectedDog != null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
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
                            DogAvatar(dog = selectedDog, size = 48.dp, selected = true)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedDog.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = selectedDog.breed,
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

                    if (dogs.size > 1) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dogs.forEach { dog ->
                                FilterChip(
                                    selected = dog.id == selectedDog.id,
                                    onClick = { onSelectDog(dog) },
                                    label = { Text(dog.name) }
                                )
                            }
                        }
                    }

                    Text(
                        text = "Fatigue Level",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        fatigueOptions.forEach { (key, label) ->
                            FilterChip(
                                selected = fatigueLevel == key,
                                onClick = { fatigueLevel = key },
                                leadingIcon = if (fatigueLevel == key) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text(
                        text = "Episode Context",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        episodePresets.forEach { preset ->
                            AssistChip(
                                onClick = { episodeTag = preset },
                                label = { Text(preset) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = episodeTag,
                        onValueChange = { episodeTag = it },
                        label = { Text("Episode Tag (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (duration, dry/wet cough, recovery)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onClose,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            enabled = !isSaving,
                            onClick = {
                                isSaving = true
                                onSave(
                                    selectedDog,
                                    capturedTimestampMs,
                                    fatigueLevel,
                                    episodeTag,
                                    notes
                                )
                            },
                            modifier = Modifier.weight(1.6f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MonitorHeart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Log Cough Now")
                        }
                    }

                    if (recentCoughs.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Recent Episodes • ${selectedDog.name}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recentCoughs.forEach { log ->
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
                                                text = "Fatigue: ${formatWidgetFatigueLevel(log.fatigueLevel)}" +
                                                    if (log.episodeTag.isNotBlank()) " • ${log.episodeTag}" else "",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = formatWidgetTimestamp(log.timestampEpochMs),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (log.notes.isNotBlank()) {
                                            Text(
                                                text = log.notes,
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
                }
            }
        }
    }
}
