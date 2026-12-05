package com.c0replayer.desktop.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.c0replayer.core.designsystem.component.GlassMultiSelectPicker
import com.c0replayer.core.designsystem.component.MultiSelectOption
import com.c0replayer.core.designsystem.component.MultiSelectTexts
import com.c0replayer.core.model.UserAgentPresets
import com.c0replayer.core.model.UserAgents

/** User-Agent-Auswahl (Mehrfachauswahl, Reihenfolge = Fallback-Kette) mit Desktop-Texten (DE/EN). */
@Composable
internal fun UserAgentPicker(
    texts: Texts,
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
        emptyLabel = texts.uaDefault,
        modifier = modifier,
        maxEntries = UserAgents.MAX_ENTRIES,
        sanitizeCustom = UserAgents::sanitize,
        texts = MultiSelectTexts(
            reset = texts.uaReset,
            done = texts.uaDone,
            orderHint = texts.uaOrderHint,
            customLabel = texts.uaCustom,
            add = texts.uaAdd,
            moveUp = { texts.uaMoveUp(it) },
            moveDown = { texts.uaMoveDown(it) },
            remove = { texts.uaRemove(it) },
        ),
    )
}
