package com.senjya.android.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.senjya.android.core.ui.R
import com.senjya.android.core.ui.theme.OutfitFontFamily
import com.senjya.android.core.ui.theme.SenjyaTheme

enum class SenjyaLogoLayout {
    HORIZONTAL,
    STACKED,
}

@Composable
fun SenjyaLogo(
    modifier: Modifier = Modifier,
    layout: SenjyaLogoLayout = SenjyaLogoLayout.HORIZONTAL,
    markSize: Dp = if (layout == SenjyaLogoLayout.STACKED) 64.dp else 32.dp,
    showWordmark: Boolean = true,
) {
    val wordmarkColor = MaterialTheme.colorScheme.onBackground
    val markDescription = if (showWordmark) null else "senjya"
    when (layout) {
        SenjyaLogoLayout.HORIZONTAL ->
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(markSize * 0.24f),
            ) {
                Image(
                    painter = painterResource(R.drawable.senjya_logo_mark),
                    contentDescription = markDescription,
                    modifier = Modifier.size(markSize),
                )
                if (showWordmark) {
                    Text(
                        text = "senjya",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (markSize.value * 0.72f).sp,
                        letterSpacing = (-0.01).em,
                        maxLines = 1,
                        color = wordmarkColor,
                    )
                }
            }

        SenjyaLogoLayout.STACKED ->
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(markSize * 0.15f),
            ) {
                Image(
                    painter = painterResource(R.drawable.senjya_logo_mark),
                    contentDescription = markDescription,
                    modifier = Modifier.size(markSize),
                )
                if (showWordmark) {
                    Text(
                        text = "senjya",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (markSize.value * 0.36f).sp,
                        letterSpacing = (-0.01).em,
                        maxLines = 1,
                        color = wordmarkColor,
                    )
                }
            }
    }
}

@Preview(showBackground = true)
@Composable
private fun SenjyaLogoDarkPreview() {
    SenjyaTheme(darkTheme = true) {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                SenjyaLogo(layout = SenjyaLogoLayout.HORIZONTAL)
                SenjyaLogo(layout = SenjyaLogoLayout.STACKED)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SenjyaLogoLightPreview() {
    SenjyaTheme(darkTheme = false) {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                SenjyaLogo(layout = SenjyaLogoLayout.HORIZONTAL)
                SenjyaLogo(layout = SenjyaLogoLayout.STACKED)
            }
        }
    }
}
