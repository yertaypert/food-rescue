package com.yertaypert.foodrescue.presentation.components
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.yertaypert.foodrescue.presentation.theme.Dimensions
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing

internal enum class EmptyArt { Bag, Search, Upcoming, History, OpenBox, Completed, Bell, Address, Missing }

@Composable
internal fun EmptyState(
    title: String,
    message: String?,
    art: EmptyArt,
    action: (@Composable () -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.md, horizontal = Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Illustration(art)
        Text(title, style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        if (message != null) Text(message, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

// Shared pieces of the illustrations, in a 120 by 88 viewport.
private fun path(data: String) = PathParser().parsePathString(data).toPath()
private val backdrop = path("M15 57 Q5 27 38 17 C67 3 111 13 106 49 Q102 79 64 80 Q24 82 15 57")
private val sparks = path("M22 17 L24 23 L30 25 L24 27 L22 33 L20 27 L14 25 L20 23 Z M99 49 L101 54 L106 56 L101 58 L99 63 L97 58 L92 56 L97 54 Z")
private val handle = path("M43 39 V26 A14 14 0 0 1 71 26 V39 H66 V26 A9 9 0 0 0 48 26 V39 Z")
private val bag = path("M35 31 H79 L84 66 Q85 73 78 73 H36 Q29 73 30 66 Z")
private val leaf = path("M45 57 Q42 40 70 41 Q70 64 50 60 L63 47 Z")
private val check = path("M69 58 L73 54 L79 60 L90 48 L94 52 L79 68 Z")
private val box = path("M31 41 L61 32 L90 41 V66 L61 77 L31 66 Z")
private val lid = path("M31 41 L61 51 L90 41 L98 29 L68 21 L61 32 L53 21 L23 29 Z")
private val receipt = path("M35 15 H80 V74 L72 69 L65 74 L57 69 L50 74 L42 69 L35 74 Z")
private val lines = path("M43 26 H71 V30 H43 Z M43 36 H66 V40 H43 Z M43 46 H58 V50 H43 Z")
private val bell = path("M32 61 Q40 54 40 39 Q40 19 60 19 Q80 19 80 39 Q80 54 88 61 Q91 67 84 67 H36 Q29 67 32 61")
private val shop = path("M30 40 H78 V72 H30 Z M25 40 L33 24 H75 L83 40 Z")
private val pin = path("M82 57 C76 49 64 38 64 28 A18 18 0 0 1 100 28 C100 38 88 49 82 57")
private val question = path("M74 53 C74 42 92 42 91 53 Q91 57 85 60 V62 H80 V58 Q86 55 86 53 C86 48 79 49 79 53 Z M80 64 H85 V69 H80 Z")

@Composable
private fun Illustration(art: EmptyArt) {
    val colors = MaterialTheme.colorScheme
    val orange = colors.primary
    val green = colors.tertiary
    val paper = colors.onPrimary
    Canvas(Modifier.width(Dimensions.illustration).aspectRatio(120f / 88f)) {
        scale(size.width / 120f, pivot = Offset.Zero) {
            drawPath(backdrop, colors.primaryContainer)
            drawPath(sparks, green)
            drawCircle(green, 2.5f, Offset(27f, 68f))
            when (art) {
                EmptyArt.Bag, EmptyArt.Upcoming, EmptyArt.Missing -> {
                    drawPath(handle, orange)
                    drawPath(bag, orange)
                    drawPath(leaf, paper)
                    if (art == EmptyArt.Upcoming || art == EmptyArt.Missing) {
                        drawCircle(green, 18f, Offset(82f, 57f))
                        if (art == EmptyArt.Missing) drawPath(question, colors.onTertiary)
                        else {
                            drawLine(colors.onTertiary, Offset(82f, 46f), Offset(82f, 58f), 4f)
                            drawLine(colors.onTertiary, Offset(81f, 56f), Offset(90f, 62f), 4f)
                        }
                    }
                }
                EmptyArt.Search -> {
                    drawLine(green, Offset(70f, 55f), Offset(91f, 75f), 10f)
                    drawCircle(green, 29f, Offset(54f, 40f))
                    drawCircle(colors.surface, 23f, Offset(54f, 40f))
                    drawCircle(orange, 12f, Offset(52f, 44f))
                    drawLine(green, Offset(52f, 33f), Offset(60f, 26f), 5f)
                }
                EmptyArt.History, EmptyArt.Completed, EmptyArt.OpenBox -> {
                    if (art == EmptyArt.History) {
                        drawPath(receipt, orange)
                        drawPath(lines, paper)
                    } else {
                        drawPath(box, orange)
                        drawLine(paper, Offset(61f, 51f), Offset(61f, 76f), 2f)
                        if (art == EmptyArt.OpenBox) drawPath(lid, colors.secondary)
                        else drawLine(paper, Offset(32f, 41f), Offset(61f, 51f), 2f)
                    }
                    if (art != EmptyArt.OpenBox) {
                        drawCircle(green, 18f, Offset(82f, 58f))
                        drawPath(check, colors.onTertiary)
                    }
                }
                EmptyArt.Bell -> {
                    drawCircle(green, 8f, Offset(60f, 68f))
                    drawCircle(orange, 6f, Offset(60f, 18f))
                    drawPath(bell, orange)
                    drawCircle(colors.surface, 12f, Offset(78f, 26f))
                    drawCircle(green, 9f, Offset(78f, 26f))
                }
                EmptyArt.Address -> {
                    drawPath(shop, orange)
                    drawLine(paper, Offset(32f, 40f), Offset(74f, 40f), 4f)
                    drawLine(paper, Offset(46f, 49f), Offset(46f, 72f), 14f)
                    drawPath(pin, green)
                    drawCircle(colors.onTertiary, 7f, Offset(82f, 28f))
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun EmptyStatePreview() {
    FoodRescueTheme {
        EmptyState(stringResource(R.string.feed_no_listings_title), stringResource(R.string.feed_no_listings_body), EmptyArt.Bag)
    }
}
