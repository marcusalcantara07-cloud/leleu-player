package com.leleu.player.feature.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leleu.player.core.design.component.CoverPlaceholder
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.feature.library.LibraryTab

@Composable
fun EmptyLibraryState(
    tab: LibraryTab,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(18.dp))

        Box(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .aspectRatio(1.18f)
        ) {
            CoverPlaceholder(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(30.dp)
            )
            Text(
                text = "LELEU",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 6.sp,
                    fontWeight = FontWeight.Black
                ),
                color = colors.textPrimary.copy(alpha = 0.22f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(20.dp)
            )
        }

        Spacer(Modifier.height(24.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(22.dp)
                    .height(2.dp)
                    .background(colors.tertiary)
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = stringResource(tab.emptyLabelRes),
                style = MaterialTheme.typography.labelSmall,
                color = colors.accent
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = stringResource(tab.emptyTitleRes),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(tab.emptyDescriptionRes),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 330.dp)
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = stringResource(com.leleu.player.R.string.brand_content_description),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted.copy(alpha = 0.7f)
        )

        Spacer(Modifier.height(28.dp))
    }
}
