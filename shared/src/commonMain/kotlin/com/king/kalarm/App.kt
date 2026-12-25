package com.king.kalarm

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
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
import com.king.kalarm.alarm.presentation.AlarmScreen
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.pomodoro.presentation.PomodoroScreen
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.ic_alarm
import kalarm.shared.generated.resources.ic_timer
import kalarm.shared.generated.resources.tab_alarm
import kalarm.shared.generated.resources.tab_pomodoro
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private enum class Tab(val title: StringResource, val icon: DrawableResource) {
    Alarm(Res.string.tab_alarm, Res.drawable.ic_alarm),
    Pomodoro(Res.string.tab_pomodoro, Res.drawable.ic_timer),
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
                            icon = { Icon(painterResource(item.icon), contentDescription = null) },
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
                }
            }
        }
    }
}
