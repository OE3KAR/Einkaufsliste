package com.example

import com.example.data.NextcloudConfig
import com.example.model.CollaboratorPresence
import com.example.model.GroceryCategory
import com.example.model.ReusableItem
import com.example.model.ShoppingItem
import com.example.model.ShoppingListDocument
import com.example.model.SmartCategoryClassifier
import com.example.sync.ListMergeEngine
import com.example.sync.NextcloudWebDavClient
import com.example.sync.ShoppingDocumentMutations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingSyncTests {

    @Test
    fun `merge preserves concurrent family edits across different items`() {
        val milkV1 = ShoppingItem(
            id = "1",
            name = "Milk",
            quantity = 1.0,
            unit = "L",
            category = GroceryCategory.DAIRY.name,
            checked = false,
            updatedAt = 100L,
            updatedBy = "Alex",
        )
        val pastaV1 = ShoppingItem(
            id = "2",
            name = "Pasta",
            quantity = 500.0,
            unit = "g",
            category = GroceryCategory.PANTRY.name,
            checked = false,
            updatedAt = 100L,
            updatedBy = "Alex",
        )

        // Device A (Alex) checks off Milk at t=200
        val localDoc = ShoppingListDocument(
            listName = "Family Groceries",
            items = listOf(
                milkV1.copy(checked = true, updatedAt = 200L, updatedBy = "Alex"),
                pastaV1,
            ),
            collaborators = mapOf("alex" to CollaboratorPresence("alex", "Alex", 200L)),
            lastModifiedAt = 200L,
        )

        // Device B (Sam) deletes Pasta and adds Sourdough Bread at t=250
        val bread = ShoppingItem(
            id = "3",
            name = "Sourdough Bread",
            quantity = 1.0,
            unit = "loaf",
            category = GroceryCategory.BAKERY.name,
            checked = false,
            updatedAt = 250L,
            updatedBy = "Sam",
        )
        val remoteDoc = ShoppingListDocument(
            listName = "Family Groceries",
            items = listOf(
                milkV1,
                pastaV1.copy(deleted = true, updatedAt = 250L, updatedBy = "Sam"),
                bread,
            ),
            collaborators = mapOf("sam" to CollaboratorPresence("sam", "Sam", 250L)),
            lastModifiedAt = 250L,
        )

        val merged = ListMergeEngine.merge(localDoc, remoteDoc, now = 300L)

        val mergedMilk = merged.items.first { it.id == "1" }
        val mergedPasta = merged.items.first { it.id == "2" }
        val mergedBread = merged.items.firstOrNull { it.id == "3" }

        assertTrue("Alex's check-off should survive", mergedMilk.checked)
        assertTrue("Sam's deletion tombstone should survive", mergedPasta.deleted)
        assertNotNull("Sam's newly added bread should survive", mergedBread)
        assertEquals(2, merged.collaborators.size)
    }

    @Test
    fun `reusing catalog item adds to list and increments usage count`() {
        val staple = ReusableItem(
            id = "staple_eggs",
            name = "Eggs",
            defaultQuantity = 12.0,
            defaultUnit = "pcs",
            category = GroceryCategory.DAIRY.name,
            useCount = 3,
        )
        val initialDoc = ShoppingListDocument(catalog = listOf(staple))

        val afterFirstReuse = ShoppingDocumentMutations.reuseCatalogItem(
            doc = initialDoc,
            reusable = staple,
            authorName = "Alex",
            now = 1000L,
        )

        assertEquals(1, afterFirstReuse.items.size)
        assertEquals("Eggs", afterFirstReuse.items.first().name)
        assertEquals(12.0, afterFirstReuse.items.first().quantity, 0.01)
        assertEquals(4, afterFirstReuse.catalog.first().useCount)

        // Reusing again increments existing quantity on active list
        val afterSecondReuse = ShoppingDocumentMutations.reuseCatalogItem(
            doc = afterFirstReuse,
            reusable = afterFirstReuse.catalog.first(),
            authorName = "Sam",
            now = 2000L,
        )
        assertEquals(1, afterSecondReuse.items.size)
        assertEquals(24.0, afterSecondReuse.items.first().quantity, 0.01)
        assertFalse(afterSecondReuse.items.first().checked)
    }

    @Test
    fun `smart category classifier assigns expected categories in english and german`() {
        assertEquals(GroceryCategory.PRODUCE, SmartCategoryClassifier.guessCategory("Organic Bananas"))
        assertEquals(GroceryCategory.DAIRY, SmartCategoryClassifier.guessCategory("Oat Milk"))
        assertEquals(GroceryCategory.BAKERY, SmartCategoryClassifier.guessCategory("Sourdough Loaf"))
        assertEquals(GroceryCategory.HOUSEHOLD, SmartCategoryClassifier.guessCategory("Laundry Detergent"))

        assertEquals(GroceryCategory.PRODUCE, SmartCategoryClassifier.guessCategory("Kartoffeln"))
        assertEquals(GroceryCategory.DAIRY, SmartCategoryClassifier.guessCategory("Hafermilch"))
        assertEquals(GroceryCategory.BAKERY, SmartCategoryClassifier.guessCategory("Sauerteigbrot"))
        assertEquals(GroceryCategory.HOUSEHOLD, SmartCategoryClassifier.guessCategory("Waschmittel"))
    }

    @Test
    fun `starter catalog provides localized staples for german locale`() {
        val germanStaples = com.example.model.StarterCatalog.defaultStaples(
            now = 1000L,
            locale = java.util.Locale.GERMAN,
        )
        assertTrue(germanStaples.any { it.name == "Milch" && it.defaultUnit == "L" })
        assertTrue(germanStaples.any { it.name == "Eier" && it.defaultUnit == "Stk." })
    }

    @Test
    fun `nextcloud webdav url builder normalizes server and remote path`() {
        val client = NextcloudWebDavClient()
        val config = NextcloudConfig(
            serverUrl = "cloud.myfamily.org/",
            username = "alex",
            appPassword = "secret",
            remoteFilePath = "Shared/groceries",
        )

        val fileUrl = client.buildWebDavFileUrl(config)
        assertNotNull(fileUrl)
        assertEquals(
            "https://cloud.myfamily.org/remote.php/dav/files/alex/Shared/groceries.json",
            fileUrl.toString(),
        )
    }
}
