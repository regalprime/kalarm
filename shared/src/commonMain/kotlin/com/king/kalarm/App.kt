package com.king.kalarm

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.king.kalarm.TabIcon.Vector
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.features.alarm.ui.AlarmScreen
import com.king.kalarm.features.focus_tracking.ui.FocusTrackingScreen
import com.king.kalarm.features.pomodoro.ui.PomodoroScreen
import com.king.kalarm.features.profile.presentation.ProfileScreen
import com.king.kalarm.features.rewards.ui.RewardsScreen
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.ic_alarm
import kalarm.shared.generated.resources.ic_timer
import kalarm.shared.generated.resources.tab_alarm
import kalarm.shared.generated.resources.tab_focus_tracking
import kalarm.shared.generated.resources.tab_pomodoro
import kalarm.shared.generated.resources.tab_profile
import kalarm.shared.generated.resources.tab_rewards
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private enum class Tab(val title: StringResource, val icon: TabIcon) {
    Alarm(Res.string.tab_alarm, TabIcon.Resource(Res.drawable.ic_alarm)),
    Pomodoro(Res.string.tab_pomodoro, TabIcon.Resource(Res.drawable.ic_timer)),
    FocusTracking(Res.string.tab_focus_tracking, Vector(Icons.AutoMirrored.Rounded.ShowChart)),
    Rewards(Res.string.tab_rewards, Vector(Icons.Rounded.EmojiEvents)),
    Profile(Res.string.tab_profile, Vector(Icons.Rounded.Person)),
}

private sealed interface TabIcon {
    data class Resource(val icon: DrawableResource) : TabIcon
    data class Vector(val icon: ImageVector) : TabIcon
}

/** Gốc của giao diện, dùng chung cho Android và iOS. */
@Composable
fun App() {
    KalarmTheme {
        // remember: giữ giá trị giữa các lần vẽ lại. Saveable: giữ cả khi xoay màn hình.
        var tab by rememberSaveable { mutableStateOf(Tab.Alarm) }

        Scaffold(
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = { tab = item },
                            // Nhãn chữ bên dưới đã mô tả đủ nên icon không cần mô tả riêng.
                            icon = { TabIconView(item.icon) },
                            label = { Text(stringResource(item.title)) },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
                when (tab) {
                    Tab.Alarm -> AlarmScreen()
                    Tab.Pomodoro -> PomodoroScreen()
                    Tab.FocusTracking -> FocusTrackingScreen()
                    Tab.Rewards -> RewardsScreen()
                    Tab.Profile -> ProfileScreen()
                }
            }
        }
    }
}

@Composable
private fun TabIconView(icon: TabIcon) {
    when (icon) {
        is TabIcon.Resource -> {
            Icon(
                painter = painterResource(icon.icon),
                contentDescription = null,
            )
        }

        is TabIcon.Vector -> {
            Icon(
                imageVector = icon.icon,
                contentDescription = null,
            )
        }
    }
}