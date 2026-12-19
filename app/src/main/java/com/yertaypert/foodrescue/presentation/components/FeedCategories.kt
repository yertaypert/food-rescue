package com.yertaypert.foodrescue.presentation.components
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.displayLabel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.presentation.theme.FadeMillis
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing

internal val categoryArtHeight = 60.dp

@Composable
internal fun FeedCategories(compact: Boolean, selected: Category?, onSelect: (Category) -> Unit) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        modifier = Modifier.fillMaxWidth().background(colors.background)
            .testTag(if (compact) "category_chips" else "category_tiles"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        contentPadding = PaddingValues(vertical = Spacing.xs)
    ) {
        items(Category.entries, key = { it.name }) { category ->
            val active = selected == category
            val shape = if (compact) CircleShape else MaterialTheme.shapes.large
            val fill = animateColorAsState(when {
                active -> colors.primary.copy(alpha = 0.16f).compositeOver(colors.surface)
                compact -> colors.surfaceContainerHigh
                else -> colors.surface
            }, tween(FadeMillis), label = "Category").value
            Column(
                modifier = Modifier.widthIn(min = 80.dp).heightIn(min = 48.dp)
                    .clip(shape).background(fill)
                    .then(if (active) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                    .selectable(active, role = Role.Button) { onSelect(category) }
                    .padding(Spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (!compact) {
                    Image(painterResource(category.illustration), null,
                        Modifier.width(64.dp).height(categoryArtHeight))
                }
                Text(category.displayLabel(), style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurface,
                    maxLines = 1)
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun FeedCategoriesPreview() {
    FoodRescueTheme {
        Column {
            FeedCategories(false, Category.Produce) {}
            FeedCategories(true, Category.Produce) {}
        }
    }
}
