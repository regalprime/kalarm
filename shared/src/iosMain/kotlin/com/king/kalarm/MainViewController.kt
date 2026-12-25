package com.king.kalarm

import androidx.compose.ui.window.ComposeUIViewController
import com.king.kalarm.di.initKoin
import com.king.kalarm.di.iosModule

// by lazy: chỉ chạy một lần, ở lần đọc đầu tiên.
private val koin by lazy { initKoin(iosModule) }

fun MainViewController() = ComposeUIViewController(configure = { koin }) { App() }
