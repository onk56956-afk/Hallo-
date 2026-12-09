package com.example.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.R

data class ReelFontItem(
    val id: String,
    val displayName: String,
    val category: String,
    val fontResId: Int,
    val composeFamily: FontFamily
)

object FontCatalog {
    val SpaceGrotesk = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
    val PlusJakartaSans = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
    val JetBrainsMono = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))

    val allReelFonts: List<ReelFontItem> = listOf(
        ReelFontItem("space_grotesk", "Space Grotesk", "Modern", R.font.space_grotesk, SpaceGrotesk),
        ReelFontItem("plus_jakarta", "Plus Jakarta", "Clean", R.font.plus_jakarta_sans, PlusJakartaSans),
        ReelFontItem("bebas_neue", "Bebas Neue", "Bold Impact", R.font.bebas_neue, FontFamily(Font(R.font.bebas_neue))),
        ReelFontItem("anton", "Anton", "Poster", R.font.anton, FontFamily(Font(R.font.anton))),
        ReelFontItem("oswald", "Oswald", "Condensed", R.font.oswald, FontFamily(Font(R.font.oswald))),
        ReelFontItem("montserrat", "Montserrat", "Geometric", R.font.montserrat, FontFamily(Font(R.font.montserrat))),
        ReelFontItem("poppins", "Poppins", "Studio", R.font.poppins, FontFamily(Font(R.font.poppins))),
        ReelFontItem("syne", "Syne", "Avant-Garde", R.font.syne, FontFamily(Font(R.font.syne))),
        ReelFontItem("russo_one", "Russo One", "Power", R.font.russo_one, FontFamily(Font(R.font.russo_one))),
        ReelFontItem("orbitron", "Orbitron", "Sci-Fi", R.font.orbitron, FontFamily(Font(R.font.orbitron))),
        ReelFontItem("righteous", "Righteous", "Retro", R.font.righteous, FontFamily(Font(R.font.righteous))),
        ReelFontItem("bangers", "Bangers", "Comic", R.font.bangers, FontFamily(Font(R.font.bangers))),
        ReelFontItem("permanent_marker", "Permanent Marker", "Marker", R.font.permanent_marker, FontFamily(Font(R.font.permanent_marker))),
        ReelFontItem("pacifico", "Pacifico", "Brush", R.font.pacifico, FontFamily(Font(R.font.pacifico))),
        ReelFontItem("lobster", "Lobster", "Script", R.font.lobster, FontFamily(Font(R.font.lobster))),
        ReelFontItem("dancing_script", "Dancing Script", "Cursive", R.font.dancing_script, FontFamily(Font(R.font.dancing_script))),
        ReelFontItem("caveat", "Caveat", "Handwritten", R.font.caveat, FontFamily(Font(R.font.caveat))),
        ReelFontItem("satisfy", "Satisfy", "Signature", R.font.satisfy, FontFamily(Font(R.font.satisfy))),
        ReelFontItem("playfair_display", "Playfair Display", "Editorial", R.font.playfair_display, FontFamily(Font(R.font.playfair_display))),
        ReelFontItem("cinzel", "Cinzel", "Cinematic", R.font.cinzel, FontFamily(Font(R.font.cinzel))),
        ReelFontItem("abril_fatface", "Abril Fatface", "Magazine", R.font.abril_fatface, FontFamily(Font(R.font.abril_fatface))),
        ReelFontItem("cormorant_garamond", "Cormorant", "Luxury", R.font.cormorant_garamond, FontFamily(Font(R.font.cormorant_garamond))),
        ReelFontItem("press_start_2p", "Press Start 2P", "Pixel", R.font.press_start_2p, FontFamily(Font(R.font.press_start_2p))),
        ReelFontItem("jetbrains_mono", "JetBrains Mono", "Code", R.font.jetbrains_mono, JetBrainsMono)
    )
}
