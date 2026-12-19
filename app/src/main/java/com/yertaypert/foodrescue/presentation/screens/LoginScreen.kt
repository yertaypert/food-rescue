package com.yertaypert.foodrescue.presentation.screens
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.presentation.util.asString

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.presentation.components.AuthChoiceSheet
import com.yertaypert.foodrescue.presentation.components.AuthFooter
import com.yertaypert.foodrescue.presentation.components.AuthHeader
import com.yertaypert.foodrescue.presentation.components.AuthSubmitButton
import com.yertaypert.foodrescue.presentation.components.FormErrorText
import com.yertaypert.foodrescue.presentation.components.FormTextField
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    uiState: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    onForgotPassword: () -> Unit,
    onShowAuthDialog: () -> Unit,
    onDismissAuthDialog: () -> Unit,
    onRegisterUser: () -> Unit,
    onRegisterGiver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val statusRequester = remember { BringIntoViewRequester() }
    fun submitForm() {
        focusManager.clearFocus()
        keyboard?.hide()
        onSubmit()
    }
    fun forgotPassword() {
        focusManager.clearFocus()
        keyboard?.hide()
        onForgotPassword()
    }
    LaunchedEffect(uiState.submitError, uiState.resetEmailMessage) {
        if (uiState.submitError != null || uiState.resetEmailMessage != null) {
            keyboard?.hide()
            withFrameNanos { }
            statusRequester.bringIntoView()
        }
    }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.login_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            AuthHeader(
                icon = Icons.Outlined.Eco,
                subtitle = stringResource(R.string.login_subtitle),
                modifier = Modifier.padding(vertical = Spacing.md)
            )

            FormTextField(
                label = stringResource(R.string.common_email),
                value = uiState.email,
                onValueChange = onEmailChange,
                placeholder = stringResource(R.string.login_email_placeholder),
                errorText = uiState.emailError,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            )

            FormTextField(
                label = stringResource(R.string.common_password),
                value = uiState.password,
                onValueChange = onPasswordChange,
                isPassword = true,
                errorText = uiState.passwordError,
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(onDone = { submitForm() })
            )

            if (uiState.submitError != null || uiState.resetEmailMessage != null) {
                Column(
                    modifier = Modifier.bringIntoViewRequester(statusRequester),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    FormErrorText(uiState.submitError)
                    if (uiState.resetEmailMessage != null) {
                        Text(
                            text = uiState.resetEmailMessage?.asString().orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            TextButton(
                onClick = ::forgotPassword,
                enabled = !uiState.isSendingReset && !uiState.isSubmitting,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    text = if (uiState.isSendingReset) {
                        stringResource(R.string.login_forgot_sending)
                    } else {
                        stringResource(R.string.login_forgot)
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }

            AuthSubmitButton(
                text = stringResource(R.string.common_log_in),
                isLoading = uiState.isSubmitting,
                onClick = ::submitForm,
                modifier = Modifier.fillMaxWidth()
            )

            AuthFooter(
                prompt = stringResource(R.string.login_prompt),
                actionText = stringResource(R.string.login_create_account),
                onActionClick = onShowAuthDialog
            )
        }
    }

    if (uiState.isAuthDialogVisible) {
        AuthChoiceSheet(
            onDismiss = onDismissAuthDialog,
            onRegisterUser = {
                onDismissAuthDialog()
                onRegisterUser()
            },
            onRegisterGiver = {
                onDismissAuthDialog()
                onRegisterGiver()
            },
            onLogin = onDismissAuthDialog,
            showLoginLink = false
        )
    }
}

@Composable
fun LoginRoute(
    onBack: () -> Unit,
    onRegisterUser: () -> Unit,
    onRegisterGiver: () -> Unit,
    onSignedIn: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    TrackScreenView("login")
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isSignedIn) {
        if (uiState.isSignedIn) {
            viewModel.consumeSignInSuccess()
            onSignedIn()
        }
    }

    LoginScreen(
        uiState = uiState,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onSubmit = viewModel::onSubmit,
        onBack = onBack,
        onForgotPassword = viewModel::onForgotPassword,
        onShowAuthDialog = viewModel::onShowAuthDialog,
        onDismissAuthDialog = viewModel::onDismissAuthDialog,
        onRegisterUser = onRegisterUser,
        onRegisterGiver = onRegisterGiver
    )
}

private fun previewLoginScreen(state: LoginUiState = LoginUiState()): @Composable () -> Unit = {
    FoodRescueTheme {
        LoginScreen(
            uiState = state,
            onEmailChange = {},
            onPasswordChange = {},
            onSubmit = {},
            onBack = {},
            onForgotPassword = {},
            onShowAuthDialog = {},
            onDismissAuthDialog = {},
            onRegisterUser = {},
            onRegisterGiver = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginScreenPreview() = previewLoginScreen()()

@Preview(showBackground = true)
@Composable
private fun LoginScreenErrorPreview() =
    previewLoginScreen(LoginUiState(submitError = UiText.res(R.string.auth_error_invalid_credentials)))()

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LoginScreenDarkPreview() = previewLoginScreen()()
