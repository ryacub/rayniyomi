package eu.kanade.tachiyomi.extension.anime.util

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.FeatureInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.anime.model.AnimeLoadResult
import io.mockk.Called
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class AnimeExtensionInstallReceiverTest {

    @AfterEach
    fun tearDown() {
        unmockkAll()
    }

    private fun replacedIntent(pkgName: String): Intent =
        mockk {
            every { action } returns Intent.ACTION_PACKAGE_REPLACED
            every { getBooleanExtra(Intent.EXTRA_REPLACING, false) } returns true
            every { data } returns mockk<Uri> { every { encodedSchemeSpecificPart } returns pkgName }
        }

    private fun addedIntent(pkgName: String): Intent =
        mockk {
            every { action } returns Intent.ACTION_PACKAGE_ADDED
            every { getBooleanExtra(Intent.EXTRA_REPLACING, false) } returns false
            every { data } returns mockk<Uri> { every { encodedSchemeSpecificPart } returns pkgName }
        }

    private fun removedIntent(pkgName: String, replacing: Boolean = false): Intent =
        mockk {
            every { action } returns Intent.ACTION_PACKAGE_REMOVED
            every { getBooleanExtra(Intent.EXTRA_REPLACING, false) } returns replacing
            every { data } returns mockk<Uri> { every { encodedSchemeSpecificPart } returns pkgName }
        }

    @Test
    fun `unregister cancels pending replace retry work`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val receiver = AnimeExtensionInstallReceiver(listener, scope)

        mockkObject(AnimeExtensionLoader)
        coEvery {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg1")
        } returnsMany listOf(
            AnimeLoadResult.Error("load failed"),
            AnimeLoadResult.Error("load failed"),
            AnimeLoadResult.Success(mockk(relaxed = true)),
        )

        receiver.onReceive(context, replacedIntent("pkg1"))

        // Enter the first delay(500) of the replace retry loop.
        advanceTimeBy(600)
        coVerify(exactly = 2) {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg1")
        }

        receiver.unregister(context)
        advanceUntilIdle()

        // The third attempt never runs and the listener is never notified.
        coVerify(exactly = 2) {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg1")
        }
        verify(exactly = 0) { listener.onExtensionUpdated(any()) }
    }

    @Test
    fun `unregister unregisters the receiver and tolerates repeat calls`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val receiver = AnimeExtensionInstallReceiver(listener, scope)

        // Model real Android behavior: a second unregistration throws.
        var unregistered = false
        every { context.unregisterReceiver(receiver) } answers {
            if (unregistered) {
                throw IllegalArgumentException("Receiver not registered")
            }
            unregistered = true
        }

        receiver.unregister(context)
        receiver.unregister(context)

        verify(exactly = 2) { context.unregisterReceiver(receiver) }
    }

    @Test
    fun `added action still notifies listener before unregister`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val receiver = AnimeExtensionInstallReceiver(listener, scope)

        mockkObject(AnimeExtensionLoader)
        coEvery {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg2")
        } returns AnimeLoadResult.Success(mockk(relaxed = true))

        receiver.onReceive(context, addedIntent("pkg2"))
        advanceUntilIdle()

        verify(exactly = 1) { listener.onExtensionInstalled(any()) }
    }

    @Test
    fun `custom extension added action routes like system added action`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val receiver = AnimeExtensionInstallReceiver(listener, scope)

        mockkObject(AnimeExtensionLoader)
        coEvery {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg3")
        } returns AnimeLoadResult.Success(mockk(relaxed = true))

        val intent = mockk<Intent> {
            every { action } returns "${BuildConfig.APPLICATION_ID}.ACTION_EXTENSION_ADDED"
            every { getBooleanExtra(Intent.EXTRA_REPLACING, false) } returns false
            every { data } returns mockk<Uri> { every { encodedSchemeSpecificPart } returns "pkg3" }
        }

        receiver.onReceive(context, intent)
        advanceUntilIdle()

        verify(exactly = 1) { listener.onExtensionInstalled(any()) }
    }

    @Test
    fun `replace retry succeeds after the package is briefly missing`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val receiver = AnimeExtensionInstallReceiver(listener, scope)

        mockkObject(AnimeExtensionLoader)
        coEvery {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg1")
        } returnsMany listOf(
            null,
            null,
            AnimeLoadResult.Success(mockk(relaxed = true)),
        )

        receiver.onReceive(context, replacedIntent("pkg1"))
        advanceUntilIdle()

        coVerify(exactly = 3) {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg1")
        }
        verify(exactly = 1) { listener.onExtensionUpdated(any()) }
    }

    @Test
    fun `replace retry reports final load error`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val receiver = AnimeExtensionInstallReceiver(listener, scope)

        mockkObject(AnimeExtensionLoader)
        coEvery {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg1")
        } returns AnimeLoadResult.Error("Failed to load extension Example Anime: malformed metadata")

        receiver.onReceive(context, replacedIntent("pkg1"))
        advanceUntilIdle()

        verify(exactly = 1) {
            listener.onExtensionLoadError("Failed to load extension Example Anime: malformed metadata")
        }
        verify(exactly = 0) { listener.onExtensionUpdated(any()) }
    }

    @Test
    fun `removed action notifies uninstall listener only when not replacing`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val receiver = AnimeExtensionInstallReceiver(listener, scope)

        receiver.onReceive(context, removedIntent("pkg1"))
        verify(exactly = 1) { listener.onPackageUninstalled("pkg1") }

        receiver.onReceive(context, removedIntent("pkg2", replacing = true))
        verify(exactly = 0) { listener.onPackageUninstalled("pkg2") }
    }

    @Test
    fun `untrusted result routes to untrusted callback`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val receiver = AnimeExtensionInstallReceiver(listener, scope)

        mockkObject(AnimeExtensionLoader)
        coEvery {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg1")
        } returns AnimeLoadResult.Untrusted(mockk(relaxed = true))

        receiver.onReceive(context, addedIntent("pkg1"))
        advanceUntilIdle()

        verify(exactly = 1) { listener.onExtensionUntrusted(any()) }
        verify(exactly = 0) { listener.onExtensionInstalled(any()) }
    }

    @Test
    fun `custom extension replaced action notifies update listener`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val receiver = AnimeExtensionInstallReceiver(listener, scope)

        mockkObject(AnimeExtensionLoader)
        coEvery {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg1")
        } returns AnimeLoadResult.Success(mockk(relaxed = true))

        val intent = mockk<Intent> {
            every { action } returns "${BuildConfig.APPLICATION_ID}.ACTION_EXTENSION_REPLACED"
            every { getBooleanExtra(Intent.EXTRA_REPLACING, false) } returns true
            every { data } returns mockk<Uri> { every { encodedSchemeSpecificPart } returns "pkg1" }
        }

        receiver.onReceive(context, intent)
        advanceUntilIdle()

        verify(exactly = 1) { listener.onExtensionUpdated(any()) }
    }

    @Test
    fun `manga extension install and update notify nothing`(@TempDir filesDir: File) = runTest {
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val receiver = AnimeExtensionInstallReceiver(listener, CoroutineScope(SupervisorJob() + dispatcher))
        val mangaExtension = PackageInfo().apply {
            packageName = MANGA_PKG
            reqFeatures = arrayOf(FeatureInfo().apply { name = "tachiyomi.extension" })
        }
        val packageManager = mockk<PackageManager> {
            every { getPackageInfo(MANGA_PKG, any<Int>()) } returns mangaExtension
        }
        val context = mockk<Context>(relaxed = true) {
            every { this@mockk.filesDir } returns filesDir
            every { this@mockk.packageManager } returns packageManager
        }

        receiver.onReceive(context, addedIntent(MANGA_PKG))
        receiver.onReceive(context, replacedIntent(MANGA_PKG))
        advanceUntilIdle()

        verify { listener wasNot Called }
    }

    @Test
    fun `added nsfw hidden result notifies nothing`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val receiver = AnimeExtensionInstallReceiver(listener, CoroutineScope(SupervisorJob() + dispatcher))

        mockkObject(AnimeExtensionLoader)
        coEvery {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg1")
        } returns AnimeLoadResult.NsfwHidden("Example")

        receiver.onReceive(context, addedIntent("pkg1"))
        advanceUntilIdle()

        verify { listener wasNot Called }
    }

    @Test
    fun `replaced nsfw hidden result is not retried and notifies nothing`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val receiver = AnimeExtensionInstallReceiver(listener, CoroutineScope(SupervisorJob() + dispatcher))

        mockkObject(AnimeExtensionLoader)
        coEvery {
            AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg1")
        } returns AnimeLoadResult.NsfwHidden("Example")

        receiver.onReceive(context, replacedIntent("pkg1"))
        advanceUntilIdle()

        coVerify(exactly = 1) { AnimeExtensionLoader.loadExtensionFromPkgName(any(), "pkg1") }
        verify { listener wasNot Called }
    }

    @Test
    fun `register filter contains all six actions and package scheme`() {
        val context = mockk<Context>(relaxed = true)
        val listener = mockk<AnimeExtensionInstallReceiver.Listener>(relaxed = true)

        val capturedActions = mutableListOf<String>()
        val capturedSchemes = mutableListOf<String>()
        mockkConstructor(IntentFilter::class)
        every { anyConstructed<IntentFilter>().addAction(capture(capturedActions)) } just Runs
        every { anyConstructed<IntentFilter>().addDataScheme(capture(capturedSchemes)) } just Runs

        val receiver = AnimeExtensionInstallReceiver(listener)

        receiver.register(context)

        assertEquals(
            listOf(
                Intent.ACTION_PACKAGE_ADDED,
                Intent.ACTION_PACKAGE_REPLACED,
                Intent.ACTION_PACKAGE_REMOVED,
                "${BuildConfig.APPLICATION_ID}.ACTION_EXTENSION_ADDED",
                "${BuildConfig.APPLICATION_ID}.ACTION_EXTENSION_REPLACED",
                "${BuildConfig.APPLICATION_ID}.ACTION_EXTENSION_REMOVED",
            ),
            capturedActions,
        )
        assertEquals(listOf("package"), capturedSchemes)
    }

    private companion object {
        const val MANGA_PKG = "eu.kanade.tachiyomi.extension.en.example"
    }
}
