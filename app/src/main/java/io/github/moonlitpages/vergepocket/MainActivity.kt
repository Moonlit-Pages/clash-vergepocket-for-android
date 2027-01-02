package io.github.moonlitpages.vergepocket

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.moonlitpages.vergepocket.ui.MainViewModel
import io.github.moonlitpages.vergepocket.ui.Text
import io.github.moonlitpages.vergepocket.ui.VergePocketTheme
import io.github.moonlitpages.vergepocket.ui.i18n.LocalUiLanguage
import io.github.moonlitpages.vergepocket.ui.i18n.UiTranslator
import io.github.moonlitpages.vergepocket.ui.screens.ChatScreen
import io.github.moonlitpages.vergepocket.ui.screens.HomeScreen
import io.github.moonlitpages.vergepocket.ui.screens.ProfileDetailScreen
import io.github.moonlitpages.vergepocket.ui.screens.ProfilesScreen
import io.github.moonlitpages.vergepocket.ui.screens.RegionScreen
import io.github.moonlitpages.vergepocket.ui.screens.SettingsScreen
import io.github.moonlitpages.vergepocket.ui.screens.StrategyScreen
import io.github.moonlitpages.vergepocket.ui.screens.YamlEditorScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Configuration YAML can contain proxy credentials; keep it out of
        // recents thumbnails and screenshots.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            VergePocketTheme {
                VergePocketRoot()
            }
        }
    }
}

private val TOP_LEVEL_ROUTES = setOf("home", "profiles", "strategy", "region", "settings")

@Composable
private fun VergePocketRoot() {
    val vm: MainViewModel = viewModel()
    val state by vm.ui.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute == null || currentRoute in TOP_LEVEL_ROUTES
    val configuration = LocalConfiguration.current
    val uiLanguage = UiTranslator.resolveLanguage(
        state.settings.uiLanguage,
        configuration.locales[0]?.language,
    )
    val startVpn = rememberVpnStart(uiLanguage) { vm.startVpn() }

    val message = state.message
    LaunchedEffect(message, uiLanguage) {
        if (message != null) {
            snackbarHostState.showSnackbar(UiTranslator.translate(message, uiLanguage))
            vm.clearMessage()
        }
    }

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalUiLanguage provides uiLanguage) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                BottomBar(
                    route = currentRoute ?: "home",
                    onSelect = { navigateTop(it) },
                )
            }
        },
    ) { innerPadding ->
        if (!state.bootstrapped) {
            Surface(Modifier.fillMaxSize().padding(innerPadding), color = MaterialTheme.colorScheme.background) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    CircularProgressIndicator()
                    Text(
                        "正在准备本地配置…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }
            }
        } else {
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier.fillMaxSize().padding(innerPadding),
            ) {
                composable("home") {
                    HomeScreen(
                        vm = vm,
                        state = state,
                        onEditActive = { id -> navController.navigate("profile/$id") },
                        onChatActive = { id -> navController.navigate("chat/$id") },
                        onOpenProfiles = { navigateTop("profiles") },
                        onOpenRegion = { navigateTop("region") },
                        onOpenSettings = { navigateTop("settings") },
                        onStartVpn = startVpn,
                    )
                }
                composable("profiles") {
                    ProfilesScreen(
                        vm = vm,
                        state = state,
                        onOpenProfile = { id -> navController.navigate("profile/$id") },
                        onOpenChat = { id -> navController.navigate("chat/$id") },
                    )
                }
                composable("strategy") {
                    StrategyScreen(
                        vm = vm,
                        state = state,
                        onOpenProfiles = { navigateTop("profiles") },
                    )
                }
                composable("region") {
                    RegionScreen(
                        mainVm = vm,
                        state = state,
                        onOpenHome = { navigateTop("home") },
                    )
                }
                composable("settings") {
                    SettingsScreen(vm = vm, state = state)
                }
                composable("profile/{id}") { entry ->
                    val id = entry.arguments?.getString("id")
                    if (id != null) {
                        ProfileDetailScreen(
                            vm = vm,
                            state = state,
                            profileId = id,
                            onBack = { navController.popBackStack() },
                            onOpenChat = { profileId -> navController.navigate("chat/$profileId") },
                            onOpenYaml = { profileId -> navController.navigate("yaml/$profileId") },
                        )
                    }
                }
                composable("yaml/{id}") { entry ->
                    val id = entry.arguments?.getString("id")
                    if (id != null) {
                        YamlEditorScreen(
                            vm = vm,
                            state = state,
                            profileId = id,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
                composable("chat/{id}") { entry ->
                    val id = entry.arguments?.getString("id")
                    if (id != null) {
                        ChatScreen(
                            vm = vm,
                            state = state,
                            profileId = id,
                            onBack = { navController.popBackStack() },
                            onOpenSettings = { navController.navigate("settings") },
                        )
                    }
                }
            }
        }
    }
    }
}

private data class BottomItem(val route: String, val label: String, val icon: ImageVector)

@Composable
private fun BottomBar(route: String, onSelect: (String) -> Unit) {
    val language = LocalUiLanguage.current
    val items = listOf(
        BottomItem("home", "首页", Icons.Default.Home),
        BottomItem("profiles", "配置", Icons.Default.List),
        BottomItem("strategy", "策略", Icons.Default.PlayArrow),
        BottomItem("region", "解锁", Icons.Default.Lock),
        BottomItem("settings", "设置", Icons.Default.Settings),
    )
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        items.forEach { item ->
            NavigationBarItem(
                selected = route == item.route,
                onClick = { onSelect(item.route) },
                icon = { Icon(item.icon, contentDescription = UiTranslator.translate(item.label, language)) },
                label = { Text(item.label) },
            )
        }
    }
}

@Composable
private fun rememberVpnStart(language: String, onGranted: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onGranted()
        } else {
            Toast.makeText(
                context,
                UiTranslator.translate("未授予 VPN 权限，无法启动代理", language),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    return {
        val intent = VpnService.prepare(context)
        if (intent == null) onGranted() else launcher.launch(intent)
    }
}
