package eu.kanade.presentation.browse

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.aniyomi.AYMR

internal fun installFailureText(isInstalled: Boolean): StringResource {
    return if (isInstalled) AYMR.strings.ext_update_failed else AYMR.strings.ext_install_failed
}
