package eu.kanade.tachiyomi.ui.security

import android.view.Window
import android.view.WindowManager
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import io.mockk.Called
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference

/**
 * Tests verifying that FLAG_SECURE is set on the window BEFORE Compose is rendered.
 *
 * The fix extracted the security logic into [applyPreComposeSecurity], which is called
 * synchronously in UnlockActivity.onCreate() before setContent{}.
 *
 * Tests call [applyPreComposeSecurity] directly to avoid requiring Robolectric.
 */
class UnlockActivitySecureScreenTest {

    private lateinit var mockWindow: Window
    private lateinit var mockSecurityPreferences: SecurityPreferences
    private lateinit var usePinLockPref: Preference<Boolean>

    @BeforeEach
    fun setUp() {
        clearAllMocks()
        mockWindow = mockk()
        mockSecurityPreferences = mockk()
        usePinLockPref = mockk()
        every { mockSecurityPreferences.usePinLock() } returns usePinLockPref
    }

    @Test
    fun windowSetFlagsCalledWithFlagSecureWhenPinEnabled() {
        every { usePinLockPref.get() } returns true
        every { mockWindow.setFlags(any(), any()) } returns Unit

        applyPreComposeSecurity(mockWindow, mockSecurityPreferences)

        verify { mockWindow.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE) }
    }

    @Test
    fun windowSetFlagsNotCalledWhenPinLockDisabled() {
        every { usePinLockPref.get() } returns false
        every { mockWindow.setFlags(any(), any()) } returns Unit

        applyPreComposeSecurity(mockWindow, mockSecurityPreferences)

        verify { mockWindow wasNot Called }
    }

    @Test
    fun setSecureScreenIdempotent() {
        var callCount = 0
        every { usePinLockPref.get() } returns true
        every { mockWindow.setFlags(any(), any()) } answers { callCount++ }

        applyPreComposeSecurity(mockWindow, mockSecurityPreferences)
        applyPreComposeSecurity(mockWindow, mockSecurityPreferences)

        // Two calls to setFlags is safe — Android's setFlags is idempotent
        assert(callCount == 2) { "Expected 2 setFlags calls (idempotent), got $callCount" }
    }
}
