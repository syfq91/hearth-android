package com.senjya.android.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.ui.R
import com.senjya.android.core.ui.focus.senjyaFocusRing
import com.senjya.android.core.ui.theme.SenjyaSpacing
import com.senjya.android.core.ui.theme.SenjyaTheme
import kotlin.math.roundToInt

@Composable
fun SenjyaMediaItemCard(
    item: MediaItemSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    aspectRatio: Float = artworkAspectRatio(item.type),
    titleMaxLines: Int = 1,
    titleMinLines: Int = 1,
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier.senjyaFocusRing(cornerRadius = 12.dp),
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio)) {
                SenjyaArtworkImage(
                    imageUrl = item.imageUrl,
                    contentDescription = null,
                    itemType = item.type,
                    modifier = Modifier.matchParentSize(),
                )
                item.progressFraction?.let { progress ->
                    val progressLabel =
                        stringResource(
                            R.string.core_ui_progress_percent,
                            (progress.coerceIn(0f, 1f) * 100f).roundToInt(),
                        )
                    LinearProgressIndicator(
                        progress = { progress },
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(SenjyaSpacing.ProgressBarHeight)
                                .align(Alignment.BottomCenter)
                                .semantics { contentDescription = progressLabel },
                    )
                }
            }
            Column(
                modifier = Modifier.padding(SenjyaSpacing.CardTextPadding),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    minLines = titleMinLines,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
                item.subtitle?.let { subtitle ->
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SenjyaMediaItemCardPreview() {
    SenjyaTheme {
        Surface {
            SenjyaMediaItemCard(
                item =
                    MediaItemSummary(
                        id = "1",
                        title = "Spirited Away",
                        subtitle = "2001",
                        type = MediaItemType.MOVIE,
                        progressFraction = 0.45f,
                    ),
                onClick = {},
                modifier = Modifier.width(136.dp),
            )
        }
    }
}
