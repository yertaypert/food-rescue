package com.yertaypert.foodrescue.presentation
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yertaypert.foodrescue.presentation.screens.BusinessSignUpRoute
import com.yertaypert.foodrescue.presentation.screens.ClaimsRoute
import com.yertaypert.foodrescue.presentation.screens.DetailRoute
import com.yertaypert.foodrescue.presentation.screens.EditListingRoute
import com.yertaypert.foodrescue.presentation.screens.EditProfileRoute
import com.yertaypert.foodrescue.presentation.screens.FeedRoute
import com.yertaypert.foodrescue.presentation.screens.FeedViewModel
import com.yertaypert.foodrescue.presentation.screens.LoginRoute
import com.yertaypert.foodrescue.presentation.screens.MyListingsRoute
import com.yertaypert.foodrescue.presentation.screens.MyListingsViewModel
import com.yertaypert.foodrescue.presentation.screens.NewListingRoute
import com.yertaypert.foodrescue.presentation.screens.NotificationsRoute
import com.yertaypert.foodrescue.presentation.screens.NotificationsUiState
import com.yertaypert.foodrescue.presentation.screens.NotificationsViewModel
import com.yertaypert.foodrescue.presentation.screens.ProfileRoute
import com.yertaypert.foodrescue.presentation.screens.ProfileViewModel
import com.yertaypert.foodrescue.presentation.screens.SettingsRoute
import com.yertaypert.foodrescue.presentation.screens.SignUpRoute
import com.yertaypert.foodrescue.presentation.theme.FadeMillis
import com.yertaypert.foodrescue.presentation.theme.MoveMillis
import com.yertaypert.foodrescue.presentation.util.rememberNotificationPermissionRequest

object Routes {
    const val FEED = "feed"
    const val DETAIL = "detail/{listingId}"
    const val LOGIN = "login"
    const val SIGNUP_USER = "signup_user"
    const val SIGNUP_GIVER = "signup_giver"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"
    const val EDIT_PROFILE = "edit_profile"
    const val SETTINGS = "settings"
    const val CLAIMS = "claims"
    const val MY_LISTINGS = "my_listings"
    const val EDIT_LISTING = "edit_listing/{listingId}"
    const val NEW_LISTING = "new_listing"
    const val EXISTING_PICKUPS = "existing_pickups"
    fun editListing(id: String) = EDIT_LISTING.replace("{listingId}", android.net.Uri.encode(id))
    fun detail(id: String) = "detail/$id"
}

data class NotificationTarget(val uid: String, val tab: String)

@Composable
fun AppNavHost(target: NotificationTarget?, onNotificationHandled: () -> Unit) {
    val navController = rememberNavController()
    val sessionViewModel: SessionViewModel = hiltViewModel()
    LifecycleStartEffect(sessionViewModel) {
        sessionViewModel.setForeground(true)
        onStopOrDispose { sessionViewModel.setForeground(false) }
    }
    val session by sessionViewModel.state.collectAsStateWithLifecycle()
    val pushTokenViewModel: PushTokenViewModel = hiltViewModel()
    val requestNotificationPermission = rememberNotificationPermissionRequest()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val isBusiness = session.access == AccountAccess.Business

    val inbox: NotificationsViewModel = hiltViewModel()
    LaunchedEffect(session) { inbox.setAccount(session) }
    val history by inbox.state.collectAsStateWithLifecycle()
    val inboxState = history.takeIf { it.session == session } ?: NotificationsUiState(session)
    val hasAccountRole = isBusiness || session.access == AccountAccess.Regular

    fun openTab(tab: String) {
        if (navController.currentDestination?.route == tab) return
        if (tab == Routes.FEED && navController.popBackStack(Routes.FEED, inclusive = false)) return
        navController.navigate(tab) {
            popUpTo(Routes.FEED)
            launchSingleTop = true
        }
    }

    fun openActivity() {
        if (sessionViewModel.isSignedIn()) openTab(Routes.CLAIMS)
        else navController.navigate(Routes.LOGIN) { launchSingleTop = true }
    }

    fun onAuthenticated() {
        pushTokenViewModel.syncToken()
        requestNotificationPermission()
        if (!navController.popBackStack(Routes.DETAIL, inclusive = false)) openTab(Routes.FEED)
    }

    LaunchedEffect(route, session, target) {
        if (session.access == AccountAccess.Loading) return@LaunchedEffect
        if (target != null) {
            onNotificationHandled()
            val allowed = when (session.access) {
                AccountAccess.Business -> Routes.MY_LISTINGS
                AccountAccess.Regular -> Routes.CLAIMS
                else -> null
            }
            if (session.uid == target.uid && target.tab == allowed) {
                openTab(target.tab)
                return@LaunchedEffect
            }
        }
        val businessRoute = route in setOf(Routes.MY_LISTINGS, Routes.NEW_LISTING, Routes.EDIT_LISTING, Routes.EXISTING_PICKUPS)
        if ((businessRoute && !isBusiness) ||
            (route == Routes.CLAIMS && (session.uid == null || isBusiness)) ||
            (route in setOf(Routes.PROFILE, Routes.SETTINGS) && session.uid == null) ||
            (route in setOf(Routes.NOTIFICATIONS, Routes.EDIT_PROFILE) && !hasAccountRole)
        ) {
            openTab(Routes.FEED)
        }
    }

    val tabs = setOf(Routes.FEED, Routes.CLAIMS, Routes.MY_LISTINGS)
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (route in tabs) {
                NavigationBar {
                    NavigationBarItem(
                        selected = route == Routes.FEED,
                        onClick = { openTab(Routes.FEED) },
                        icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_feed)) }
                    )
                    if (isBusiness) {
                        NavigationBarItem(
                            selected = route == Routes.MY_LISTINGS,
                            onClick = { openTab(Routes.MY_LISTINGS) },
                            icon = { Icon(Icons.Outlined.Storefront, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_my_listings)) }
                        )
                    } else {
                        NavigationBarItem(
                            selected = route == Routes.CLAIMS,
                            onClick = ::openActivity,
                            icon = { Icon(Icons.Outlined.Checklist, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_activity)) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.FEED,
            enterTransition = {
                val fade = fadeIn(tween(FadeMillis))
                if (initialState.destination.route in tabs && targetState.destination.route in tabs) fade
                else fade + slideInHorizontally(tween(MoveMillis)) { it / 14 }
            },
            exitTransition = { fadeOut(tween(FadeMillis)) },
            popEnterTransition = { fadeIn(tween(FadeMillis)) },
            popExitTransition = {
                val fade = fadeOut(tween(FadeMillis))
                if (initialState.destination.route in tabs && targetState.destination.route in tabs) fade
                else fade + slideOutHorizontally(tween(MoveMillis)) { it / 14 }
            },
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            composable(Routes.FEED) {
                FeedRoute(
                    onListingClick = { id -> navController.navigate(Routes.detail(id)) },
                    onProfileClick = {
                        val destination = if (sessionViewModel.isSignedIn()) Routes.PROFILE else Routes.LOGIN
                        navController.navigate(destination)
                    },
                    accountId = session.uid,
                    unreadCount = if (hasAccountRole) inboxState.unreadIds.size else null,
                    onNotificationsClick = {
                        navController.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true }
                    }
                )
            }
            composable(Routes.NOTIFICATIONS) {
                if (hasAccountRole) NotificationsRoute(inboxState, inbox,
                    onBack = { navController.popBackStack() },
                    onOpen = { id ->
                        navController.navigate(if (isBusiness) Routes.MY_LISTINGS else Routes.CLAIMS)
                        navController.currentBackStackEntry?.savedStateHandle?.set("inboxTarget", id)
                    })
            }
            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("listingId") { type = NavType.StringType })
            ) { detailEntry ->
                val feedEntry = remember(detailEntry) { navController.getBackStackEntry(Routes.FEED) }
                val feedViewModel: FeedViewModel = hiltViewModel(feedEntry)
                DetailRoute(
                    feedViewModel = feedViewModel,
                    access = session.access,
                    userId = session.uid,
                    onRetryAccess = sessionViewModel::retryAccountAccess,
                    onViewPickup = { id ->
                        if (isBusiness) navController.navigate(Routes.EXISTING_PICKUPS)
                        else openTab(Routes.CLAIMS)
                        navController.currentBackStackEntry?.savedStateHandle?.set("openPickup", id)
                    },
                    onBack = { navController.popBackStack() },
                    onLogin = { navController.navigate(Routes.LOGIN) },
                    onRegisterUser = { navController.navigate(Routes.SIGNUP_USER) },
                    onRegisterGiver = { navController.navigate(Routes.SIGNUP_GIVER) }
                )
            }
            composable(Routes.LOGIN) {
                LoginRoute(
                    onBack = { navController.popBackStack() },
                    onRegisterUser = { navController.navigate(Routes.SIGNUP_USER) { launchSingleTop = true } },
                    onRegisterGiver = { navController.navigate(Routes.SIGNUP_GIVER) { launchSingleTop = true } },
                    onSignedIn = ::onAuthenticated
                )
            }
            composable(Routes.SIGNUP_USER) {
                SignUpRoute(
                    onBack = { navController.popBackStack() },
                    onLogin = {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.SIGNUP_USER) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onAccountCreated = ::onAuthenticated
                )
            }
            composable(Routes.SIGNUP_GIVER) {
                BusinessSignUpRoute(
                    onBack = { navController.popBackStack() },
                    onLogin = {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.SIGNUP_GIVER) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onAccountCreated = ::onAuthenticated
                )
            }
            composable(Routes.PROFILE) { profileEntry ->
                val feedEntry = remember(profileEntry) { navController.getBackStackEntry(Routes.FEED) }
                session.uid?.let { uid ->
                    key(uid) {
                        ProfileRoute(uid, isBusiness, session.approved,
                            hasAccountRole = hasAccountRole,
                            unreadCount = inboxState.unreadIds.size,
                            feed = hiltViewModel(feedEntry),
                            onBack = { navController.popBackStack() },
                            onEdit = { navController.navigate(Routes.EDIT_PROFILE) { launchSingleTop = true } },
                            onPickups = { navController.navigate(if (isBusiness) Routes.MY_LISTINGS else Routes.CLAIMS) },
                            onInbox = { navController.navigate(Routes.NOTIFICATIONS) },
                            onSettings = { navController.navigate(Routes.SETTINGS) },
                            onSignedOut = { openTab(Routes.FEED) })
                    }
                }
            }
            composable(Routes.EDIT_PROFILE) { editor ->
                val profileEntry = remember(editor) { navController.getBackStackEntry(Routes.PROFILE) }
                session.uid?.let { uid ->
                    if (hasAccountRole) key(uid, isBusiness, session.approved) {
                        EditProfileRoute(
                            profile = hiltViewModel<ProfileViewModel>(profileEntry, key = uid),
                            viewModel = hiltViewModel(editor, key = "$uid:$isBusiness:${session.approved}"),
                            business = isBusiness, approved = session.approved,
                            onBack = { navController.popBackStack() })
                    }
                }
            }
            composable(Routes.SETTINGS) { settings ->
                session.uid?.let { uid ->
                    key(uid) {
                        SettingsRoute(hiltViewModel(settings, key = uid)) { navController.popBackStack() }
                    }
                }
            }
            composable(Routes.MY_LISTINGS) { listingsEntry ->
                if (isBusiness && session.uid != null) {
                    val viewModel: MyListingsViewModel = hiltViewModel(listingsEntry, key = session.uid)
                    MyListingsRoute(
                        targetId = listingsEntry.savedStateHandle["inboxTarget"],
                        userId = requireNotNull(session.uid),
                        onEditListing = { navController.navigate(Routes.editListing(it.id)) },
                        onNewListing = {
                            viewModel.resetEditor()
                            navController.navigate(Routes.NEW_LISTING)
                        },
                        onExistingPickups = { navController.navigate(Routes.EXISTING_PICKUPS) },
                        viewModel = viewModel
                    )
                }
            }
            composable(Routes.EDIT_LISTING,
                arguments = listOf(navArgument("listingId") { type = NavType.StringType })
            ) { entry ->
                if (isBusiness && session.uid != null) {
                    EditListingRoute(hiltViewModel(entry, key = session.uid)) { navController.popBackStack() }
                }
            }
            composable(Routes.NEW_LISTING) { editorEntry ->
                if (isBusiness && session.uid != null) {
                    val listingsEntry = remember(editorEntry) { navController.getBackStackEntry(Routes.MY_LISTINGS) }
                    NewListingRoute(userId = requireNotNull(session.uid), onBack = { navController.popBackStack() },
                        viewModel = hiltViewModel(listingsEntry, key = session.uid))
                }
            }
            composable(Routes.CLAIMS) { claimsEntry ->
                if (session.uid != null && session.access != AccountAccess.Loading && !isBusiness) {
                    ClaimsRoute(onBrowse = { openTab(Routes.FEED) },
                        targetId = claimsEntry.savedStateHandle["inboxTarget"],
                        openPickupId = claimsEntry.savedStateHandle["openPickup"],
                        viewModel = hiltViewModel(claimsEntry, key = session.uid))
                }
            }
            composable(Routes.EXISTING_PICKUPS) { existingEntry ->
                if (isBusiness) ClaimsRoute(
                    openPickupId = existingEntry.savedStateHandle["openPickup"],
                    onBrowse = { openTab(Routes.FEED) },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
