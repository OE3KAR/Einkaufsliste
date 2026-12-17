package com.example.model

import com.squareup.moshi.JsonClass
import java.util.Locale
import java.util.UUID

enum class GroceryCategory(val displayName: String) {
    PRODUCE("Produce"),
    DAIRY("Dairy & Eggs"),
    BAKERY("Bakery"),
    MEAT("Meat & Seafood"),
    PANTRY("Pantry"),
    FROZEN("Frozen"),
    BEVERAGES("Beverages"),
    HOUSEHOLD("Household"),
    PERSONAL("Personal Care"),
    OTHER("Other");

    companion object {
        fun fromKey(key: String?): GroceryCategory =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: OTHER
    }
}

object GroceryUnits {
    val commonUnits = listOf(
        "pcs",
        "kg",
        "g",
        "L",
        "ml",
        "pack",
        "bottle",
        "bag",
        "box",
        "bunch",
        "can",
        "loaf",
    )

    fun formatQuantity(quantity: Double, unit: String): String {
        val numberStr = if (quantity % 1.0 == 0.0) {
            quantity.toInt().toString()
        } else {
            String.format(Locale.US, "%.2f", quantity).trimEnd('0').trimEnd('.')
        }
        return if (unit.isBlank()) numberStr else "$numberStr $unit"
    }
}

object SmartCategoryClassifier {
    private val rules: List<Pair<GroceryCategory, List<String>>> = listOf(
        GroceryCategory.PRODUCE to listOf(
            "apple", "banana", "tomato", "lettuce", "spinach", "onion", "garlic", "potato",
            "carrot", "avocado", "lemon", "lime", "orange", "berry", "strawberry", "blueberry",
            "cucumber", "pepper", "broccoli", "mushroom", "herb", "cilantro", "parsley", "salad",
            "grape", "pear", "peach", "zucchini", "celery", "ginger", "fruit", "veg"
        ),
        GroceryCategory.DAIRY to listOf(
            "milk", "egg", "butter", "cheese", "yogurt", "cream", "cheddar", "mozzarella",
            "parmesan", "oat milk", "almond milk", "soy milk", "kefir", "cottage", "ricotta"
        ),
        GroceryCategory.BAKERY to listOf(
            "bread", "sourdough", "bagel", "croissant", "muffin", "roll", "bun", "tortilla",
            "pita", "baguette", "cake", "pastry", "toast"
        ),
        GroceryCategory.MEAT to listOf(
            "chicken", "beef", "pork", "salmon", "fish", "tuna", "shrimp", "turkey", "bacon",
            "sausage", "steak", "ham", "tofu", "lamb", "cod"
        ),
        GroceryCategory.FROZEN to listOf(
            "ice cream", "frozen", "peas", "pizza", "fries", "edamame", "waffle", "sorbet"
        ),
        GroceryCategory.BEVERAGES to listOf(
            "coffee", "tea", "juice", "water", "sparkling", "soda", "beer", "wine", "kombucha",
            "espresso", "latte", "cola", "lemonade"
        ),
        GroceryCategory.HOUSEHOLD to listOf(
            "paper towel", "toilet paper", "detergent", "soap", "sponge", "trash bag", "foil",
            "wrap", "cleaner", "dish", "laundry", "tissue", "napkin", "bleach", "battery"
        ),
        GroceryCategory.PERSONAL to listOf(
            "shampoo", "conditioner", "toothpaste", "toothbrush", "deodorant", "lotion",
            "razor", "sunscreen", "body wash", "floss"
        ),
        GroceryCategory.PANTRY to listOf(
            "pasta", "rice", "flour", "sugar", "salt", "pepper", "oil", "olive", "vinegar",
            "sauce", "beans", "lentil", "oat", "cereal", "honey", "jam", "peanut butter",
            "nut", "almond", "spice", "chip", "cracker", "chocolate", "snack", "soup", "broth"
        ),
    )

    fun guessCategory(name: String): GroceryCategory {
        val lower = name.trim().lowercase(Locale.ROOT)
        if (lower.isBlank()) return GroceryCategory.OTHER
        for ((category, keywords) in rules) {
            if (keywords.any { lower.contains(it) }) {
                return category
            }
        }
        return GroceryCategory.OTHER
    }
}

@JsonClass(generateAdapter = true)
data class ShoppingItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val quantity: Double = 1.0,
    val unit: String = "pcs",
    val category: String = GroceryCategory.OTHER.name,
    val checked: Boolean = false,
    val note: String = "",
    val catalogId: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
) {
    val categoryEnum: GroceryCategory
        get() = GroceryCategory.fromKey(category)
}

@JsonClass(generateAdapter = true)
data class ReusableItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val defaultQuantity: Double = 1.0,
    val defaultUnit: String = "pcs",
    val category: String = GroceryCategory.OTHER.name,
    val defaultNote: String = "",
    val isFavorite: Boolean = false,
    val useCount: Int = 1,
    val lastUsedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
) {
    val categoryEnum: GroceryCategory
        get() = GroceryCategory.fromKey(category)
}

@JsonClass(generateAdapter = true)
data class CollaboratorPresence(
    val userId: String,
    val displayName: String,
    val lastSeenAt: Long,
)

@JsonClass(generateAdapter = true)
data class ShoppingListDocument(
    val schemaVersion: Int = 1,
    val listName: String = "Family Groceries",
    val items: List<ShoppingItem> = emptyList(),
    val catalog: List<ReusableItem> = emptyList(),
    val collaborators: Map<String, CollaboratorPresence> = emptyMap(),
    val lastModifiedAt: Long = 0L,
)

object StarterCatalog {
    fun defaultStaples(now: Long = System.currentTimeMillis()): List<ReusableItem> = listOf(
        ReusableItem(id = "staple_milk", name = "Milk", defaultQuantity = 1.0, defaultUnit = "L", category = GroceryCategory.DAIRY.name, isFavorite = true, useCount = 5, lastUsedAt = now, updatedAt = now),
        ReusableItem(id = "staple_eggs", name = "Eggs", defaultQuantity = 12.0, defaultUnit = "pcs", category = GroceryCategory.DAIRY.name, isFavorite = true, useCount = 5, lastUsedAt = now, updatedAt = now),
        ReusableItem(id = "staple_bread", name = "Sourdough Bread", defaultQuantity = 1.0, defaultUnit = "loaf", category = GroceryCategory.BAKERY.name, isFavorite = true, useCount = 4, lastUsedAt = now, updatedAt = now),
        ReusableItem(id = "staple_bananas", name = "Bananas", defaultQuantity = 1.0, defaultUnit = "bunch", category = GroceryCategory.PRODUCE.name, isFavorite = true, useCount = 4, lastUsedAt = now, updatedAt = now),
        ReusableItem(id = "staple_tomatoes", name = "Tomatoes", defaultQuantity = 500.0, defaultUnit = "g", category = GroceryCategory.PRODUCE.name, isFavorite = false, useCount = 3, lastUsedAt = now, updatedAt = now),
        ReusableItem(id = "staple_butter", name = "Butter", defaultQuantity = 250.0, defaultUnit = "g", category = GroceryCategory.DAIRY.name, isFavorite = false, useCount = 3, lastUsedAt = now, updatedAt = now),
        ReusableItem(id = "staple_coffee", name = "Coffee Beans", defaultQuantity = 1.0, defaultUnit = "bag", category = GroceryCategory.BEVERAGES.name, isFavorite = true, useCount = 4, lastUsedAt = now, updatedAt = now),
        ReusableItem(id = "staple_olive_oil", name = "Olive Oil", defaultQuantity = 1.0, defaultUnit = "bottle", category = GroceryCategory.PANTRY.name, isFavorite = false, useCount = 2, lastUsedAt = now, updatedAt = now),
        ReusableItem(id = "staple_pasta", name = "Pasta", defaultQuantity = 500.0, defaultUnit = "g", category = GroceryCategory.PANTRY.name, isFavorite = false, useCount = 3, lastUsedAt = now, updatedAt = now),
        ReusableItem(id = "staple_paper_towels", name = "Paper Towels", defaultQuantity = 1.0, defaultUnit = "pack", category = GroceryCategory.HOUSEHOLD.name, isFavorite = false, useCount = 2, lastUsedAt = now, updatedAt = now),
    )

    fun normalizeCatalogId(name: String): String {
        val slug = name.trim().lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        return if (slug.isBlank()) UUID.randomUUID().toString() else "item_$slug"
    }
}
