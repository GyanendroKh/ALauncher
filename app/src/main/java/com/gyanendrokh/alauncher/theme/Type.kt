package com.gyanendrokh.alauncher.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Typography = Typography(
    // The time on the home screen
    displaySmall = TextStyle(fontWeight = FontWeight.Light, fontSize = 38.sp),
    // Page titles
    headlineLarge = TextStyle(fontWeight = FontWeight.Light, fontSize = 35.sp),
    // App names
    titleLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 20.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp)
)
