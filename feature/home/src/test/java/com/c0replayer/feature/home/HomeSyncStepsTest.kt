package com.c0replayer.feature.home

import com.c0replayer.core.data.sync.SyncPhase
import com.c0replayer.core.data.sync.SyncReport
import com.c0replayer.core.data.sync.SyncFailureKind
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.designsystem.component.ChecklistState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HomeSyncStepsTest {
    @Test
    fun running_marksEarlierStepsDone() {
        val s = HomeSyncSteps.states(SyncStatus.Running(1, "x", SyncPhase.EPG), 1, 0)
        assertThat(s).containsExactly(
            ChecklistState.Done, ChecklistState.Done, ChecklistState.Done, ChecklistState.Running, ChecklistState.Pending,
        ).inOrder()
    }

    @Test
    fun finished_allDone_andFailed_marksLastStep() {
        assertThat(HomeSyncSteps.states(SyncStatus.Finished(1, SyncReport()), 1, 0)).containsNoneOf(ChecklistState.Pending, ChecklistState.Failed)
        val failed = HomeSyncSteps.states(SyncStatus.Failed(1, SyncFailureKind.OTHER, "boom"), 1, 2)
        assertThat(failed[2]).isEqualTo(ChecklistState.Failed)
        assertThat(failed[3]).isEqualTo(ChecklistState.Pending)
    }

    @Test
    fun otherSource_isTreatedAsStarting() {
        val s = HomeSyncSteps.states(SyncStatus.Running(9, "x", SyncPhase.EPG), 1, 0)
        assertThat(s.first()).isEqualTo(ChecklistState.Running)
    }
}
