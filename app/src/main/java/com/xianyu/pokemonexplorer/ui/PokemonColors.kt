package com.xianyu.pokemonexplorer.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

object PokemonColors {

    private val fallbackBackground = Color(0xFF94A3B8)
    private val darkContent = Color(0xFF1F2937)
    private val lightContent = Color.White

    private val backgrounds = mapOf(
        "black" to Color(0xFF3B3B3B),
        "blue" to Color(0xFF3B82F6),
        "brown" to Color(0xFF8B5E3C),
        "gray" to Color(0xFF808080),
        "green" to Color(0xFF22A06B),
        "pink" to Color(0xFFEC6FA8),
        "purple" to Color(0xFF8B5CF6),
        "red" to Color(0xFFE5484D),
        "white" to Color(0xFFF5F5F5),
        "yellow" to Color(0xFFF5C518),
    )

    fun backgroundFor(colorName: String): Color =
        backgrounds[colorName.lowercase()] ?: fallbackBackground

    fun contentFor(colorName: String): Color =
        if (backgroundFor(colorName).luminance() > 0.55f) darkContent else lightContent
}
