package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ArefRuqaaFontFamily
import com.example.ui.theme.SoftGold

/**
 * Reusable decorative Arabic calligraphy brand title for "درب المسلم".
 * Uses the locally bundled Aref Ruqaa calligraphy font with a metallic gold
 * linear gradient (light champagne gold -> warm amber-gold) and a subtle shadow.
 */
@Composable
fun DarbCalligraphyTitle(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 24.sp,
    textAlign: TextAlign? = null
) {
    val metallicGoldBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFFFF4C7), // Light champagne gold highlight
                Color(0xFFF4CF6D), // Classic luminous gold
                Color(0xFFD69A2D)  // Warm metallic amber-gold
            )
        )
    }

    Text(
        text = "درب المسلم",
        textAlign = textAlign,
        maxLines = 1,
        style = TextStyle(
            fontFamily = ArefRuqaaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            lineHeight = fontSize * 1.25f,
            brush = metallicGoldBrush,
            shadow = Shadow(
                color = Color(0x99021C15),
                offset = Offset(0f, 3f),
                blurRadius = 6f
            )
        ),
        modifier = modifier
    )
}

/**
 * Displays the official "درب المسلم" calligraphic icon neatly framed with a subtle gold border.
 */
@Composable
fun DarbBrandIconEmblem(
    size: Dp = 44.dp,
    cornerRadius: Dp = 13.dp,
    borderWidth: Dp = 1.2.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = Color(0xFF023A2D),
        border = BorderStroke(borderWidth, SoftGold.copy(alpha = 0.72f)),
        shadowElevation = 2.dp,
        modifier = modifier.size(size)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_darb_almuslim_logo),
            contentDescription = "شعار درب المسلم",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
