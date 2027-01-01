package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderRulesTest {
    private val psp = setOf("psp", "ppsspp")

    @Test fun tanpaBatasMenerimaSemua() {
        assertTrue(FolderRules.inFolders("x.iso", emptySet()))
        assertTrue(FolderRules.inFolders("a/b/x.iso", emptySet()))
    }

    @Test fun fileDiFolderYangDiizinkan() {
        assertTrue(FolderRules.inFolders("PSP/Game.iso", psp))
        assertTrue(FolderRules.inFolders("ppsspp/Game.cso", psp))
    }

    @Test fun berubahTingkatFolderTetapDiterima() {
        assertTrue(FolderRules.inFolders("Roms/psp/Sub/Game.iso", psp))
    }

    @Test fun huruf_besar_kecil_tidak_berpengaruh() {
        assertTrue(FolderRules.inFolders("Psp/Game.pbp", psp))
        assertTrue(FolderRules.inFolders("PPSSPP/x.iso", psp))
    }

    @Test fun fileDiAkarFolderRomDitolak() {
        assertFalse(FolderRules.inFolders("Game.iso", psp))
    }

    @Test fun folderLainDitolak() {
        assertFalse(FolderRules.inFolders("PSX/Game.iso", psp))
        assertFalse(FolderRules.inFolders("nes/Game.chd", psp))
    }

    @Test fun namaFileSendiriTidakDihitung() {
        assertFalse(FolderRules.inFolders("psp.iso", psp))
        assertFalse(FolderRules.inFolders("PSX/psp.iso", psp))
    }

    @Test fun pemisahBackslashDikenali() {
        assertTrue(FolderRules.inFolders("PSP\\Game.iso", psp))
    }

    private val map = mapOf("gamecube" to "gc", "gc" to "gc", "wii" to "wii")

    @Test fun platformDariNamaFolder() {
        assertEquals("gc", FolderRules.platformFor("GameCube/NFS.rvz", map))
        assertEquals("wii", FolderRules.platformFor("Wii/Sub/x.iso", map))
        assertEquals("gc", FolderRules.platformFor("Roms/GC/x.iso", map))
    }

    @Test fun platformDariFolderTidakPedulihurufBesar() {
        assertEquals("wii", FolderRules.platformFor("WII/x.wbfs", map))
    }

    @Test fun platformNullBilaTidakAdaFolderCocok() {
        assertNull(FolderRules.platformFor("x.iso", map))
        assertNull(FolderRules.platformFor("PSX/x.iso", map))
        assertNull(FolderRules.platformFor("Wii.iso", map))   // nama file tidak dihitung
        assertNull(FolderRules.platformFor("Wii/x.iso", emptyMap()))
    }

    @Test fun folderPalingLuarMenang() {
        assertEquals("gc", FolderRules.platformFor("GameCube/Wii/x.iso", map))
    }
}
