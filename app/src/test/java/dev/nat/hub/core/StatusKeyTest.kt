package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatusKeyTest {
    @Test fun kunciValidDiuraikanKeStatus() {
        for (s in Status.values()) assertEquals(s, StatusLogic.fromKey(s.key))
    }

    @Test fun kunciTidakDikenalAtauKosongMenjadiOtomatis() {
        assertNull(StatusLogic.fromKey(null)); assertNull(StatusLogic.fromKey("")); assertNull(StatusLogic.fromKey("status:selesai"))
    }

    @Test fun pilihanManualMengalahkanOtomatisTermasukFinishedTanpaPernahDibuka() {
        assertEquals(Status.FINISHED, StatusLogic.effective(StatusLogic.fromKey("status:finished"), everOpened = false))
        assertEquals(Status.NOT_PLAYED, StatusLogic.effective(StatusLogic.fromKey("status:not_played"), everOpened = true))
        assertEquals(Status.ONGOING, StatusLogic.effective(StatusLogic.fromKey("rusak"), everOpened = true))
    }
}
