package com.ambalbook.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ambalbook.ui.theme.Ambal

/** Шапка экрана: надстрочник бронзой, крупный рубленый заголовок и разделитель-«копьё». */
@Composable
fun ScreenTop(
    title: String,
    overline: String? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp).padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconSquare(Icons.AutoMirrored.Filled.ArrowBack, onBack, size = 40.dp)
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                if (overline != null) {
                    Text(overline.uppercase(), style = MaterialTheme.typography.labelMedium, color = Ambal.Bronze, maxLines = 1)
                    Spacer(Modifier.height(2.dp))
                }
                Text(title.uppercase(), style = MaterialTheme.typography.displaySmall, color = Ambal.Marble, maxLines = 2)
            }
            if (actions != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
        Spacer(Modifier.height(14.dp))
        MeanderDivider()
    }
}
