package com.limelight.ui.components

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Wrapper around the Material 3 Expressive loading indicator (morphing shapes).
 * [strokeWidth] is accepted only for compatibility with old circular call sites.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Md3eLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = LoadingIndicatorDefaults.indicatorColor,
    strokeWidth: Dp = 0.dp,
) {
    LoadingIndicator(modifier = modifier, color = color)
}
