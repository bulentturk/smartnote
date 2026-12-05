package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.dao.FolderDao
import com.bulent.smartnote.core.database.entity.FolderEntity
import com.bulent.smartnote.core.model.FolderId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Klasör kuralları: başlık kırpılır/boş olamaz, iç içe klasör parent kimliğiyle saklanır. */
class FolderRepositoryTest {

    private val dao = FakeFolderDao()
    private val folders = FolderRepository(dao)

    @Test
    fun klasorOlusturuluncaBaslikKirpilirVeKokteKalir() {
        val folder = folders.create(title = "  Dersler  ", now = 100L)

        assertEquals("Dersler", folder.title)
        assertEquals(100L, folder.createdAt)
        assertNull(folder.parentId)
        assertEquals(listOf("Dersler"), folders.list().map { it.title })
    }

    @Test
    fun icIceKlasorUstKlasorKimligiyleSaklanir() {
        val parent = folders.create(title = "Dersler", now = 100L)
        val child = folders.create(title = "Matematik", parentId = parent.id, now = 200L)

        assertEquals(parent.id, child.parentId)
        assertEquals(parent.id, folders.find(child.id)!!.parentId)
        assertEquals(
            listOf("Dersler", "Matematik"),
            folders.list().map { it.title },
        )
    }

    @Test
    fun bosKlasorAdiReddedilir() {
        var failed = false
        try {
            folders.create(title = "   ")
        } catch (expected: IllegalArgumentException) {
            failed = true
        }

        assertTrue("Boş klasör adı reddedilmeliydi", failed)
        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun klasorYenidenAdlandirilirVeBaslikKirpilir() {
        val folder = folders.create(title = "Ders", now = 100L)

        val renamed = folders.rename(folder.id, "  Dersler  ", now = 200L)

        assertEquals("Dersler", renamed!!.title)
        assertEquals(200L, renamed.updatedAt)
        assertEquals("Dersler", folders.find(folder.id)!!.title)
    }

    @Test
    fun bosAdlaYenidenAdlandirmaReddedilir() {
        val folder = folders.create(title = "Ders")

        var failed = false
        try {
            folders.rename(folder.id, "   ")
        } catch (expected: IllegalArgumentException) {
            failed = true
        }

        assertTrue("Boş klasör adı reddedilmeliydi", failed)
        assertEquals("Ders", folders.find(folder.id)!!.title)
    }

    @Test
    fun klasorlerBasligaGoreSiraliListelenir() {
        folders.create(title = "Zeta", now = 100L)
        folders.create(title = "alfa", now = 200L)

        assertEquals(listOf("alfa", "Zeta"), folders.list().map { it.title })
    }
}

internal class FakeFolderDao : FolderDao {
    val rows = linkedMapOf<FolderId, FolderEntity>()

    override fun insert(folder: FolderEntity) {
        rows[folder.id] = folder
    }

    override fun listAll(): List<FolderEntity> =
        rows.values.sortedBy { it.title.lowercase() }

    override fun findById(id: FolderId): FolderEntity? = rows[id]

    override fun deleteById(id: FolderId) {
        rows.remove(id)
    }

    override fun deleteAll() {
        rows.clear()
    }
}
