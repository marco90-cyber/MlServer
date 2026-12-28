package com.marco90.mlserver.foto.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

@Composable
fun isDark() = MaterialTheme.colorScheme.surface.luminance() < 0.4f

/** Angoli di una riga in un elenco a gruppo: 24 dp in cima e in fondo, 4 dp in mezzo. */
fun groupShape(i: Int, size: Int) = RoundedCornerShape(
    topStart = if (i == 0) 24.dp else 4.dp, topEnd = if (i == 0) 24.dp else 4.dp,
    bottomStart = if (i == size - 1) 24.dp else 4.dp, bottomEnd = if (i == size - 1) 24.dp else 4.dp
)
