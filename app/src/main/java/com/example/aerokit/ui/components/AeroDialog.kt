package com.example.aerokit.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.aerokit.ui.theme.AeroThemeTokens

@Composable
fun AeroDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = AeroThemeTokens.palette
    Dialog(onDismissRequest = onDismissRequest) {
        AeroCard(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            backgroundColor = palette.surface,
            borderColor = palette.divider,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(content = content)
        }
    }
}
