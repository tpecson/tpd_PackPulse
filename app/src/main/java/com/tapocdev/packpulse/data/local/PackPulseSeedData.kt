package com.tapocdev.packpulse.data.local

import androidx.room.withTransaction
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.local.entity.MedicationAiSummary
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule

object PackPulseSeedData {
    val initialDogs: List<DogProfile> = listOf(
        DogProfile(
            name = "Bella",
            breed = "Labrador Mix",
            heightCm = 54.0,
            weightKg = 24.5,
            notes = "Focus: Urinary & Proin tracking. Log urination volume, frequency, and any accidents.",
            avatarPreset = DogProfile.AVATAR_PAW
        ),
        DogProfile(
            name = "Max",
            breed = "Beagle Mix",
            heightCm = 38.0,
            weightKg = 13.2,
            notes = "Focus: Intermittent coughing & fatigue tracking. Record episode tags and post-activity fatigue.",
            avatarPreset = DogProfile.AVATAR_HEART
        ),
        DogProfile(
            name = "Luna",
            breed = "Golden Retriever Mix",
            heightCm = 56.0,
            weightKg = 27.0,
            notes = "Focus: Facial growth scheduled photo log & measurement tracking.",
            avatarPreset = DogProfile.AVATAR_STAR
        )
    )

    fun exampleMedicationSummaries(timestampEpochMs: Long = System.currentTimeMillis()): List<MedicationAiSummary> = listOf(
        MedicationAiSummary(
            medicationKey = MedicationAiSummary.normalizeKey("Proin"),
            displayName = "Proin (Phenylpropanolamine)",
            shortSummary = "Proin (phenylpropanolamine) is an FDA-approved prescription medicine used to control urinary incontinence (urine leaking) in dogs, especially spayed females. It works by tightening the muscle at the opening of the bladder so your dog can hold urine better, especially while sleeping or resting. Vets usually rule out a urinary tract infection first, because Proin does not treat infections or nerve problems. Give it exactly as prescribed, provide plenty of fresh water, and store the flavored tablets safely out of reach. Contact your vet if you notice restlessness, vomiting, poor appetite, or sudden weakness.",
            detailedSummary = """
                What It Is & How It Works
                Proin (phenylpropanolamine hydrochloride, or PPA) is an FDA-approved veterinary prescription medicine in the sympathomimetic amine class. It stimulates receptors in the urethral sphincter to tighten muscle tone, helping prevent involuntary urine leakage caused by urethral sphincter hypotonus (also called USMI).

                Veterinary Uses & Limitations
                • Primary FDA-approved use: Managing urinary incontinence in dogs, most commonly spayed female dogs that leak urine while resting or sleeping.
                • Limitations: Proin does not fix incontinence caused by nerve disorders or anatomical birth defects. Veterinarians typically check for a urinary tract infection (UTI) before prescribing it, since Proin can mask UTI symptoms.

                Formulations & Administration
                • Proin Chewable Tablets (Immediate-Release): Scored liver-flavored 25 mg, 50 mg, and 75 mg tablets typically given twice daily as directed.
                • Proin ER (Extended-Release): 18 mg, 38 mg, 74 mg, and 145 mg tablets given once daily with food; do not split or crush ER tablets, and do not interchange immediate-release and extended-release forms.
                • Safety tips: Always offer plenty of fresh water, and store bottles securely because dogs may chew through containers to eat the flavored tablets.

                Side Effects & Precautions
                • Common side effects: Restlessness, irritability, panting, increased thirst, vomiting, diarrhea, or decreased appetite.
                • Serious warning signs (call a vet right away): Seizures, tremors, collapse, sudden weakness, confusion, difficulty urinating, or blood in the urine.
                • Precautions: Proin can raise blood pressure. Use with close veterinary supervision in dogs with hypertension, heart, kidney, or liver disease, diabetes, or glaucoma, and inform your vet before anesthesia or when combining with MAOIs or tricyclic antidepressants.
            """.trimIndent(),
            sourcesJson = MedicationAiSummary.encodeSources(
                listOf("FDA / DailyMed (NIH)", "VCA Animal Hospitals", "PetMD", "PRN Pharmacal Proin ER")
            ),
            updatedAtEpochMs = timestampEpochMs
        ),
        MedicationAiSummary(
            medicationKey = MedicationAiSummary.normalizeKey("Simparica Trio"),
            displayName = "Simparica Trio",
            shortSummary = "Simparica Trio is an FDA-approved monthly chewable tablet for dogs and puppies at least 8 weeks old and 2.8 pounds. It combines three medicines in one dose to protect against multiple parasites: moxidectin prevents heartworm disease, sarolaner kills adult fleas and six types of ticks (helping prevent Lyme disease and flea tapeworms), and pyrantel treats roundworms and hookworms. Dogs should be tested for existing heartworms before starting. Most dogs tolerate it well, though mild vomiting, diarrhea, or tiredness can happen. Use caution in dogs with seizure history, and never give it to cats.",
            detailedSummary = """
                What It Is & Active Ingredients
                Simparica Trio is an FDA-approved, prescription-only, liver-flavored monthly chewable tablet for dogs and puppies 8 weeks and older weighing at least 2.8 pounds. Each dose combines three targeted medicines:
                • Sarolaner (an isoxazoline) — kills adult fleas and ticks.
                • Moxidectin (a macrocyclic lactone) — prevents heartworm disease.
                • Pyrantel pamoate — treats and controls intestinal roundworms and hookworms.

                FDA-Approved Veterinary Uses
                • Heartworm Prevention: Prevents heartworm disease (Dirofilaria immitis) by stopping immature larvae from developing into adults. It does not treat existing adult heartworms, so dogs should be tested before starting.
                • Fleas & Flea Tapeworms: Starts killing adult fleas within 4 hours to treat and prevent infestations and helps prevent flea tapeworm (Dipylidium caninum) infections by killing vector fleas (does not treat existing tapeworms).
                • Ticks & Lyme Disease: Controls six tick species for one full month—black-legged/deer tick (FDA-indicated to help prevent Lyme disease), Lone Star, Gulf Coast, American dog, brown dog, and Asian longhorned ticks.
                • Intestinal Worms: Treats and controls roundworms and hookworms (does not cover whipworms).

                Administration
                • Give one weight-matched chewable orally once every month, with or without food.
                • Watch briefly to confirm the full tablet is eaten; if a dose is missed, give it as soon as possible and resume a monthly schedule.

                Side Effects & Precautions
                • Common mild side effects: Vomiting, diarrhea, lethargy, reduced appetite, increased urination or thirst, or mild hyperactivity.
                • Neurologic warning (isoxazoline class): Rare cases of muscle tremors, uncoordinated walking (ataxia), or seizures have been reported, even in dogs without a prior seizure history. Use cautiously in dogs with seizure or neurologic disorders.
                • Important safety notes: For dogs only—never give to cats. Safe use has not been evaluated in breeding, pregnant, or nursing dogs.
            """.trimIndent(),
            sourcesJson = MedicationAiSummary.encodeSources(
                listOf("U.S. FDA", "NIH DailyMed", "VCA Animal Hospitals", "Zoetis Simparica Trio")
            ),
            updatedAtEpochMs = timestampEpochMs
        )
    )

    suspend fun seedDefaultMedicationSummaries(database: PackPulseDatabase) {
        database.medicationAiSummaryDao().insertAllIgnore(exampleMedicationSummaries())
    }

    suspend fun seedIfEmpty(database: PackPulseDatabase): Boolean {
        return database.withTransaction {
            seedDefaultMedicationSummaries(database)
            val dogDao = database.dogProfileDao()
            if (dogDao.count() > 0) {
                return@withTransaction false
            }

            val now = System.currentTimeMillis()
            val oneDayMs = 86_400_000L
            val insertedIds = dogDao.insertAll(initialDogs)
            val bellaId = insertedIds.getOrNull(0)
            val maxId = insertedIds.getOrNull(1)
            val lunaId = insertedIds.getOrNull(2)

            val trackers = mutableListOf<HealthTracker>()
            if (bellaId != null) {
                database.medicationScheduleDao().insert(
                    MedicationSchedule(
                        dogId = bellaId,
                        medicationName = "Proin (Phenylpropanolamine)",
                        dosage = "25 mg chewable",
                        timesPerDay = 2,
                        scheduleNotes = "Give with morning and evening meals for urinary support.",
                        active = true
                    )
                )
                database.measurementLogDao().insert(
                    MeasurementLog(
                        dogId = bellaId,
                        timestampEpochMs = now - oneDayMs * 3,
                        weightKg = 24.5,
                        heightCm = 54.0,
                        measurementLabel = "Waist circumference",
                        measurementValue = "58 cm",
                        notes = "Baseline check at Vet Clinic wellness visit."
                    )
                )
                database.bathroomLogDao().insert(
                    BathroomLog(
                        dogId = bellaId,
                        timestampEpochMs = now - 1_800_000L,
                        bathroomType = BathroomLog.TYPE_NORMAL_URINATION,
                        notes = "Good volume after morning Proin dose."
                    )
                )
                database.medicalRecordDao().insert(
                    MedicalRecord(
                        dogId = bellaId,
                        sourceType = MedicalRecord.SOURCE_VET_CLINIC_PDF,
                        visitDateEpochMs = now - oneDayMs * 14,
                        title = "Vet Clinic Urinary Follow-Up",
                        summary = "Urinalysis clear. Continue Proin 25 mg twice daily and track bathroom intervals.",
                        medicationsText = "Proin 25 mg chewable BID",
                        sourceUriOrPath = ""
                    )
                )
                trackers += HealthTracker(
                    dogId = bellaId,
                    name = "Urination Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_URINATION,
                    notes = "Track Proin efficacy, frequency, and accidents.",
                    active = true,
                    createdAtEpochMs = now
                )
                trackers += HealthTracker(
                    dogId = bellaId,
                    name = "Cough Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_COUGH,
                    notes = "Optional respiratory symptom tracking.",
                    active = false,
                    createdAtEpochMs = now + 1
                )
            }

            if (maxId != null) {
                database.measurementLogDao().insert(
                    MeasurementLog(
                        dogId = maxId,
                        timestampEpochMs = now - oneDayMs * 2,
                        weightKg = 13.2,
                        heightCm = 38.0,
                        measurementLabel = "Resting respiratory rate",
                        measurementValue = "22 breaths/min",
                        notes = "Measured while sleeping calmly."
                    )
                )
                database.coughLogDao().insert(
                    CoughLog(
                        dogId = maxId,
                        timestampEpochMs = now - 2_700_000L,
                        fatigueLevel = CoughLog.FATIGUE_MILD,
                        episodeTag = "After walk",
                        notes = "Brief dry cough after brisk yard play; settled in 2 minutes."
                    )
                )
                trackers += HealthTracker(
                    dogId = maxId,
                    name = "Cough Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_COUGH,
                    notes = "Log intermittent cough episodes and post-episode fatigue.",
                    active = true,
                    createdAtEpochMs = now + 2
                )
                trackers += HealthTracker(
                    dogId = maxId,
                    name = "Urination Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_URINATION,
                    notes = "Optional bathroom tracking.",
                    active = false,
                    createdAtEpochMs = now + 3
                )
            }

            if (lunaId != null) {
                database.measurementLogDao().insert(
                    MeasurementLog(
                        dogId = lunaId,
                        timestampEpochMs = now - oneDayMs * 5,
                        weightKg = 27.0,
                        heightCm = 56.0,
                        measurementLabel = "Facial growth diameter",
                        measurementValue = "7.5 mm",
                        notes = "Baseline measurement beside right muzzle; no redness."
                    )
                )
                trackers += HealthTracker(
                    dogId = lunaId,
                    name = "Facial Growth Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_IMAGE_MEDIA,
                    builtInKey = HealthTracker.BUILTIN_FACIAL_GROWTH,
                    notes = "Scheduled photo/video log to compare facial growth over time.",
                    active = true,
                    createdAtEpochMs = now + 4
                )
                trackers += HealthTracker(
                    dogId = lunaId,
                    name = "Urination Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_URINATION,
                    notes = "Optional bathroom tracking.",
                    active = false,
                    createdAtEpochMs = now + 5
                )
                trackers += HealthTracker(
                    dogId = lunaId,
                    name = "Cough Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_COUGH,
                    notes = "Optional respiratory symptom tracking.",
                    active = false,
                    createdAtEpochMs = now + 6
                )
            }

            if (trackers.isNotEmpty()) {
                database.healthTrackerDao().insertAll(trackers)
            }
            true
        }
    }
}
