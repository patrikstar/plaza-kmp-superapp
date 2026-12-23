package io.github.patrikstar.plaza.feature.settings.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.datastore.ProtoBufSerializer
import io.github.patrikstar.plaza.core.datastore.protoDataStore
import io.github.patrikstar.plaza.feature.auth.api.ResidenceSource
import io.github.patrikstar.plaza.feature.settings.api.AppLanguage
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.api.ThemeMode
import io.github.patrikstar.plaza.feature.settings.data.di.SETTINGS_FILE
import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

@OptIn(ExperimentalSerializationApi::class)
class DataStoreSettingsRepositoryTest {

    private val fileSystem = FakeFileSystem()
    private val directory = DataStoreDirectory("/app/datastore")
    private val country = MutableStateFlow<Country?>(null)
    private val file = "/app/datastore/$SETTINGS_FILE".toPath()

    /** A new repository on the same file is what the next app start sees. */
    private fun repository(scope: CoroutineScope) = DataStoreSettingsRepository(
        directory.protoDataStore(
            fileName = SETTINGS_FILE,
            serializer = ProtoBufSerializer(StoredSettings.serializer(), StoredSettings()),
            scope = scope,
            fileSystem = fileSystem,
        ),
        object : ResidenceSource {
            override val country = this@DataStoreSettingsRepositoryTest.country
        },
    )

    @Test
    fun freshInstallHasDefaults() = runTest {
        assertEquals(AppSettings(), repository(backgroundScope).settings.first())
    }

    @Test
    fun everySettingIsStored() = runTest {
        val repository = repository(backgroundScope)

        repository.setTheme(ThemeMode.Dark)
        repository.setLanguage(AppLanguage.Ukrainian)
        repository.setDefaultCurrency(Currency.UAH)

        val expected = AppSettings(ThemeMode.Dark, AppLanguage.Ukrainian, Currency.UAH)
        assertEquals(expected, repository.settings.first())
        assertEquals(expected, readFile().toAppSettings(country = null))
    }

    @Test
    fun theCurrencyFollowsTheCountryUntilTheUserChoosesOne() = runTest {
        val repository = repository(backgroundScope)
        country.value = Country.UA
        assertEquals(Currency.UAH, repository.settings.first().defaultCurrency)
        country.value = Country.DE
        assertEquals(Currency.EUR, repository.settings.first().defaultCurrency)

        repository.setDefaultCurrency(Currency.USD)
        country.value = Country.UA

        assertEquals(Currency.USD, repository.settings.first().defaultCurrency)
    }

    @Test
    fun currencyThatIsNotOfferedIsRejectedAndNothingIsWritten() = runTest {
        val repository = repository(backgroundScope)

        val outcome = repository.setDefaultCurrency(Currency("GBP", 2))

        assertIs<Outcome.Failure>(outcome)
        assertEquals(AppSettings(), repository.settings.first())
    }

    @Test
    fun unknownCodesFromANewerVersionReadAsDefaults() = runTest {
        writeFile(StoredSettings(theme = 99, languageTag = "xx", defaultCurrencyCode = "XYZ"))

        assertEquals(AppSettings(), repository(backgroundScope).settings.first())
    }

    /** The format is the field numbers: these bytes must stay readable by every later version. */
    @Test
    fun fileFormatIsStable() {
        val bytes = ProtoBuf.encodeToByteArray(
            StoredSettings.serializer(),
            StoredSettings(theme = StoredSettings.THEME_DARK, languageTag = "uk", defaultCurrencyCode = "UAH"),
        )

        assertEquals("08021202756b1a03554148", bytes.toHex())
    }

    private fun readFile(): StoredSettings =
        ProtoBuf.decodeFromByteArray(StoredSettings.serializer(), fileSystem.read(file) { readByteArray() })

    private fun writeFile(stored: StoredSettings) {
        fileSystem.createDirectories(file.parent!!)
        fileSystem.write(file) { write(ProtoBuf.encodeToByteArray(StoredSettings.serializer(), stored)) }
    }

    private fun ByteArray.toHex(): String = joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
