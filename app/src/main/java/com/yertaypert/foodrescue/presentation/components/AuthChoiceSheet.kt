package com.yertaypert.foodrescue.presentation.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RamenDining
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing

@Composable
fun AuthChoiceSheet(
    onDismiss: () -> Unit,
    onRegisterUser: () -> Unit,
    onRegisterGiver: () -> Unit,
    onLogin: () -> Unit,
    showLoginLink: Boolean = true
) {
    FoodRescueBottomSheet(onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md).padding(bottom = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            SheetHeader("How will you use Food Rescue?", "Close", onDismiss,
                subtitle = "This decides what your account can do. You can't switch later without a new account.")
            AccountTypeOption(
                icon = Icons.Outlined.RamenDining,
                title = "I want to find food",
                description = "Browse and claim nearby surplus listings",
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = onRegisterUser
            )
            AccountTypeOption(
                icon = Icons.Outlined.Storefront,
                title = "I have food to give",
                description = "For registered restaurants, cafes & stores",
                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                iconColor = MaterialTheme.colorScheme.onTertiaryContainer,
                onClick = onRegisterGiver
            )

            if (showLoginLink) {
                AuthFooter("Already have an account? ", "Log in", onLogin)
            }
        }
    }
}

@Preview
@Composable
private fun AuthChoiceSheetPreview() {
    FoodRescueTheme {
        AuthChoiceSheet(onDismiss = {}, onRegisterUser = {}, onRegisterGiver = {}, onLogin = {})
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AuthChoiceSheetDarkPreview() {
    FoodRescueTheme {
        AuthChoiceSheet(onDismiss = {}, onRegisterUser = {}, onRegisterGiver = {}, onLogin = {})
    }
}