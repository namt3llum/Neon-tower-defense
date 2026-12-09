package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.AudioSettings
import com.example.audio.BastionAudioManager
import com.example.data.BastionDatabase
import com.example.data.MatchRepository
import com.example.game.model.BattleMap
import com.example.ui.BastionViewModel
import com.example.ui.battle.BattleScreen
import com.example.ui.chronicle.ChronicleScreen
import com.example.ui.codex.CodexScreen
import com.example.ui.home.WarRoomScreen
import com.example.ui.theme.BastionDuelTheme
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.OnGoldDark
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SovereignGold

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        val database = BastionDatabase.getInstance(applicationContext)
        val repository = MatchRepository(database.matchRecordDao())

        setContent {
            BastionDuelTheme {
                val vm: BastionViewModel = viewModel(
                    factory = BastionViewModel.Factory.withAudioFactory(repository) {
                        BastionAudioManager(applicationContext)
                    }
                )
                BastionDuelApp(viewModel = vm)
            }
        }
    }
}

private enum class HomeTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    WAR_ROOM(R.string.nav_battle, Icons.Filled.Shield, Icons.Outlined.Shield, "nav_war_room"),
    CODEX(R.string.nav_codex, Icons.Filled.AutoStories, Icons.Outlined.AutoStories, "nav_codex"),
    CHRONICLE(R.string.nav_chronicle, Icons.Filled.History, Icons.Outlined.History, "nav_chronicle")
}

@Composable
private fun BastionDuelApp(viewModel: BastionViewModel) {
    val battleState by viewModel.battleState.collectAsStateWithLifecycle()
    val audioSettings by viewModel.audioSettings.collectAsStateWithLifecycle()
    val careerStats by viewModel.careerStats.collectAsStateWithLifecycle()
    val matchHistory by viewModel.matchHistory.collectAsStateWithLifecycle()
    val selectedMap by viewModel.selectedMap.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(HomeTab.WAR_ROOM) }

    // Auto-pause any active unfinished battle and manage procedural audio on background/foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.setPaused(true)
                    viewModel.onAppPaused()
                }

                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onAppResumed()
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val activeBattle = battleState
    if (activeBattle != null) {
        BattleScreen(
            state = activeBattle,
            onPlotTapped = viewModel::selectPlot,
            onPreviewTower = viewModel::previewTower,
            onBuildTower = viewModel::buildTowerOnSelectedPlot,
            onUpgradeTower = viewModel::upgradeSelectedTower,
            onSellTower = viewModel::sellSelectedTower,
            onCycleTargeting = viewModel::cycleSelectedTowerTargeting,
            onSummonTroop = viewModel::summonTroop,
            onActivatePower = viewModel::activatePower,
            onToggleSpeed = viewModel::toggleSpeed,
            onSetPaused = viewModel::setPaused,
            onRestart = viewModel::restartMatch,
            onExitToWarRoom = viewModel::exitMatch,
            audioSettings = audioSettings,
            onToggleMusic = viewModel::toggleMusic,
            onToggleSfx = viewModel::toggleSfx
        )
        return
    }

    // Adaptive layout: NavigationRail on expanded screens/tablets, NavigationBar on phones
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(containerColor = SlateSurface) {
                    HomeTab.entries.forEach { tab ->
                        val isSelected = tab == activeTab
                        NavigationRailItem(
                            selected = isSelected,
                            onClick = { activeTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = OnGoldDark,
                                selectedTextColor = SovereignGold,
                                indicatorColor = SovereignGold,
                                unselectedIconColor = MutedSilver,
                                unselectedTextColor = MutedSilver
                            ),
                            modifier = Modifier.testTag(tab.tag)
                        )
                    }
                }
                HomeTabContent(
                    activeTab = activeTab,
                    careerStats = careerStats,
                    matchHistory = matchHistory,
                    selectedMap = selectedMap,
                    onSelectMap = viewModel::selectMap,
                    audioSettings = audioSettings,
                    onToggleMusic = viewModel::toggleMusic,
                    onToggleSfx = viewModel::toggleSfx,
                    onStartMatch = { difficulty -> viewModel.startMatch(difficulty) },
                    onClearHistory = viewModel::clearHistory,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Scaffold(
                containerColor = ObsidianNight,
                bottomBar = {
                    NavigationBar(containerColor = SlateSurface) {
                        HomeTab.entries.forEach { tab ->
                            val isSelected = tab == activeTab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = OnGoldDark,
                                    selectedTextColor = SovereignGold,
                                    indicatorColor = SovereignGold,
                                    unselectedIconColor = MutedSilver,
                                    unselectedTextColor = MutedSilver
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                HomeTabContent(
                    activeTab = activeTab,
                    careerStats = careerStats,
                    matchHistory = matchHistory,
                    selectedMap = selectedMap,
                    onSelectMap = viewModel::selectMap,
                    audioSettings = audioSettings,
                    onToggleMusic = viewModel::toggleMusic,
                    onToggleSfx = viewModel::toggleSfx,
                    onStartMatch = { difficulty -> viewModel.startMatch(difficulty) },
                    onClearHistory = viewModel::clearHistory,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun HomeTabContent(
    activeTab: HomeTab,
    careerStats: com.example.data.CareerStats,
    matchHistory: List<com.example.data.MatchRecordEntity>,
    selectedMap: BattleMap,
    onSelectMap: (BattleMap) -> Unit,
    audioSettings: AudioSettings,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onStartMatch: (com.example.game.model.AiDifficulty) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (activeTab) {
        HomeTab.WAR_ROOM -> WarRoomScreen(
            careerStats = careerStats,
            onStartMatch = onStartMatch,
            modifier = modifier,
            selectedMap = selectedMap,
            onSelectMap = onSelectMap,
            audioSettings = audioSettings,
            onToggleMusic = onToggleMusic,
            onToggleSfx = onToggleSfx
        )

        HomeTab.CODEX -> CodexScreen(modifier = modifier)

        HomeTab.CHRONICLE -> ChronicleScreen(
            careerStats = careerStats,
            records = matchHistory,
            onClearHistory = onClearHistory,
            modifier = modifier
        )
    }
}
