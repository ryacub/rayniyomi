package eu.kanade.presentation.more.settings.screen.about

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OpenSourceLicensesResourceAndroidTest {

    @Test
    fun packagedResourceContainsCoilWithLicenseContent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resourceId = context.resources.getIdentifier("aboutlibraries", "raw", context.packageName)
        assertNotEquals("Generated AboutLibraries resource is missing", 0, resourceId)

        val json = context.resources.openRawResource(resourceId).bufferedReader().use { it.readText() }
        val data = JSONObject(json)
        val libraries = data.getJSONArray("libraries")
        val coil = (0 until libraries.length())
            .asSequence()
            .map(libraries::getJSONObject)
            .firstOrNull { it.optString("uniqueId").contains("io.coil-kt.coil3:coil") }
            ?: throw AssertionError("Generated data does not contain Coil")
        val licenses = coil.getJSONArray("licenses")
        assertTrue(
            "Coil has no generated license content",
            (0 until licenses.length()).any { index ->
                val licenseId = licenses.getString(index)
                data.getJSONObject("licenses").getJSONObject(licenseId).optString("content").isNotBlank()
            },
        )
    }
}
