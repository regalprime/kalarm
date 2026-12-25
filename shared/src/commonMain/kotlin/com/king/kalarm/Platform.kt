package com.king.kalarm

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
