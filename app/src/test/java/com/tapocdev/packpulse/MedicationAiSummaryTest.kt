package com.tapocdev.packpulse

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.ai.AiApiConfigStore
import com.tapocdev.packpulse.data.ai.GeminiMedicationSummaryWebGenerator
import com.tapocdev.packpulse.data.ai.GeneratedMedicationSummary
import com.tapocdev.packpulse.data.ai.MedicationAiSummaryRepositoryService
import com.tapocdev.packpulse.data.ai.MedicationAiSummaryResult
import com.tapocdev.packpulse.data.ai.MedicationSummaryWebGenerator
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.MedicationAiSummary
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MedicationAiSummaryTest {

    private lateinit var context: Context
    private lateinit var database: PackPulseDatabase
    private lateinit var repository: PackPulseRepository
    private lateinit var configStore: AiApiConfigStore

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, PackPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PackPulseRepository(database)
        configStore = AiApiConfigStore(context)
        configStore.saveApiKey("")
    }

    @After
    fun tearDown() {
        configStore.saveApiKey("")
        database.close()
    }

    @Test
    fun seededExampleSummaries_existForProinAndSimparicaTrioAndAreUnder100Words() = runTest {
        repository.ensureSeeded()

        val proinByBrand = repository.getMedicationAiSummary("Proin")
        val proinWithGeneric = repository.getMedicationAiSummary("Proin (Phenylpropanolamine)")
        val proinWithStrength = repository.getMedicationAiSummary("Proin 25 mg")
        val simparica = repository.getMedicationAiSummary("Simparica Trio")

        assertNotNull(proinByBrand)
        assertEquals(proinByBrand, proinWithGeneric)
        assertEquals(proinByBrand, proinWithStrength)
        assertNotNull(simparica)

        assertTrue(proinByBrand!!.shortSummaryWordCount() in 1..99)
        assertTrue(simparica!!.shortSummaryWordCount() in 1..99)
        assertTrue(proinByBrand.detailedSummary.length > proinByBrand.shortSummary.length)
        assertTrue(simparica.detailedSummary.length > simparica.shortSummary.length)
        assertTrue(proinByBrand.shortSummary.contains("bladder", ignoreCase = true))
        assertTrue(simparica.shortSummary.contains("heartworm", ignoreCase = true))
        assertTrue(proinByBrand.sources().isNotEmpty())
        assertTrue(simparica.sources().isNotEmpty())
    }

    @Test
    fun service_checksDatabaseFirstBeforeWebSearchAndCachesNewSummaries() = runTest {
        configStore.saveApiKey("test-gemini-key")

        var webCallCount = 0
        val fakeWebGenerator = object : MedicationSummaryWebGenerator {
            override suspend fun generateFromWebSearch(
                medicationName: String,
                dosage: String
            ): Result<GeneratedMedicationSummary> {
                webCallCount += 1
                return Result.success(
                    GeneratedMedicationSummary(
                        shortSummary = "Carprofen is an anti-inflammatory pain reliever for dogs used to ease arthritis stiffness and soreness after surgery.",
                        detailedSummary = "Active Ingredient: Carprofen (canine NSAID).\n\nUses in Dogs: Reduces joint pain, swelling, and post-surgical discomfort.\n\nPrecautions: Give with food if stomach upset occurs and check liver and kidney labs as recommended by your vet.",
                        sources = listOf("VCA Animal Hospitals (vcahospitals.com)")
                    )
                )
            }
        }

        val service = MedicationAiSummaryRepositoryService(
            repository = repository,
            configStore = configStore,
            webGenerator = fakeWebGenerator
        )

        // 1. Seeded Proin & Simparica Trio hit Room DB directly without triggering web search
        val proinResult = service.getOrGenerateSummary("Proin (Phenylpropanolamine)")
        assertTrue(proinResult is MedicationAiSummaryResult.Success)
        val proinSuccess = proinResult as MedicationAiSummaryResult.Success
        assertTrue(proinSuccess.fromCache)
        assertEquals(0, webCallCount)

        val simparicaResult = service.getOrGenerateSummary("Simparica Trio")
        assertTrue(simparicaResult is MedicationAiSummaryResult.Success)
        assertTrue((simparicaResult as MedicationAiSummaryResult.Success).fromCache)
        assertEquals(0, webCallCount)

        // 2. Unseen medication misses DB -> runs web search and stores result in Room
        val firstCarprofen = service.getOrGenerateSummary("Carprofen", dosage = "75 mg")
        assertTrue(firstCarprofen is MedicationAiSummaryResult.Success)
        val created = firstCarprofen as MedicationAiSummaryResult.Success
        assertFalse(created.fromCache)
        assertEquals(1, webCallCount)
        assertTrue(created.summary.shortSummaryWordCount() < 100)
        assertTrue(created.summary.detailedSummary.contains("NSAID"))

        // 3. Second lookup for Carprofen now hits Room DB without calling web search again
        val secondCarprofen = service.getOrGenerateSummary("Carprofen 75 mg")
        assertTrue(secondCarprofen is MedicationAiSummaryResult.Success)
        assertTrue((secondCarprofen as MedicationAiSummaryResult.Success).fromCache)
        assertEquals(1, webCallCount)
    }

    @Test
    fun refreshSummary_callsWebSearchAndReplacesStoredDatabaseEntry() = runTest {
        configStore.saveApiKey("test-gemini-key")

        var webCallCount = 0
        val fakeWebGenerator = object : MedicationSummaryWebGenerator {
            override suspend fun generateFromWebSearch(
                medicationName: String,
                dosage: String
            ): Result<GeneratedMedicationSummary> {
                webCallCount += 1
                return Result.success(
                    GeneratedMedicationSummary(
                        shortSummary = "Refreshed web summary for Proin explaining how it tightens the bladder muscle to stop leaks in dogs.",
                        detailedSummary = "Refreshed detailed summary for Proin from web search with updated veterinary precautions.",
                        sources = listOf("FDA CVM (fda.gov)")
                    )
                )
            }
        }

        val service = MedicationAiSummaryRepositoryService(
            repository = repository,
            configStore = configStore,
            webGenerator = fakeWebGenerator
        )

        // Confirm initial Proin comes from seeded DB
        val initial = service.getOrGenerateSummary("Proin") as MedicationAiSummaryResult.Success
        assertTrue(initial.fromCache)
        assertEquals(0, webCallCount)

        // Trigger Refresh Summary (forceRefresh = true)
        val refreshed = service.getOrGenerateSummary(
            medicationName = "Proin",
            forceRefresh = true,
            nowEpochMs = 1_800_000_000_000L
        ) as MedicationAiSummaryResult.Success
        assertFalse(refreshed.fromCache)
        assertEquals(1, webCallCount)
        assertTrue(refreshed.summary.shortSummary.startsWith("Refreshed web summary for Proin"))
        assertEquals(1_800_000_000_000L, refreshed.summary.updatedAtEpochMs)

        // Next DB lookup returns the newly replaced entry without hitting web search
        val afterRefresh = service.getOrGenerateSummary("Proin") as MedicationAiSummaryResult.Success
        assertTrue(afterRefresh.fromCache)
        assertEquals(1, webCallCount)
        assertEquals(refreshed.summary.shortSummary, afterRefresh.summary.shortSummary)
        assertEquals(refreshed.summary.detailedSummary, afterRefresh.summary.detailedSummary)
    }

    @Test
    fun service_returnsMissingApiKeyWhenNoKeyIsConfigured() = runTest {
        // Only run strict MissingApiKey check if BuildConfig fallback key is empty
        if (configStore.hasApiKey()) return@runTest

        var webCallCount = 0
        val service = MedicationAiSummaryRepositoryService(
            repository = repository,
            configStore = configStore,
            webGenerator = object : MedicationSummaryWebGenerator {
                override suspend fun generateFromWebSearch(
                    medicationName: String,
                    dosage: String
                ): Result<GeneratedMedicationSummary> {
                    webCallCount += 1
                    return Result.failure(IllegalStateException("Should not be called"))
                }
            }
        )

        val result = service.getOrGenerateSummary("Proin")
        assertEquals(MedicationAiSummaryResult.MissingApiKey, result)
        assertEquals(0, webCallCount)
    }

    @Test
    fun geminiWebGenerator_includesGoogleSearchToolAndParsesShortDetailedAndSources() {
        val generator = GeminiMedicationSummaryWebGenerator(configStore)
        val requestJson = generator.buildRequestJson("Simparica Trio", "1 chewable")
        assertTrue(requestJson.contains("\"google_search\""))
        assertTrue(requestJson.contains("Simparica Trio"))

        val oversizedShort = (1..120).joinToString(" ") { "word$it" }
        val responseJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "```json\n{\"shortSummary\":\"$oversizedShort\",\"detailedSummary\":\"Complete detailed veterinary overview for dog owners.\"}\n```"
                      }
                    ]
                  },
                  "groundingMetadata": {
                    "groundingChunks": [
                      {
                        "web": {
                          "title": "FDA CVM",
                          "uri": "https://www.fda.gov/animal-veterinary"
                        }
                      },
                      {
                        "web": {
                          "title": "VCA Animal Hospitals",
                          "uri": "https://vcahospitals.com"
                        }
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiMedicationSummaryWebGenerator.parseSummaryResponseJson(responseJson)
        assertNotNull(parsed)
        assertTrue(MedicationAiSummary.countWords(parsed!!.shortSummary) < 100)
        assertEquals("Complete detailed veterinary overview for dog owners.", parsed.detailedSummary)
        assertEquals(
            listOf(
                "FDA CVM (https://www.fda.gov/animal-veterinary)",
                "VCA Animal Hospitals (https://vcahospitals.com)"
            ),
            parsed.sources
        )

        // Fallback parsing when model outputs plain section headings instead of JSON
        val headingResponseJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "SHORT SUMMARY: Apoquel helps calm itchy allergic skin in dogs quickly.\n\nDETAILED SUMMARY: Apoquel (oclacitinib) blocks itch and inflammation signals linked to allergic dermatitis in dogs."
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsedFallback = GeminiMedicationSummaryWebGenerator.parseSummaryResponseJson(headingResponseJson)
        assertNotNull(parsedFallback)
        assertTrue(parsedFallback!!.shortSummary.contains("itchy allergic skin"))
        assertTrue(parsedFallback.detailedSummary.contains("oclacitinib"))
    }

    @Test
    fun migration8To9_createsMedicationAiSummariesTable() {
        val dbName = "migration_8_9_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(8) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL("CREATE TABLE IF NOT EXISTS `dummy` (`id` INTEGER PRIMARY KEY NOT NULL)")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )

        val db = helper.writableDatabase
        PackPulseDatabase.MIGRATION_8_9.migrate(db)

        db.execSQL(
            """
            INSERT INTO `medication_ai_summaries`
            (`medicationKey`, `displayName`, `shortSummary`, `detailedSummary`, `sourcesJson`, `updatedAtEpochMs`)
            VALUES ('proin', 'Proin', 'Short bladder control summary.', 'Detailed bladder control summary.', '["FDA"]', 1770000000000)
            """.trimIndent()
        )

        db.query("SELECT displayName, shortSummary, detailedSummary, sourcesJson FROM medication_ai_summaries WHERE medicationKey = 'proin'")
            .use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Proin", cursor.getString(0))
                assertEquals("Short bladder control summary.", cursor.getString(1))
                assertEquals("Detailed bladder control summary.", cursor.getString(2))
                assertEquals("[\"FDA\"]", cursor.getString(3))
            }

        helper.close()
        context.deleteDatabase(dbName)
    }
}
