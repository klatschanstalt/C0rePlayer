package com.c0replayer.feature.livetv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.data.profile.ProfileResult
import com.c0replayer.core.data.profile.ProfileSwitchController
import com.c0replayer.core.designsystem.component.ProfileChoice
import com.c0replayer.core.designsystem.component.ProfilePinIssue
import com.c0replayer.core.designsystem.component.ProfilePinUi
import com.c0replayer.core.designsystem.component.ProfileSwitcher

/** Profil-Avatar mit Auswahl und PIN-Dialog für die Top-Bar; Logik liegt im [ProfileSwitchController]. */
@Composable
internal fun ProfileSwitcherSlot(controller: ProfileSwitchController) {
    val profiles by controller.profiles.collectAsStateWithLifecycle()
    val active by controller.active.collectAsStateWithLifecycle()
    val prompt by controller.prompt.collectAsStateWithLifecycle()
    ProfileSwitcher(
        profiles = profiles.map { ProfileChoice(it.id, it.name, it.isKids, it.isDefault) },
        activeId = active?.id,
        pin = prompt?.let { p ->
            ProfilePinUi(
                p.targetId,
                when (p.result) {
                    is ProfileResult.WrongPin -> ProfilePinIssue.Wrong
                    is ProfileResult.LockedOut -> ProfilePinIssue.LockedOut
                    else -> ProfilePinIssue.Required
                },
            )
        },
        onSwitch = { controller.switchTo(it) },
        onSubmitPin = { id, pin -> controller.switchTo(id, pin) },
        onDismissPin = controller::dismissPrompt,
    )
}
