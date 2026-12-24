package eu.kanade.tachiyomi.feature.novel

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.content.pm.SigningInfo
import android.net.Uri
import android.os.Bundle
import androidx.core.content.FileProvider
import eu.kanade.domain.novel.NovelFeaturePreferences
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.util.lang.Hash
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.spyk
import io.mockk.unmockkConstructor
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

class LightNovelPluginManagerTest {

    private lateinit var context: Context
    private lateinit var packageManager: PackageManager
    private lateinit var network: NetworkHelper
    private lateinit var preferences: NovelFeaturePreferences
    private lateinit var manager: LightNovelPluginManager

    @TempDir
    lateinit var tempDir: File

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkConstructor(Intent::class)
        val stubIntent = mockk<Intent>(relaxed = true)
        every { anyConstructed<Intent>().setDataAndType(any(), any()) } returns stubIntent
        every { anyConstructed<Intent>().setFlags(any()) } returns stubIntent
        mockkStatic(FileProvider::class)
        context = mockk<Context>(relaxed = true)
        packageManager = mockk<PackageManager>(relaxed = true)
        every { context.packageManager } returns packageManager

        // Mock Hash.sha256 so signature bytes can be arbitrary test values
        mockkObject(Hash)
        every { Hash.sha256(any<ByteArray>()) } returns
            "f3565300f2957a3e1f2aab2870d25dc1d222a996a350ffa840484623e85f2098"

        network = mockk<NetworkHelper>(relaxed = true)
        val json = Json { ignoreUnknownKeys = true }
        preferences = mockk<NovelFeaturePreferences>(relaxed = true)

        manager = LightNovelPluginManager(
            context = context,
            network = network,
            json = json,
            preferences = preferences,
        )
    }

    @AfterEach
    fun tearDown() {
        unmockkObject(Hash)
        unmockkStatic(FileProvider::class)
        unmockkConstructor(Intent::class)
        Dispatchers.resetMain()
        manager.close()
    }

    private fun bundleOf(vararg entries: Pair<String, Any?>): Bundle {
        val values = entries.filter { it.second != null }.toMap()
        val bundle = mockk<Bundle>(relaxed = true)
        every { bundle.get(any()) } answers { values[firstArg()] }
        every { bundle.getInt(any(), any()) } answers {
            (values[firstArg()] as? Int) ?: secondArg()
        }
        every { bundle.getLong(any(), any()) } answers {
            (values[firstArg()] as? Long) ?: secondArg()
        }
        return bundle
    }

    private fun statusFor(minHostVersion: Any?, targetHostVersion: Any? = null): LightNovelPluginManager.PluginStatus {
        val packageInfo = createPackageInfoMock(
            hasValidSignature = true,
            apiVersion = BuildConfig.LIGHT_NOVEL_PLUGIN_API_VERSION,
            minHostVersion = minHostVersion,
            targetHostVersion = targetHostVersion,
        )!!
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } returns packageInfo
        return manager.getPluginStatus()
    }

    @Test
    fun `getPluginStatus is compatible when min host version is stored as Integer`() {
        val status = statusFor(minHostVersion = 131)

        status.compatible shouldBe true
        status.compatibility shouldBe LightNovelPluginCompatibilityCategory.COMPATIBLE
    }

    @Test
    fun `getPluginStatus is compatible when min host version is stored as Long`() {
        val status = statusFor(minHostVersion = 131L)

        status.compatible shouldBe true
        status.compatibility shouldBe LightNovelPluginCompatibilityCategory.COMPATIBLE
    }

    @Test
    fun `getPluginStatus is host too old when Integer min host version exceeds the host`() {
        statusFor(minHostVersion = BuildConfig.VERSION_CODE + 1).compatibility shouldBe
            LightNovelPluginCompatibilityCategory.HOST_TOO_OLD
    }

    @Test
    fun `getPluginStatus is host too new when Integer target host version is below the host`() {
        statusFor(minHostVersion = 131, targetHostVersion = BuildConfig.VERSION_CODE - 1).compatibility shouldBe
            LightNovelPluginCompatibilityCategory.HOST_TOO_NEW
    }

    @Test
    fun `getPluginStatus is host too old when min host version is missing`() {
        statusFor(minHostVersion = null).compatibility shouldBe
            LightNovelPluginCompatibilityCategory.HOST_TOO_OLD
    }

    @Test
    fun `getPluginStatus is host too old when min host version is a String`() {
        statusFor(minHostVersion = "131").compatibility shouldBe
            LightNovelPluginCompatibilityCategory.HOST_TOO_OLD
    }

    private fun createPackageInfoMock(
        installed: Boolean = true,
        versionCode: Int = 1,
        apiVersion: Any? = 1,
        minHostVersion: Any? = 100L,
        targetHostVersion: Any? = 1000L,
        hasValidSignature: Boolean = false,
    ): PackageInfo? {
        if (!installed) {
            return null
        }

        val packageInfo = mockk<PackageInfo>(relaxed = true)
        packageInfo.packageName = "xyz.rayniyomi.plugin.lightnovel"
        packageInfo.versionCode = versionCode

        val appInfo = mockk<ApplicationInfo>(relaxed = true)
        val metaData = bundleOf(
            META_API_VERSION to apiVersion,
            META_MIN_HOST_VERSION to minHostVersion,
            META_TARGET_HOST_VERSION to targetHostVersion,
        )

        appInfo.metaData = metaData
        packageInfo.applicationInfo = appInfo

        if (hasValidSignature) {
            val signature = mockk<Signature>(relaxed = false)
            // Arbitrary bytes; Hash.sha256 is mocked in setUp to return a trusted hash
            every { signature.toByteArray() } returns byteArrayOf(0x01, 0x02, 0x03)

            val signingInfo = mockk<SigningInfo>(relaxed = false)
            every { signingInfo.hasMultipleSigners() } returns false
            every { signingInfo.signingCertificateHistory } returns arrayOf(signature)

            packageInfo.signingInfo = signingInfo
            packageInfo.signatures = arrayOf(signature)
        } else {
            packageInfo.signingInfo = null
            packageInfo.signatures = null
        }

        return packageInfo
    }

    private fun validManifestJson(
        packageName: String = PLUGIN_PACKAGE_NAME,
        versionCode: Long = 2L,
        pluginApiVersion: Int = 1,
        minHostVersion: Long = 100L,
        targetHostVersion: Long = 0L,
        minPluginVersionCode: Long = 0L,
        releaseChannel: String = "stable",
        apkUrl: String = "https://example.com/plugin.apk",
        apkSha256: String = "abc123",
    ): String = """
        {
            "package_name": "$packageName",
            "version_code": $versionCode,
            "plugin_api_version": $pluginApiVersion,
            "min_host_version": $minHostVersion,
            "target_host_version": $targetHostVersion,
            "min_plugin_version_code": $minPluginVersionCode,
            "release_channel": "$releaseChannel",
            "apk_url": "$apkUrl",
            "apk_sha256": "$apkSha256"
        }
    """.trimIndent()

    private fun createNetworkCallThatFails(): Call {
        val mockCall = mockk<Call>(relaxed = true)
        every { mockCall.enqueue(any()) } answers {
            firstArg<Callback>().onFailure(mockCall, IOException("Network error"))
        }
        return mockCall
    }

    private fun createNetworkCallThatSucceeds(responseBody: String): Call {
        val mockResponseBody = mockk<ResponseBody>(relaxed = true)
        every { mockResponseBody.string() } returns responseBody
        val mockResponse = mockk<Response>(relaxed = true)
        every { mockResponse.body } returns mockResponseBody
        every { mockResponse.isSuccessful } returns true
        val mockCall = mockk<Call>(relaxed = true)
        every { mockCall.enqueue(any()) } answers {
            firstArg<Callback>().onResponse(mockCall, mockResponse)
        }
        return mockCall
    }

    // APK download: byteStream() returns apkBytes once, so each download needs its own call.
    private fun createApkDownloadCallThatSucceeds(apkBytes: ByteArray = byteArrayOf()): Call {
        val mockResponseBody = mockk<ResponseBody>(relaxed = true)
        every { mockResponseBody.byteStream() } returns ByteArrayInputStream(apkBytes)
        val mockResponse = mockk<Response>(relaxed = true)
        every { mockResponse.body } returns mockResponseBody
        every { mockResponse.isSuccessful } returns true
        val mockCall = mockk<Call>(relaxed = true)
        every { mockCall.enqueue(any()) } answers {
            firstArg<Callback>().onResponse(mockCall, mockResponse)
        }
        return mockCall
    }

    // Hash.sha256 is mocked in setUp, so this uses MessageDigest.
    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    // Sets up the full pipeline through POLICY and download so tests can focus on later stages.
    private fun stubForInstallStage(
        cacheDir: File = File(System.getProperty("java.io.tmpdir")),
        apkBytes: ByteArray = byteArrayOf(),
    ) {
        every { context.cacheDir } returns cacheDir
        every { network.client.newCall(match { it.url.toString().contains("manifest") }) } returns
            createNetworkCallThatSucceeds(validManifestJson(apkSha256 = sha256Hex(apkBytes)))
        every { network.client.newCall(match { it.url.toString().endsWith(".apk") }) } returns
            createApkDownloadCallThatSucceeds(apkBytes)
    }

    private fun stubArchive(packageName: String) {
        val archive = mockk<PackageInfo>(relaxed = true)
        archive.packageName = packageName
        every { packageManager.getPackageArchiveInfo(any(), any<Int>()) } returns archive
        every { FileProvider.getUriForFile(any(), any(), any()) } returns mockk<Uri>()
    }

    // ===== Plugin Status Queries Tests =====

    @Test
    fun `isPluginReady() returns false when plugin not installed`() {
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } throws
            PackageManager.NameNotFoundException()

        val result = manager.isPluginReady()

        result shouldBe false
    }

    @Test
    fun `isPluginReady() returns false when installed but not signed or trusted`() {
        val packageInfo = createPackageInfoMock(installed = true, hasValidSignature = false)!!
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } returns packageInfo

        val result = manager.isPluginReady()

        result shouldBe false
    }

    @Test
    fun `isPluginReady() returns false when installed but incompatible`() {
        val packageInfo = createPackageInfoMock(
            installed = true,
            hasValidSignature = true,
            apiVersion = 999,
        )!!
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } returns packageInfo

        val result = manager.isPluginReady()

        result shouldBe false
    }

    @Test
    fun `isPluginReady() returns true when installed, signed, and compatible`() {
        val packageInfo = createPackageInfoMock(
            installed = true,
            hasValidSignature = true,
            apiVersion = 1,
            minHostVersion = 100L,
            targetHostVersion = 1000L,
        )!!
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } returns packageInfo

        val result = manager.isPluginReady()

        result shouldBe true
    }

    @Test
    fun `isInstalled() returns false when package not found`() {
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } throws
            PackageManager.NameNotFoundException()

        val result = manager.isInstalled()

        result shouldBe false
    }

    @Test
    fun `isInstalled() returns true when package found`() {
        val packageInfo = createPackageInfoMock(installed = true)!!
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } returns packageInfo

        val result = manager.isInstalled()

        result shouldBe true
    }

    @Test
    fun `getPluginStatus() returns all false when plugin not installed`() {
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } throws
            PackageManager.NameNotFoundException()

        val status = manager.getPluginStatus()

        status.installed shouldBe false
        status.signedAndTrusted shouldBe false
        status.compatible shouldBe false
        status.installedVersionCode shouldBe null
        status.pluginApiVersion shouldBe null
        status.compatibility shouldBe null
    }

    @Test
    fun `getPluginStatus() populates installed and versionCode when package found`() {
        val packageInfo = createPackageInfoMock(
            installed = true,
            versionCode = 123,
            hasValidSignature = true,
            apiVersion = 1,
        )!!
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } returns packageInfo

        val status = manager.getPluginStatus()

        status.installed shouldBe true
        status.installedVersionCode shouldBe 123L
        status.pluginApiVersion shouldBe 1
        status.compatibility shouldBe LightNovelPluginCompatibilityCategory.COMPATIBLE
    }

    @Test
    fun `getPluginStatus() marks signedAndTrusted true when signature is valid`() {
        val packageInfo = createPackageInfoMock(
            installed = true,
            hasValidSignature = true,
            apiVersion = 1,
        )!!
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } returns packageInfo

        val status = manager.getPluginStatus()

        status.signedAndTrusted shouldBe true
    }

    @Test
    fun `getPluginStatus() marks compatible true when versions match`() {
        val packageInfo = createPackageInfoMock(
            installed = true,
            hasValidSignature = true,
            apiVersion = 1,
            minHostVersion = 100L,
            targetHostVersion = 1000L,
        )!!
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } returns packageInfo

        val status = manager.getPluginStatus()

        status.compatible shouldBe true
        status.compatibility shouldBe LightNovelPluginCompatibilityCategory.COMPATIBLE
    }

    @Test
    fun `getPluginStatus preserves each incompatible compatibility category`() {
        val cases = listOf(
            Triple(999, 100L to 1000L, LightNovelPluginCompatibilityCategory.API_MISMATCH),
            Triple(1, Long.MAX_VALUE to 0L, LightNovelPluginCompatibilityCategory.HOST_TOO_OLD),
            Triple(1, 0L to 1L, LightNovelPluginCompatibilityCategory.HOST_TOO_NEW),
        )

        cases.forEach { (apiVersion, hostRange, expectedCategory) ->
            val packageInfo = createPackageInfoMock(
                installed = true,
                hasValidSignature = true,
                apiVersion = apiVersion,
                minHostVersion = hostRange.first,
                targetHostVersion = hostRange.second,
            )!!
            every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } returns packageInfo

            manager.getPluginStatus().compatibility shouldBe expectedCategory
        }
    }

    // ===== Install Disabled Flow Tests =====

    @Test
    fun `isPluginInstallEnabled() is true on a release build`() {
        manager.isPluginInstallEnabled(isDebug = false) shouldBe true
    }

    // Characterization test: debug behaviour is unchanged by the release flag.
    @Test
    fun `isPluginInstallEnabled() is true on a debug build`() {
        manager.isPluginInstallEnabled(isDebug = true) shouldBe true
    }

    @Test
    fun `ensurePluginReady() on a release build reaches the manifest fetch`() = runTest {
        every { network.client.newCall(any()) } returns createNetworkCallThatFails()

        // Runs the real gate with the release value (isDebug = false).
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } answers { manager.isPluginInstallEnabled(false) }

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.MANIFEST_FETCH_FAILED,
        )
    }

    @Test
    fun `ensurePluginReady() returns Error(INSTALL_DISABLED) when installation disabled`() = runTest {
        // BuildConfig.DEBUG is true in debug unit tests, so we use spyk to force
        // isPluginInstallEnabled() = false, simulating the kill switch turned off.
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns false

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.INSTALL_DISABLED,
        )
    }

    // ===== Already Ready Flow Tests =====

    @Test
    fun `ensurePluginReady() returns AlreadyReady when plugin is installed signed and compatible`() = runTest {
        val packageInfo = createPackageInfoMock(
            installed = true,
            hasValidSignature = true,
            apiVersion = 1,
            minHostVersion = 100L,
            targetHostVersion = 1000L,
        )!!
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } returns packageInfo

        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.AlreadyReady
    }

    @Test
    fun `ensurePluginReady() does not make network calls when plugin already ready`() = runTest {
        val packageInfo = createPackageInfoMock(
            installed = true,
            hasValidSignature = true,
            apiVersion = 1,
            minHostVersion = 100L,
            targetHostVersion = 1000L,
        )!!
        every { packageManager.getPackageInfo(PLUGIN_PACKAGE_NAME, any<Int>()) } returns packageInfo

        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        spyManager.ensurePluginReady()

        verify(exactly = 0) { network.client }
    }

    // ===== Manifest Fetch Flow Tests =====

    @Test
    fun `ensurePluginReady() returns Error(MANIFEST_FETCH_FAILED) when network request fails`() = runTest {
        every { network.client.newCall(any()) } returns createNetworkCallThatFails()

        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.MANIFEST_FETCH_FAILED,
        )
    }

    @Test
    fun `ensurePluginReady returns Error(MANIFEST_PACKAGE_MISMATCH) when manifest has wrong package name`() = runTest {
        every { network.client.newCall(any()) } returns createNetworkCallThatSucceeds(
            validManifestJson(packageName = "xyz.wrong.package"),
        )

        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.MANIFEST_PACKAGE_MISMATCH,
        )
    }

    @Test
    fun `ensurePluginReady() fetches manifest from stable URL`() = runTest {
        val requestSlot = slot<Request>()
        every { network.client.newCall(capture(requestSlot)) } returns createNetworkCallThatFails()

        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        spyManager.ensurePluginReady()

        requestSlot.captured.url.toString() shouldBe LightNovelPluginManager.STABLE_MANIFEST_URL
    }

    @Test
    fun `STABLE_MANIFEST_URL points at the plugin-stable release asset`() {
        LightNovelPluginManager.STABLE_MANIFEST_URL shouldBe
            "https://github.com/ryacub/rayniyomi/releases/download/plugin-stable/lightnovel-plugin-manifest.json"
    }

    // ===== Manifest Compatibility Verification Flow Tests =====

    @Test
    fun `ensurePluginReady() returns Error(MANIFEST_API_MISMATCH) when plugin API version is wrong`() = runTest {
        every { network.client.newCall(any()) } returns createNetworkCallThatSucceeds(
            validManifestJson(pluginApiVersion = 2),
        )
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.MANIFEST_API_MISMATCH,
        )
    }

    @Test
    fun `ensurePluginReady() returns Error(MANIFEST_HOST_TOO_OLD) when host version is below minimum`() = runTest {
        every { network.client.newCall(any()) } returns createNetworkCallThatSucceeds(
            validManifestJson(minHostVersion = 999L),
        )
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.MANIFEST_HOST_TOO_OLD,
        )
    }

    @Test
    fun `ensurePluginReady() returns Error(MANIFEST_HOST_TOO_NEW) when host version exceeds target`() = runTest {
        every { network.client.newCall(any()) } returns createNetworkCallThatSucceeds(
            validManifestJson(targetHostVersion = 100L),
        )
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.MANIFEST_HOST_TOO_NEW,
        )
    }

    // ===== Plugin Update Policy Evaluation Tests =====

    @Test
    fun `ensurePluginReady() returns Error(MANIFEST_PLUGIN_TOO_OLD) when plugin version is below minimum`() = runTest {
        every { network.client.newCall(any()) } returns createNetworkCallThatSucceeds(
            validManifestJson(versionCode = 1L, minPluginVersionCode = 5L),
        )
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.MANIFEST_PLUGIN_TOO_OLD,
        )
    }

    // ===== Plugin Download Flow Tests =====

    @Test
    fun `ensurePluginReady() returns Error(DOWNLOAD_FAILED) when APK download fails`() = runTest {
        every { network.client.newCall(match { it.url.toString().contains("manifest") }) } returns
            createNetworkCallThatSucceeds(validManifestJson())
        every { network.client.newCall(match { it.url.toString().endsWith(".apk") }) } returns
            createNetworkCallThatFails()
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.DOWNLOAD_FAILED,
        )
    }

    @Test
    fun `ensurePluginReady() returns Error(DOWNLOAD_FAILED) when APK checksum does not match`() = runTest {
        every { context.cacheDir } returns File(System.getProperty("java.io.tmpdir"))
        every { network.client.newCall(match { it.url.toString().contains("manifest") }) } returns
            createNetworkCallThatSucceeds(validManifestJson(apkSha256 = "deadbeef"))
        every { network.client.newCall(match { it.url.toString().endsWith(".apk") }) } returns
            createApkDownloadCallThatSucceeds()
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.DOWNLOAD_FAILED,
        )
    }

    // ===== Archive Package Validation Flow Tests =====

    @Test
    fun `ensurePluginReady() returns Error(INVALID_PLUGIN_APK) when package archive is invalid`() = runTest {
        stubForInstallStage()
        every { packageManager.getPackageArchiveInfo(any(), any<Int>()) } returns null
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.INVALID_PLUGIN_APK,
        )
    }

    @Test
    fun `ensurePluginReady() returns Error(ARCHIVE_PACKAGE_MISMATCH) when archive has wrong package name`() = runTest {
        stubForInstallStage()
        val wrongArchive = mockk<PackageInfo>(relaxed = true)
        wrongArchive.packageName = "xyz.wrong.package"
        every { packageManager.getPackageArchiveInfo(any(), any<Int>()) } returns wrongArchive
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.ARCHIVE_PACKAGE_MISMATCH,
        )
    }

    // ===== Install Launch Flow Tests =====

    @Test
    fun `ensurePluginReady() returns InstallLaunched when APK installs successfully`() = runTest {
        stubForInstallStage()
        val validArchive = mockk<PackageInfo>(relaxed = true)
        validArchive.packageName = PLUGIN_PACKAGE_NAME
        every { packageManager.getPackageArchiveInfo(any(), any<Int>()) } returns validArchive
        every { FileProvider.getUriForFile(any(), any(), any()) } returns mockk<Uri>()
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.InstallLaunched
    }

    @Test
    fun `ensurePluginReady() returns Error(INSTALL_LAUNCH_FAILED) when startActivity throws`() = runTest {
        stubForInstallStage()
        val validArchive = mockk<PackageInfo>(relaxed = true)
        validArchive.packageName = PLUGIN_PACKAGE_NAME
        every { packageManager.getPackageArchiveInfo(any(), any<Int>()) } returns validArchive
        every { FileProvider.getUriForFile(any(), any(), any()) } returns mockk<Uri>()
        every { context.startActivity(any()) } throws ActivityNotFoundException("No activity found")
        val spyManager = spyk(manager)
        every { spyManager.isPluginInstallEnabled(any()) } returns true

        val result = spyManager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.INSTALL_LAUNCH_FAILED,
        )
    }

    // ===== Downloaded APK Lifetime Tests =====

    @Test
    fun `ensurePluginReady() keeps the downloaded APK after InstallLaunched`() = runTest {
        stubForInstallStage(cacheDir = tempDir, apkBytes = "plugin download".toByteArray())
        stubArchive(PLUGIN_PACKAGE_NAME)

        val result = manager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.InstallLaunched
        val apkFile = File(tempDir, "lightnovel-plugin.apk")
        apkFile.exists() shouldBe true
        apkFile.readText() shouldBe "plugin download"
    }

    @Test
    fun `ensurePluginReady() leaves the second download after a second InstallLaunched`() = runTest {
        stubArchive(PLUGIN_PACKAGE_NAME)
        // The first download is longer, so leftover bytes would show.
        stubForInstallStage(cacheDir = tempDir, apkBytes = "first and longer download".toByteArray())
        manager.ensurePluginReady() shouldBe LightNovelPluginManager.InstallResult.InstallLaunched

        stubForInstallStage(cacheDir = tempDir, apkBytes = "second download".toByteArray())
        manager.ensurePluginReady() shouldBe LightNovelPluginManager.InstallResult.InstallLaunched

        val apkFile = File(tempDir, "lightnovel-plugin.apk")
        apkFile.exists() shouldBe true
        apkFile.readText() shouldBe "second download"
    }

    @Test
    fun `ensurePluginReady() removes the downloaded APK after INSTALL_LAUNCH_FAILED`() = runTest {
        stubForInstallStage(cacheDir = tempDir, apkBytes = "plugin download".toByteArray())
        stubArchive(PLUGIN_PACKAGE_NAME)
        every { context.startActivity(any()) } throws ActivityNotFoundException("No activity found")

        val result = manager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.INSTALL_LAUNCH_FAILED,
        )
        File(tempDir, "lightnovel-plugin.apk").exists() shouldBe false
    }

    @Test
    fun `ensurePluginReady() removes the downloaded APK after ARCHIVE_PACKAGE_MISMATCH`() = runTest {
        stubForInstallStage(cacheDir = tempDir, apkBytes = "plugin download".toByteArray())
        stubArchive("xyz.wrong.package")

        val result = manager.ensurePluginReady()

        result shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.ARCHIVE_PACKAGE_MISMATCH,
        )
        File(tempDir, "lightnovel-plugin.apk").exists() shouldBe false
    }

    // ===== In-Flight Install Deduplication Tests =====

    @Test
    fun `ensurePluginReady() deduplicates concurrent in-flight installs`() = runTest {
        val manifestCallCount = AtomicInteger(0)
        val pendingManifest = CompletableDeferred<Pair<Call, Callback>>()
        val networkError = IOException("Dedup gate released")

        every { network.client.newCall(any()) } answers {
            val call = mockk<Call>(relaxed = true)
            every { call.enqueue(any()) } answers {
                manifestCallCount.incrementAndGet()
                val callback = firstArg<Callback>()
                if (!pendingManifest.complete(call to callback)) {
                    callback.onFailure(call, networkError)
                }
            }
            call
        }

        val first = async { manager.ensurePluginReady() }
        val (call, callback) = pendingManifest.await()

        // Start the second caller before releasing the pending network request.
        val second = async(start = CoroutineStart.UNDISPATCHED) { manager.ensurePluginReady() }
        callback.onFailure(call, networkError)
        val results = awaitAll(first, second)

        manifestCallCount.get() shouldBe 1
        results[0] shouldBe results[1]
    }

    @Test
    fun `ensurePluginReady() completed install deferred is not reused on next call`() = runTest {
        var networkCallCount = 0
        every { network.client.newCall(any()) } answers {
            networkCallCount++
            createNetworkCallThatFails()
        }

        manager.ensurePluginReady()
        manager.ensurePluginReady()

        networkCallCount shouldBe 2
    }

    // ===== Error State Recovery Tests =====

    @Test
    fun `ensurePluginReady() retries from scratch after previous error`() = runTest {
        every { network.client.newCall(any()) } returns createNetworkCallThatFails()
        val result1 = manager.ensurePluginReady()
        result1 shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.MANIFEST_FETCH_FAILED,
        )

        // Swap mock: different result proves a fresh network call was made, not a cached error
        every { network.client.newCall(any()) } returns createNetworkCallThatSucceeds(
            validManifestJson(packageName = "xyz.wrong.package"),
        )
        val result2 = manager.ensurePluginReady()
        result2 shouldBe LightNovelPluginManager.InstallResult.Error(
            LightNovelPluginManager.InstallErrorCode.MANIFEST_PACKAGE_MISMATCH,
        )
    }

    @Test
    fun `ensurePluginReady() cleans up APK file when download checksum does not match`() = runTest {
        val tmpDir = File(System.getProperty("java.io.tmpdir"))
        every { context.cacheDir } returns tmpDir
        every { network.client.newCall(match { it.url.toString().contains("manifest") }) } returns
            createNetworkCallThatSucceeds(validManifestJson(apkSha256 = "deadbeef"))
        every { network.client.newCall(match { it.url.toString().endsWith(".apk") }) } returns
            createApkDownloadCallThatSucceeds()

        manager.ensurePluginReady()

        File(tmpDir, "lightnovel-plugin.apk").exists() shouldBe false
    }

    // ===== Orphaned APK Cleanup Tests =====

    @Test
    fun `LightNovelPluginManager constructor removes existing orphaned APK file`() {
        val tmpDir = File(System.getProperty("java.io.tmpdir"))
        every { context.cacheDir } returns tmpDir

        val apkFile = File(tmpDir, "lightnovel-plugin.apk")
        apkFile.writeBytes(byteArrayOf(1, 2, 3))
        apkFile.exists() shouldBe true

        val freshManager = LightNovelPluginManager(
            context = context,
            network = network,
            json = Json { ignoreUnknownKeys = true },
            preferences = preferences,
        )
        freshManager.close()

        apkFile.exists() shouldBe false
    }

    @Test
    fun `uninstallPlugin() removes existing orphaned APK file`() {
        val tmpDir = File(System.getProperty("java.io.tmpdir"))
        every { context.cacheDir } returns tmpDir

        val apkFile = File(tmpDir, "lightnovel-plugin.apk")
        apkFile.writeBytes(byteArrayOf(1, 2, 3))
        apkFile.exists() shouldBe true

        manager.uninstallPlugin()

        apkFile.exists() shouldBe false
    }

    @Test
    fun `uninstallPlugin() does not throw when APK file does not exist`() {
        val tmpDir = File(System.getProperty("java.io.tmpdir"))
        every { context.cacheDir } returns tmpDir

        File(tmpDir, "lightnovel-plugin.apk").delete()

        // Should not throw
        manager.uninstallPlugin()
    }

    companion object {
        private const val PLUGIN_PACKAGE_NAME = "xyz.rayniyomi.plugin.lightnovel"
        private const val META_API_VERSION = "rayniyomi.plugin.api_version"
        private const val META_MIN_HOST_VERSION = "rayniyomi.plugin.min_host_version"
        private const val META_TARGET_HOST_VERSION = "rayniyomi.plugin.target_host_version"
    }
}
