# Project Guardrails: PackPulse

## App Identity & Purpose
- **App Name:** PackPulse
- **Package Name:** `com.tapocdev.packpulse`
- **Purpose:** Local-first multi-dog health monitoring and medical record hub designed for a household with 3 dogs, pairing a home-screen interactive widget with an adaptive Android app.

## Target Hardware & OS Compatibility
- **Minimum SDK:** API 33 (Android 13 \u2014 Samsung Galaxy Note20 5G, One UI 5.1 physical test device)
- **Target SDK:** API 36+ / Android 17 readiness (Samsung Galaxy Z Fold 5, One UI 9 final device)
- **Adaptive UI:** Build screens with Jetpack Compose Material 3 adaptive layouts so components scale cleanly from standard bar screens (Note20 5G / Fold 5 cover screen) to wide unfolded inner displays (Fold 5 main screen).

## Tech Stack
- **Language:** Kotlin
- **UI Framework:** Jetpack Compose (Material 3)
- **Home Screen Widget:** Jetpack Glance (`androidx.glance:glance-appwidget`)
- **Local Database:** Room (SQLite) with Kotlin Coroutines & Flow
- **Reminders & Alarms:** `AlarmManager` + `WorkManager` with clear notification channels (must handle Doze mode and permission fallbacks gracefully on One UI 5.1 through One UI 9)
- **Camera & Media:** CameraX saving full-resolution photos to app-scoped storage (`Context.filesDir/growth_photos`)
- **PDF Ingestion & Export:** Android `PdfRenderer` / PDF text extraction for Vet Clinic records (always preserve the original imported PDF alongside editable parsed `MedicalRecord` entries) and `PdfDocument` for vet visit summary exports.

## Core Functional Modules
1. **3-Dog Profiles & Measurements (`DogProfile`, `MeasurementLog`, `MedicationSchedule`):**
   - Stores height, weight, body/growth measurements over time, active prescriptions (e.g., Proin), and dosing schedules.
2. **Proin / Urinary Widget Logger (`BathroomLog`):**
   - One-tap bathroom logging directly from the PackPulse home-screen widget with bathroom type selection (normal urination, frequent/small volume, accident, bowel movement) and automatic timestamp capture.
3. **Coughing & Fatigue Widget Switcher (`CoughLog`):**
   - Selecting the coughing dog in the widget switches context and launches directly into a fast, pre-selected cough timestamp and fatigue/episode logging screen.
4. **Facial Growth Scheduled Photo Log (`GrowthPhotoLog`):**
   - Recurring reminder alarm prompting periodic photos of a facial growth, opening a CameraX capture screen with a semi-transparent ghost overlay of the previous photo for consistent framing and chronological comparison.
5. **Vet Clinic Medical Record Importer (`MedicalRecord`):**
   - Imports Vet Clinic visit summaries/PDFs via `ACTION_OPEN_DOCUMENT`, stores the original file, and extracts visit dates, diagnoses, vaccines, and medications into editable records.

## Build & Verification Rules
- Always verify changes by running `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` before finishing a task.
- Keep widget state updates reactive: any log created from the widget or main app must immediately refresh the Jetpack Glance widget UI.

## Per-Chat Prompt & Response Logging Rule

You MUST log every prompt and response from the current conversation into a dedicated, chat-specific Markdown file inside .agent-archive/chats/.

Strict Rules

1. One File Per Chat: On the very first turn of a new conversation, create a new log file named .antigravity/chats/YYYY-MM-DD_HH-MM-SS_<short-topic-slug>.md (for example: .agent-archive/chats/2026-12-10_11-26-00_auth-refactor.md).
2. Continuous Within the Chat: On every subsequent turn in this same conversation, append to that exact same file. Do not create a new file per turn, and never overwrite or clear previous turns in the chat.
3. Atomic Append: Append new entries strictly to the bottom of the active chat file using a shell append command (cat << 'EOF' >> ...) or file-append tool as the final action of every turn.
4. Exact Format: Append each turn using this template:

[YYYY-MM-DD HH:MM:SS]

Prompt:
[Exact verbatim user prompt]
Response:
[Complete final response]