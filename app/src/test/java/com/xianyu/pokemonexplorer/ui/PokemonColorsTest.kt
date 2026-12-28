package com.xianyu.pokemonexplorer.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class PokemonColorsTest {

    @Test
    fun backgroundFor_mapsEveryKnownColor() {
        val expected = mapOf(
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

        expected.forEach { (name, color) ->
            assertEquals(color, PokemonColors.backgroundFor(name))
        }
    }

    @Test
    fun backgroundFor_isCaseInsensitive_andUnknownFallsBack() {
        assertEquals(PokemonColors.backgroundFor("yellow"), PokemonColors.backgroundFor("YELLOW"))
        assertEquals(Color(0xFF94A3B8), PokemonColors.backgroundFor("orange"))
    }

    @Test
    fun contentFor_contrastsWithBackgroundLuminance() {
        assertEquals(Color(0xFF1F2937), PokemonColors.contentFor("white"))
        assertEquals(Color(0xFF1F2937), PokemonColors.contentFor("yellow"))
        assertEquals(Color.White, PokemonColors.contentFor("black"))
        assertEquals(Color.White, PokemonColors.contentFor("unknown"))
    }
}
