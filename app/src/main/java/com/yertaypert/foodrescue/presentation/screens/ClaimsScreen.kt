package com.yertaypert.foodrescue.presentation.screens

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.model.Claim
import com.yertaypert.foodrescue.presentation.components.EmptyState
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val claimedAtPattern = "MMM d, HH:mm"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClaimsScreen(
    uiState: ClaimsUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPickedUpChange: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var claimPendingDelete by remember { mutableStateOf<Claim?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("My claims") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            ClaimsUiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            is ClaimsUiState.Error -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(Spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = uiState.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Button(
                    onClick = onRetry,
                    modifier = Modifier.padding(top = Spacing.md)
                ) {
                    Text("Try again")
                }
            }

            is ClaimsUiState.Success -> if (uiState.claims.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "No claims yet",
                        message = "Claim a listing from the feed and it will show up here.",
                        icon = Icons.Outlined.Checklist
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.padding(innerPadding),
                    contentPadding = PaddingValues(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    items(uiState.claims, key = { it.id }) { claim ->
                        ClaimCard(
                            claim = claim,
                            onPickedUpChange = { onPickedUpChange(claim.id, it) },
                            onDeleteClick = { claimPendingDelete = claim }
                        )
                    }
                }
            }
        }
    }

    claimPendingDelete?.let { claim ->
        AlertDialog(
            onDismissRequest = { claimPendingDelete = null },
            title = { Text("Remove claim?") },
            text = {
                Text("\"${claim.title}\" will be removed from your claims. You can claim it again later.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(claim.id)
                        claimPendingDelete = null
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { claimPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ClaimCard(
    claim: Claim,
    onPickedUpChange: (Boolean) -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = claim.pickedUp,
                onCheckedChange = onPickedUpChange
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Text(
                    text = claim.title.ifBlank { "Listing #${claim.listingId}" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (claim.pickedUp) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (claim.giverName.isNotBlank()) {
                    Text(
                        text = claim.giverName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = claim.claimedAtLabel(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Remove claim",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ClaimsRoute(
    onBack: () -> Unit,
    viewModel: ClaimsViewModel = hiltViewModel()
) {
    TrackScreenView("claims")
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ClaimsScreen(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::onRetry,
        onPickedUpChange = viewModel::onPickedUpChange,
        onDelete = viewModel::onDelete
    )
}

private fun Claim.claimedAtLabel(): String {
    val millis = claimedAtMillis ?: return "Just claimed"
    val claimedAt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val formatter = DateTimeFormatter.ofPattern(claimedAtPattern, Locale.getDefault())
    return "Claimed ${formatter.format(claimedAt)}"
}

@Composable
private fun ClaimsPreviewContent(state: ClaimsUiState) {
    FoodRescueTheme {
        ClaimsScreen(
            uiState = state,
            onBack = {},
            onRetry = {},
            onPickedUpChange = { _, _ -> },
            onDelete = {}
        )
    }
}

private val previewClaims = listOf(
    Claim(
        id = "1",
        listingId = 1,
        title = "Fresh croissants",
        giverName = "Golden Crumb Bakery",
        claimedAtMillis = 1_763_600_000_000
    ),
    Claim(
        id = "2",
        listingId = 2,
        title = "Vegetable curry",
        giverName = "Aidana's Kitchen",
        pickedUp = true,
        claimedAtMillis = 1_763_500_000_000
    )
)

@Preview(showBackground = true)
@Composable
private fun ClaimsScreenPreview() {
    ClaimsPreviewContent(ClaimsUiState.Success(previewClaims))
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ClaimsScreenDarkPreview() {
    ClaimsPreviewContent(ClaimsUiState.Success(previewClaims))
}

@Preview(showBackground = true)
@Composable
private fun ClaimsScreenEmptyPreview() {
    ClaimsPreviewContent(ClaimsUiState.Success(emptyList()))
}

@Preview(showBackground = true)
@Composable
private fun ClaimsScreenLoadingPreview() {
    ClaimsPreviewContent(ClaimsUiState.Loading)
}

@Preview(showBackground = true)
@Composable
private fun ClaimsScreenErrorPreview() {
    ClaimsPreviewContent(ClaimsUiState.Error("Could not load your claims. Please try again."))
}
