package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.core.security.PinHasher
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.security.ChangePinDialog
import eu.kanade.tachiyomi.ui.security.PinSetupDialog
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.isAuthenticationSupported
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableMap
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle
import java.util.Base64

object SettingsSecurityScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_security

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val securityPreferences = remember { appGraph.securityPreferences }
        val authSupported = remember { context.isAuthenticationSupported() }

        val useAuthPref = securityPreferences.useAuthenticator()
        val usePinLockPref = securityPreferences.usePinLock()
        val useAuth by useAuthPref.collectAsStateWithLifecycle()

        var showPinSetupDialog by rememberSaveable { mutableStateOf(false) }
        var showChangePinDialog by rememberSaveable { mutableStateOf(false) }
        var pinSetupSaveError by rememberSaveable { mutableStateOf<String?>(null) }

        if (showPinSetupDialog) {
            PinSetupDialog(
                onDismiss = {
                    showPinSetupDialog = false
                    pinSetupSaveError = null
                },
                saveErrorMessage = pinSetupSaveError,
                onPinSet = { pin ->
                    pinSetupSaveError = null
                    val salt = PinHasher.generateSalt()
                    val hash = PinHasher.hash(pin, salt)

                    // Use transaction-like pattern to ensure both are written
                    val success = runCatching {
                        securityPreferences.pinHash().set(hash)
                        securityPreferences.pinSalt().set(Base64.getEncoder().encodeToString(salt))

                        // Verify both were written successfully
                        require(securityPreferences.pinHash().get().isNotEmpty()) {
                            "Failed to write PIN hash"
                        }
                        require(securityPreferences.pinSalt().get().isNotEmpty()) {
                            "Failed to write PIN salt"
                        }
                    }.isSuccess

                    if (!success) {
                        // Rollback - disable PIN lock and clear partial data
                        usePinLockPref.set(false)
                        securityPreferences.pinHash().delete()
                        securityPreferences.pinSalt().delete()
                        pinSetupSaveError = context.stringResource(MR.strings.pin_save_failed)
                    } else {
                        showPinSetupDialog = false
                    }
                },
            )
        }

        if (showChangePinDialog) {
            ChangePinDialog(
                onDismiss = { showChangePinDialog = false },
                onVerifyOldPin = { oldPin ->
                    val storedHash = securityPreferences.pinHash().get()
                    val storedSaltString = securityPreferences.pinSalt().get()
                    if (storedHash.isEmpty() || storedSaltString.isEmpty()) {
                        return@ChangePinDialog false
                    }
                    val storedSalt = try {
                        Base64.getDecoder().decode(storedSaltString)
                    } catch (e: IllegalArgumentException) {
                        securityPreferences.pinHash().delete()
                        securityPreferences.pinSalt().delete()
                        securityPreferences.pinFailedAttempts().delete()
                        securityPreferences.pinLockoutUntil().delete()
                        return@ChangePinDialog false
                    }
                    PinHasher.verify(oldPin, storedHash, storedSalt)
                },
                onPinChanged = { newPin ->
                    val salt = PinHasher.generateSalt()
                    val hash = PinHasher.hash(newPin, salt)
                    runCatching {
                        securityPreferences.pinHash().set(hash)
                        securityPreferences.pinSalt().set(Base64.getEncoder().encodeToString(salt))
                        securityPreferences.pinFailedAttempts().set(0)
                    }
                    showChangePinDialog = false
                },
            )
        }

        return buildList {
            add(
                Preference.PreferenceItem.SwitchPreference(
                    preference = useAuthPref,
                    title = stringResource(MR.strings.lock_with_biometrics),
                    enabled = authSupported,
                    onValueChanged = {
                        (context as FragmentActivity).authenticate(
                            title = context.stringResource(MR.strings.lock_with_biometrics),
                        )
                    },
                ),
            )
            add(
                Preference.PreferenceItem.SwitchPreference(
                    preference = usePinLockPref,
                    title = stringResource(MR.strings.lock_with_pin),
                    onValueChanged = {
                        // Show PIN setup dialog when enabling
                        if (it) {
                            showPinSetupDialog = true
                        } else {
                            // Cleanup PIN data when disabling (GDPR + security)
                            securityPreferences.pinHash().delete()
                            securityPreferences.pinSalt().delete()
                            securityPreferences.pinFailedAttempts().delete()
                            securityPreferences.pinLockoutUntil().delete()
                        }
                        true
                    },
                ),
            )

            val usePinLock by usePinLockPref.collectAsStateWithLifecycle()

            if (usePinLock) {
                add(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.change_pin),
                        onClick = {
                            showChangePinDialog = true
                        },
                    ),
                )
            }

            val useBiometric by useAuthPref.collectAsStateWithLifecycle()

            if (useBiometric && usePinLock) {
                add(
                    Preference.PreferenceItem.ListPreference(
                        preference = securityPreferences.primaryAuthMethod(),
                        entries = mapOf(
                            SecurityPreferences.PrimaryAuthMethod.BIOMETRIC to
                                stringResource(MR.strings.biometric_default),
                            SecurityPreferences.PrimaryAuthMethod.PIN to stringResource(MR.strings.pin),
                        ).toImmutableMap(),
                        title = stringResource(MR.strings.primary_lock_method),
                    ),
                )
            }

            add(
                Preference.PreferenceItem.ListPreference(
                    preference = securityPreferences.lockAppAfter(),
                    entries = LockAfterValues
                        .associateWith {
                            when (it) {
                                -1 -> stringResource(MR.strings.lock_never)
                                0 -> stringResource(MR.strings.lock_always)
                                else -> pluralStringResource(
                                    MR.plurals.lock_after_mins,
                                    count = it,
                                    it,
                                )
                            }
                        }
                        .toImmutableMap(),
                    title = stringResource(MR.strings.lock_when_idle),
                    enabled = authSupported && useAuth,
                    onValueChanged = {
                        (context as FragmentActivity).authenticate(
                            title = context.stringResource(MR.strings.lock_when_idle),
                        )
                    },
                ),
            )
            add(
                Preference.PreferenceItem.SwitchPreference(
                    preference = securityPreferences.hideNotificationContent(),
                    title = stringResource(MR.strings.hide_notification_content),
                ),
            )
            add(
                Preference.PreferenceItem.SwitchPreference(
                    preference = securityPreferences.usageAnalytics(),
                    title = stringResource(MR.strings.pref_usage_analytics),
                    subtitle = stringResource(MR.strings.pref_usage_analytics_summary),
                ),
            )
            add(
                Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.pref_usage_analytics_info)),
            )
            add(
                Preference.PreferenceItem.ListPreference(
                    preference = securityPreferences.secureScreen(),
                    entries = SecurityPreferences.SecureScreenMode.entries
                        .associateWith { stringResource(it.titleRes) }
                        .toImmutableMap(),
                    title = stringResource(MR.strings.secure_screen),
                ),
            )
            add(
                Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.secure_screen_summary)),
            )
        }
    }
}

private val LockAfterValues = persistentListOf(
    0, // Always
    1,
    2,
    5,
    10,
    -1, // Never
)
