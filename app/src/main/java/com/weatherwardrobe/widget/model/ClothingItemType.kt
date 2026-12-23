package com.weatherwardrobe.widget.model

enum class ClothingCategory(val railOrder: Int) {
    OUTERWEAR(0),
    TOP(1),
    BOTTOM(2),
    FOOTWEAR(3),
    ACCESSORY(4)
}

/**
 * Storybook wardrobe palette designed to pop warmly against deep teal (#12584E).
 * Uses compile-time ARGB integer constants so models stay pure Kotlin and JVM-testable.
 */
enum class ClothingItemType(
    val displayName: String,
    val primaryColor: Int,
    val accentColor: Int,
    val category: ClothingCategory,
    val tieBreaker: Int
) {
    // Outerwear
    PUFFER_COAT(
        displayName = "Puffer coat",
        primaryColor = 0xFFEC6B68.toInt(),
        accentColor = 0xFFB83E3D.toInt(),
        category = ClothingCategory.OUTERWEAR,
        tieBreaker = 0
    ),
    RAIN_JACKET(
        displayName = "Rain jacket",
        primaryColor = 0xFFFDD853.toInt(),
        accentColor = 0xFFBE8B1B.toInt(),
        category = ClothingCategory.OUTERWEAR,
        tieBreaker = 1
    ),
    TRENCH_COAT(
        displayName = "Trench coat",
        primaryColor = 0xFFE8BA7E.toInt(),
        accentColor = 0xFFA4733B.toInt(),
        category = ClothingCategory.OUTERWEAR,
        tieBreaker = 2
    ),
    LIGHT_JACKET(
        displayName = "Light jacket",
        primaryColor = 0xFFE8B97F.toInt(),
        accentColor = 0xFF9C6F3A.toInt(),
        category = ClothingCategory.OUTERWEAR,
        tieBreaker = 3
    ),

    // Tops & Mid-layers
    HEAVY_SWEATER(
        displayName = "Knit sweater",
        primaryColor = 0xFFFBE0C8.toInt(),
        accentColor = 0xFFB68468.toInt(),
        category = ClothingCategory.TOP,
        tieBreaker = 0
    ),
    SWEATER(
        displayName = "Sweater",
        primaryColor = 0xFFFCE0C8.toInt(),
        accentColor = 0xFFB78971.toInt(),
        category = ClothingCategory.TOP,
        tieBreaker = 1
    ),
    HOODIE(
        displayName = "Hoodie",
        primaryColor = 0xFFF4A285.toInt(),
        accentColor = 0xFFBA6448.toInt(),
        category = ClothingCategory.TOP,
        tieBreaker = 2
    ),
    LONG_SLEEVE(
        displayName = "Long sleeve",
        primaryColor = 0xFFFCE5CE.toInt(),
        accentColor = 0xFFBA9272.toInt(),
        category = ClothingCategory.TOP,
        tieBreaker = 3
    ),
    TSHIRT(
        displayName = "T-shirt",
        primaryColor = 0xFFFFF0D4.toInt(),
        accentColor = 0xFFC7A777.toInt(),
        category = ClothingCategory.TOP,
        tieBreaker = 4
    ),
    TANK_TOP(
        displayName = "Tank top",
        primaryColor = 0xFFF9B182.toInt(),
        accentColor = 0xFFC47144.toInt(),
        category = ClothingCategory.TOP,
        tieBreaker = 5
    ),

    // Bottoms
    THERMAL_PANTS(
        displayName = "Warm pants",
        primaryColor = 0xFFA3B5E8.toInt(),
        accentColor = 0xFF5B70AB.toInt(),
        category = ClothingCategory.BOTTOM,
        tieBreaker = 0
    ),
    JEANS(
        displayName = "Jeans",
        primaryColor = 0xFF8FC8FF.toInt(),
        accentColor = 0xFF4B81B8.toInt(),
        category = ClothingCategory.BOTTOM,
        tieBreaker = 1
    ),
    SHORTS(
        displayName = "Shorts",
        primaryColor = 0xFFEAD096.toInt(),
        accentColor = 0xFFA6874B.toInt(),
        category = ClothingCategory.BOTTOM,
        tieBreaker = 2
    ),

    // Footwear
    SNOW_BOOTS(
        displayName = "Snow boots",
        primaryColor = 0xFFD89364.toInt(),
        accentColor = 0xFF8D532E.toInt(),
        category = ClothingCategory.FOOTWEAR,
        tieBreaker = 0
    ),
    RAIN_BOOTS(
        displayName = "Rain boots",
        primaryColor = 0xFFFDD853.toInt(),
        accentColor = 0xFFBE8B1B.toInt(),
        category = ClothingCategory.FOOTWEAR,
        tieBreaker = 1
    ),
    SNEAKERS(
        displayName = "Sneakers",
        primaryColor = 0xFFF7F3E8.toInt(),
        accentColor = 0xFFC77B62.toInt(),
        category = ClothingCategory.FOOTWEAR,
        tieBreaker = 2
    ),
    SANDALS(
        displayName = "Sandals",
        primaryColor = 0xFFE9B77B.toInt(),
        accentColor = 0xFF9C6B37.toInt(),
        category = ClothingCategory.FOOTWEAR,
        tieBreaker = 3
    ),

    // Accessories
    UMBRELLA(
        displayName = "Umbrella",
        primaryColor = 0xFFFA7D55.toInt(),
        accentColor = 0xFFBD4B2A.toInt(),
        category = ClothingCategory.ACCESSORY,
        tieBreaker = 0
    ),
    BEANIE(
        displayName = "Beanie",
        primaryColor = 0xFFF17777.toInt(),
        accentColor = 0xFFB34444.toInt(),
        category = ClothingCategory.ACCESSORY,
        tieBreaker = 1
    ),
    SCARF(
        displayName = "Scarf",
        primaryColor = 0xFFF8CB5F.toInt(),
        accentColor = 0xFFC28725.toInt(),
        category = ClothingCategory.ACCESSORY,
        tieBreaker = 2
    ),
    GLOVES(
        displayName = "Gloves",
        primaryColor = 0xFFDF82A0.toInt(),
        accentColor = 0xFFA34766.toInt(),
        category = ClothingCategory.ACCESSORY,
        tieBreaker = 3
    ),
    SUN_HAT(
        displayName = "Sun hat",
        primaryColor = 0xFFF4D27A.toInt(),
        accentColor = 0xFFC56847.toInt(),
        category = ClothingCategory.ACCESSORY,
        tieBreaker = 4
    )
}
