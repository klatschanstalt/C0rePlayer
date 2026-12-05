package com.c0replayer.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.c0replayer.core.designsystem.component.GlassMultiSelectPicker
import com.c0replayer.core.designsystem.component.MultiSelectOption
import com.c0replayer.core.model.UserAgentPresets
import com.c0replayer.core.model.UserAgents

/**
 * User-Agent-Auswahl (Mehrfachauswahl mit Reihenfolge = Fallback-Kette, eigener Eintrag möglich).
 * [rawValue] ist der gespeicherte Zeilen-Text ([UserAgents.parse]/[UserAgents.format]).
 */
@Composable
fun UserAgentPicker(
    rawValue: String?,
    onRawChange: (String?) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
) {
    val options = remember { UserAgentPresets.all.map { MultiSelectOption(it.userAgent, it.label) } }
    GlassMultiSelectPicker(
        options = options,
        selected = UserAgents.parse(rawValue),
        onSelectedChange = { onRawChange(UserAgents.format(it)) },
        title = title,
        emptyLabel = stringResource(R.string.settings_user_agent_default),
        modifier = modifier,
        maxEntries = UserAgents.MAX_ENTRIES,
        sanitizeCustom = UserAgents::sanitize,
    )
}
