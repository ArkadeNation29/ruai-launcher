package dev.nat.hub.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TokensTest {
    @Test fun radiusSamaDenganHubShapesLama() {
        val r = listOf(Radius.xs, Radius.sm, Radius.md, Radius.lg, Radius.xl).map { it.value }
        assertEquals(listOf(8f, 14f, 20f, 28f, 40f), r)
    }

    @Test fun jarakNaikMonotonKelipatan4() {
        val s = listOf(Space.xs, Space.sm, Space.md, Space.lg, Space.xl, Space.xxl, Space.huge).map { it.value }
        assertEquals(s.sorted(), s)
        assertTrue(s.all { it % 4f == 0f })
    }

    @Test fun ukuranSentuhMinimum48() {
        assertEquals(48f, MinTouchTarget.value, 0f)
    }
}
