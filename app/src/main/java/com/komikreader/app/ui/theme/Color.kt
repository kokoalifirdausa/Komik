package com.komikreader.app.ui.theme

import androidx.compose.ui.graphics.Color

// Primary Brand — Indigo/Ocean Slate tuned for dark & light comic libraries
val PrimaryDark = Color(0xFF8AB4F8)
val OnPrimaryDark = Color(0xFF062E6F)
val PrimaryContainerDark = Color(0xFF1A3D6E)
val OnPrimaryContainerDark = Color(0xFFD3E3FD)

val SecondaryDark = Color(0xFFB5C7E0)
val OnSecondaryDark = Color(0xFF1E3249)
val SecondaryContainerDark = Color(0xFF2C3F57)
val OnSecondaryContainerDark = Color(0xFFD7E3F7)

val BackgroundDark = Color(0xFF0F1115)
val SurfaceDark = Color(0xFF14171D)
val SurfaceVariantDark = Color(0xFF1E222B)
val SurfaceContainerHighDark = Color(0xFF242934)
val OnBackgroundDark = Color(0xFFEBEEF5)
val OnSurfaceDark = Color(0xFFEBEEF5)
val OnSurfaceVariantDark = Color(0xFFA8B1C2)
val OutlineDark = Color(0xFF424B5C)
val OutlineVariantDark = Color(0xFF2A313E)
val ErrorDark = Color(0xFFFFB4AB)
val OnErrorDark = Color(0xFF690005)

// Light Mode — Soft paper surface with crisp ink contrast (>= 4.5:1)
val PrimaryLight = Color(0xFF1A56DB)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFDCE7FE)
val OnPrimaryContainerLight = Color(0xFF0A2463)

val SecondaryLight = Color(0xFF475569)
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFE2E8F0)
val OnSecondaryContainerLight = Color(0xFF1E293B)

val BackgroundLight = Color(0xFFF4F6FA)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFEFF2F7)
val SurfaceContainerHighLight = Color(0xFFE6EAF2)
val OnBackgroundLight = Color(0xFF111827)
val OnSurfaceLight = Color(0xFF111827)
val OnSurfaceVariantLight = Color(0xFF4B5563)
val OutlineLight = Color(0xFF94A3B8)
val OutlineVariantLight = Color(0xFFD5DCE6)
val ErrorLight = Color(0xFFBA1A1A)
val OnErrorLight = Color(0xFFFFFFFF)

/**
 * Token semantik khusus KomikReader agar tidak ada hardcoded Color tersebar di layar.
 */
object KomikTokens {
    val FavoriteAccent = Color(0xFFFF5C7C)
    val ReaderBackground = Color(0xFF000000)
    val ScrimStrong = Color(0xCC000000)
    val ScrimSoft = Color(0x73000000)
    val OverlayTextPrimary = Color(0xFFFFFFFF)
    val OverlayTextSecondary = Color(0xFFD0D5DD)
    val OverlayAccentLabel = Color(0xFF93C5FD)
    val CoverTrackOverlay = Color(0x3DFFFFFF)
}
