package com.yertaypert.foodrescue.presentation.components
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R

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
            SheetHeader(stringResource(R.string.auth_choice_title), stringResource(R.string.common_close), onDismiss,
                subtitle = stringResource(R.string.auth_choice_subtitle))
            AccountTypeOption(
                icon = Icons.Outlined.RamenDining,
                title = stringResource(R.string.auth_choice_seeker_title),
                description = stringResource(R.string.auth_choice_seeker_description),
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = onRegisterUser
            )
            AccountTypeOption(
                icon = Icons.Outlined.Storefront,
                title = stringResource(R.string.auth_choice_business_title),
                description = stringResource(R.string.auth_choice_business_description),
                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                iconColor = MaterialTheme.colorScheme.onTertiaryContainer,
                onClick = onRegisterGiver
            )

            if (showLoginLink) {
                AuthFooter(stringResource(R.string.auth_footer_have_account), stringResource(R.string.common_log_in), onLogin)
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
