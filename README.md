# PackPulse

**PackPulse** is a local-first multi-dog health monitoring and medical record hub for Android, designed for households caring for multiple dogs. It pairs an interactive Jetpack Glance home-screen widget with an adaptive Jetpack Compose Material 3 app that scales cleanly from standard bar phones to unfolded foldable displays.

> **Important Notice:** PackPulse is an organizational health log only and does **not** provide veterinary or medical advice. Always consult a licensed veterinarian for diagnoses, treatment plans, and medication dosing decisions.

---

## Key Features

- **Multi-Dog Profiles & Measurements**
  - Track dog profiles, avatars, weights, heights, body/clothing/paw fit measurements, and longitudinal measurement trend charts (Metric and Imperial unit systems).
  - Manage active prescriptions (e.g., Proin), dosing schedules, daily dose logging/undo, and optional AI prescription label transcription.
- **Interactive Home-Screen Widget (Jetpack Glance)**
  - One-tap bathroom/urinary logging (normal urination, frequent/small volume, accident, bowel movement) with automatic timestamps and reactive widget updates.
  - Fast dog switching on the widget to jump directly into cough & fatigue logging, numerical trackers, or camera capture.
- **Coughing & Fatigue Episode Tracking**
  - Rapid episode timestamping with fatigue severity levels, contextual tags, and notes.
- **Scheduled Facial Growth Photo Log (CameraX)**
  - Periodic reminders (`AlarmManager` + `WorkManager` with Doze/exact-alarm fallbacks) that launch a CameraX capture screen featuring a semi-transparent ghost overlay of the previous photo for consistent framing and side-by-side chronological comparison.
- **Vet Clinic Medical Record Importer & Vet Summary Export**
  - Import Vet Clinic PDFs, text exports, and X-ray/radiograph images via Android Storage Access Framework (`ACTION_OPEN_DOCUMENT`).
  - Always preserves the original imported file in app-scoped storage alongside editable parsed fields (visit dates, diagnoses, vaccines, medications, lab values, and X-ray timelines).
  - Generate shareable multi-section Vet Visit Summary PDFs (`PdfDocument`) directly from the app.
- **Local-First Privacy**
  - All records, SQLite database entries, growth photos, and imported clinic PDFs stay on your device unless you explicitly share a summary PDF or configure an optional Gemini API key for document/prescription parsing.

---

## Target Hardware & Compatibility

- **Package Name:** `com.tapocdev.packpulse`
- **Minimum SDK:** API 33 (Android 13 — verified for Samsung Galaxy Note20 5G / One UI 5.1)
- **Target / Compile SDK:** API 37 (Android 17 readiness — adaptive layouts for Samsung Galaxy Z Fold 5 cover and unfolded inner displays)

---

## Tech Stack

| Area | Technology |
| :--- | :--- |
| Language | Kotlin (`2.2.10`) |
| UI Framework | Jetpack Compose + Material 3 Adaptive (`NavigationSuiteScaffold`) |
| Home Screen Widget | Jetpack Glance (`androidx.glance:glance-appwidget`) |
| Local Persistence | Room (SQLite) with Coroutines & Flow, SharedPreferences / DataStore |
| Background & Alarms | `AlarmManager` + `WorkManager` |
| Camera & Media | CameraX + ExifInterface (`Context.filesDir/growth_photos`, `medical_records`) |
| PDF Import / Export | Android `PdfRenderer`, local PDF/text extraction, `PdfDocument` |
| Open-Source Notices | `com.google.android.gms:oss-licenses-plugin` |

---

## Building & Testing

### Prerequisites
- Android Studio (with JDK 17+)
- Android SDK Platform 37 (Compile/Target SDK) and Build Tools

### Optional AI Parsing Key
To enable optional Gemini-powered medical record or prescription label parsing, add your API key in `local.properties` (never committed to git) or configure it in-app:

```properties
GEMINI_API_KEY=your_api_key_here
```

PackPulse works fully offline without an API key.

### Gradle Commands

Run all JVM/Robolectric unit tests:
```bash
./gradlew testDebugUnitTest
```

Build the debug APK:
```bash
./gradlew assembleDebug
```

Regenerate release Open-Source License notices:
```bash
./gradlew :app:releaseOssLicensesTask
```

---

## Project Structure

```text
app/src/main/java/com/tapocdev/packpulse/
├── data/
│   ├── ai/           # Optional Gemini parsers & medication summary service
│   ├── local/        # Room database, migrations, DAOs, entities, seed data
│   ├── medical/      # Vet Clinic PDF/text extraction, parser, importer, Vet Summary PDF export
│   ├── repository/   # Reactive Room repository + widget sync hooks
│   ├── settings/     # Unit system, trackers, legal/about texts & preferences store
│   └── storage/      # App-scoped photo, medical PDF, and X-ray file storage
├── reminders/        # AlarmManager & WorkManager growth/medication reminders
├── ui/
│   ├── components/   # Reusable adaptive cards, charts, timelines, dialogs
│   ├── screens/      # Today, History, Profiles, Camera capture screens
│   ├── sheets/       # Settings (incl. About/Legal), Quick Entry, Import & Export sheets
│   ├── theme/        # Material 3 theming
│   └── viewmodel/    # StateFlow ViewModels
└── widget/           # Jetpack Glance interactive home-screen widget
```

---

## License & Disclaimer

PackPulse is licensed under the **Apache License, Version 2.0** for free, personal, and non-commercial use. See the [LICENSE](LICENSE) file for the full Apache 2.0 license text and complete third-party Open-Source Notices.

PackPulse is provided **"AS IS"** without warranty of any kind. Users are solely responsible for maintaining backups of their local data and for all veterinary care, clinical decisions, and medication dosing.

## About

During Thanksgiving break, 2026, we lost our beloved 13 year old yorkie to lung cancer. One day, he was still angry at the mailman, exploring the back yard and head bumping us in the morning to wake up and take him outside. Then he developed a strangled cough and 9 days later we let him go after seeing him struggle to breath. The Vet and AI said there was nothing we could do or see to have changed the outcome. That may be the case. But I also realized, we had no way to correlate anything. The day he developed the cough, we took him to the vet and explained the symptoms. The vet made the assumption - due to breed and size only - that it was developing collapsed trachea. A dog can live a long life with a collapsed trachea. For 4 days, we had implemented measures and used massage techniques to alleviate a collapsed trachea. Nothing was working, and he wouldn't sleep so I spent Thanksgiving night researching all the symptoms. Although the collapsed trachea diagnosis did come up, after adding every possible symptoms I could see, AI suggested fluid in lungs. The biggest issue we had was communicating with the vet what the symptoms were - what we were seeing - against their assumptions and opinions. Frankly, there was nothing that we could do for our yorkie. We proceeded with a lung tap to allow him to breath, with the hope that it would help. The vet surgeon who had performed the procedure saw blood in the lungs. The fluid buildup rapidly returned after 3 days, and on the 4th, the dreaded coughing started again indicating the fluid had completely filled his lungs was leaking into his throat.

So I had a crisis of conscience. Was there something else we could have seen in his records, or against his symptoms, to have been alerted earlier? When our yorkie started coughing - his lungs were full. That meant the issue was from earlier and assumptions were made to rationalize or ignore symptoms and maybe lab results (a cough developing, lethargy, etc.). To be honest, I'm not sure even an app like this would have helped - but I hope it does, or it helps provide methods of communication between the vet and the symptoms presented. Dogs can't speak. Dogs can't inform us of their pain and suffering unless we can see it. If AI can help me see my dog better, then that is AI for good. Here's to Jitsu, our little yorkie terrorizer. In loving memory. 
