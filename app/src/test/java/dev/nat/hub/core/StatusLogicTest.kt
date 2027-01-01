package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StatusLogicTest {
    @Test fun otomatis() {
        assertEquals(Status.NOT_PLAYED, StatusLogic.effective(null, everOpened = false))
        assertEquals(Status.ONGOING, StatusLogic.effective(null, everOpened = true))
    }

    @Test fun manualMenang() {
        assertEquals(Status.FINISHED, StatusLogic.effective(Status.FINISHED, everOpened = false))
        assertEquals(Status.FINISHED, StatusLogic.effective(Status.FINISHED, everOpened = true))
        assertEquals(Status.NOT_PLAYED, StatusLogic.effective(Status.NOT_PLAYED, everOpened = true))
        assertEquals(Status.ONGOING, StatusLogic.effective(Status.ONGOING, everOpened = false))
    }

    @Test fun finishedTidakPernahOtomatis() {
        assertEquals(false, StatusLogic.auto(true) == Status.FINISHED)
        assertEquals(false, StatusLogic.auto(false) == Status.FINISHED)
    }

    @Test fun hideLaluTampilLagiKembaliNotPlayedKecualiManual() {
        // S2: Hide menghapus penanda "pernah dibuka" -> everOpened=false
        assertEquals(Status.NOT_PLAYED, StatusLogic.effective(null, everOpened = false))
        assertEquals(Status.FINISHED, StatusLogic.effective(Status.FINISHED, everOpened = false))
    }

    @Test fun kunciStatusUnik() {
        assertEquals(3, Status.values().map { it.key }.toSet().size)
    }
}
