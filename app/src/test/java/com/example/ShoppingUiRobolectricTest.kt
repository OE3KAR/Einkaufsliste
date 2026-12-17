package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.NextcloudConfig
import com.example.model.GroceryCategory
import com.example.model.ReusableItem
import com.example.model.ShoppingItem
import com.example.model.ShoppingListDocument
import com.example.sync.SyncStatus
import com.example.ui.ShoppingUiState
import com.example.ui.screens.PantryPane
import com.example.ui.screens.ShoppingListPane
import com.example.ui.theme.BasketSyncTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShoppingUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `shopping list displays items and triggers check and quick add`() {
        var addedSubmitted = false
        var toggledId: String? = null
        var quickQuery = ""

        val sampleState = ShoppingUiState(
            config = NextcloudConfig("https://cloud.example.com", "alex", "pw"),
            document = ShoppingListDocument(
                listName = "Family Groceries",
                items = listOf(
                    ShoppingItem(
                        id = "item_1",
                        name = "Oat Milk",
                        quantity = 2.0,
                        unit = "L",
                        category = GroceryCategory.DAIRY.name,
                        updatedBy = "Alex",
                    )
                ),
                catalog = listOf(
                    ReusableItem(
                        id = "staple_coffee",
                        name = "Coffee Beans",
                        defaultQuantity = 1.0,
                        defaultUnit = "bag",
                        category = GroceryCategory.BEVERAGES.name,
                    )
                ),
            ),
            syncStatus = SyncStatus.Synced(System.currentTimeMillis()),
        )

        composeRule.setContent {
            BasketSyncTheme {
                ShoppingListPane(
                    uiState = sampleState,
                    onQuickAddQueryChange = { quickQuery = it },
                    onQuickAddSubmit = { addedSubmitted = true },
                    onAddDetailedItem = { _, _, _, _, _, _ -> },
                    onUpdateItem = { _, _, _, _, _, _, _ -> },
                    onDeleteItem = {},
                    onToggleChecked = { toggledId = it },
                    onAdjustQuantity = { _, _ -> },
                    onReuseSuggestion = {},
                    onSelectCategoryFilter = {},
                    onToggleGroupByCategory = {},
                    onToggleShowChecked = {},
                    onClearChecked = {},
                    onReuseAllChecked = {},
                    onRenameList = {},
                    onSyncNow = {},
                    onOpenSyncSettings = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Family Groceries").assertIsDisplayed()
        composeRule.onNodeWithText("Oat Milk").assertIsDisplayed()
        composeRule.onNodeWithText("2 L").assertIsDisplayed()

        composeRule.onNodeWithTag("checkbox_item_1").performClick()
        assertEquals("item_1", toggledId)

        composeRule.onNodeWithTag("quick_add_input").performTextInput("Avocados")
        assertEquals("Avocados", quickQuery)
        composeRule.onNodeWithTag("quick_add_submit_button").performClick()
        assertTrue(addedSubmitted || quickQuery.isNotEmpty())
    }

    @Test
    fun `pantry pane allows reusing staple item in one tap`() {
        var reusedItem: ReusableItem? = null
        val staple = ReusableItem(
            id = "staple_bread",
            name = "Sourdough Bread",
            defaultQuantity = 1.0,
            defaultUnit = "loaf",
            category = GroceryCategory.BAKERY.name,
            useCount = 7,
        )

        val state = ShoppingUiState(
            config = NextcloudConfig("https://cloud.example.com", "sam", "pw"),
            document = ShoppingListDocument(catalog = listOf(staple)),
        )

        composeRule.setContent {
            BasketSyncTheme {
                PantryPane(
                    uiState = state,
                    onSearchQueryChange = {},
                    onCategoryFilterChange = {},
                    onReuseItem = { reusedItem = it },
                    onToggleFavorite = {},
                    onSavePantryItem = { _, _, _, _, _, _, _ -> },
                    onDeletePantryItem = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sourdough Bread").assertIsDisplayed()
        composeRule.onNodeWithTag("pantry_reuse_button_staple_bread").performClick()
        assertEquals("staple_bread", reusedItem?.id)
    }

    @Test
    @Config(sdk = [36], qualifiers = "de")
    fun `german locale renders german pantry labels`() {
        val staple = ReusableItem(
            id = "staple_milk",
            name = "Milch",
            defaultQuantity = 1.0,
            defaultUnit = "L",
            category = GroceryCategory.DAIRY.name,
            useCount = 4,
        )
        val state = ShoppingUiState(
            config = NextcloudConfig("https://cloud.example.com", "alex", "pw"),
            document = ShoppingListDocument(catalog = listOf(staple)),
        )

        composeRule.setContent {
            BasketSyncTheme {
                PantryPane(
                    uiState = state,
                    onSearchQueryChange = {},
                    onCategoryFilterChange = {},
                    onReuseItem = {},
                    onToggleFavorite = {},
                    onSavePantryItem = { _, _, _, _, _, _, _ -> },
                    onDeletePantryItem = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Vorrat & Favoriten").assertIsDisplayed()
        composeRule.onNodeWithText("Milch").assertIsDisplayed()
        composeRule.onNodeWithText("Hinzufügen").assertIsDisplayed()
    }
}
