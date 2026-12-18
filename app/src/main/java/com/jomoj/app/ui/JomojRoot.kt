package com.jomoj.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jomoj.app.R
import com.jomoj.app.data.Settings
import com.jomoj.app.security.Biometrics
import com.jomoj.app.ui.clones.ClonesScreen
import com.jomoj.app.ui.detail.CloneDetailScreen
import com.jomoj.app.ui.lock.LockScreen
import com.jomoj.app.ui.onboarding.OnboardingFlow
import com.jomoj.app.ui.picker.AppPickerScreen
import com.jomoj.app.ui.settings.ChangePinScreen
import com.jomoj.app.ui.settings.SettingsScreen
import com.jomoj.app.ui.vault.LockedAppPickerScreen
import com.jomoj.app.ui.vault.VaultScreen

/** Runs an action only after the user has authenticated (PIN or biometrics). */
fun interface AuthGate { fun require(action: () -> Unit) }

val LocalAuthGate = staticCompositionLocalOf { AuthGate { it() } }

enum class Tab { CLONES, VAULT, SETTINGS }

@Composable
fun JomojRoot(vm: JomojViewModel, settings: Settings, onLanguageChanged: () -> Unit) {
    if (!settings.onboardingDone) {
        OnboardingFlow(vm)
        return
    }
    val unlocked by vm.unlocked.collectAsStateWithLifecycle()
    val activity = LocalContext.current as FragmentActivity
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showPin by remember { mutableStateOf(false) }
    val bioTitle = stringResource(R.string.bio_prompt_title)
    val usePin = stringResource(R.string.use_pin)

    val gate = remember(unlocked, settings.biometricEnabled) {
        AuthGate { action ->
            if (vm.unlocked.value) { action(); return@AuthGate }
            pending = action
            if (settings.biometricEnabled && Biometrics.isAvailable(activity)) {
                Biometrics.prompt(activity, bioTitle, usePin,
                    onSuccess = { vm.unlock(); pending?.invoke(); pending = null },
                    onFail = { showPin = true })
            } else showPin = true
        }
    }

    val appLocked = settings.lockAppOnOpen && !unlocked
    LaunchedEffect(appLocked) { if (appLocked) gate.require { } }

    CompositionLocalProvider(LocalAuthGate provides gate) {
        Box(Modifier.fillMaxSize()) {
            if (!appLocked) MainNav(vm, settings, onLanguageChanged)
            if (showPin || appLocked) {
                LockScreen(
                    vm = vm,
                    biometricEnabled = settings.biometricEnabled,
                    onUnlocked = { showPin = false; pending?.invoke(); pending = null },
                    onCancel = if (appLocked) null else ({ showPin = false; pending = null }),
                )
            }
        }
    }
}

@Composable
private fun MainNav(vm: JomojViewModel, settings: Settings, onLanguageChanged: () -> Unit) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    NavHost(nav, startDestination = "main") {
        composable("main") {
            var tab by rememberSaveable { mutableStateOf(Tab.CLONES) }
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = { BottomBar(tab) { tab = it } },
            ) { padding ->
                AnimatedContent(tab, Modifier.padding(padding), label = "tab",
                    transitionSpec = { fadeIn() togetherWith fadeOut() }) { t ->
                    when (t) {
                        Tab.CLONES -> ClonesScreen(vm,
                            onNewClone = { nav.navigate("picker") },
                            onOpenDetail = { nav.navigate("detail/$it") })
                        Tab.VAULT -> VaultScreen(vm, settings,
                            onOpenDetail = { nav.navigate("detail/$it") },
                            onAddLockedApp = { nav.navigate("lockPicker") })
                        Tab.SETTINGS -> SettingsScreen(vm, settings,
                            onChangePin = { nav.navigate("changePin") },
                            onLanguageChanged = onLanguageChanged)
                    }
                }
            }
        }
        composable("picker",
            enterTransition = { slideInHorizontally { it / 3 } + fadeIn() },
            exitTransition = { slideOutHorizontally { it / 3 } + fadeOut() }) {
            AppPickerScreen(vm, snackbar, onBack = { nav.popBackStack() }, onCreated = { nav.popBackStack() })
        }
        composable("lockPicker",
            enterTransition = { slideInHorizontally { it / 3 } + fadeIn() },
            exitTransition = { slideOutHorizontally { it / 3 } + fadeOut() }) {
            LockedAppPickerScreen(vm, onBack = { nav.popBackStack() })
        }
        composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType }),
            enterTransition = { slideInHorizontally { it / 3 } + fadeIn() },
            exitTransition = { slideOutHorizontally { it / 3 } + fadeOut() }) { entry ->
            CloneDetailScreen(vm, entry.arguments?.getLong("id") ?: 0L, snackbar, onBack = { nav.popBackStack() })
        }
        composable("changePin") {
            ChangePinScreen(vm, onDone = { nav.popBackStack() })
        }
    }
}

@Composable
private fun BottomBar(current: Tab, onSelect: (Tab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = androidx.compose.ui.unit.Dp(0f)) {
        val items = listOf(
            Triple(Tab.CLONES, R.string.tab_clones, Icons.Filled.GridView to Icons.Outlined.GridView),
            Triple(Tab.VAULT, R.string.tab_vault, Icons.Filled.Lock to Icons.Outlined.Lock),
            Triple(Tab.SETTINGS, R.string.tab_settings, Icons.Filled.Settings to Icons.Outlined.Settings),
        )
        items.forEach { (tab, label, icons) ->
            val selected = tab == current
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = { Icon(if (selected) icons.first else icons.second, null) },
                label = { Text(stringResource(label)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}
