package com.zachvlat.lootify.network

import com.zachvlat.lootify.data.FreeGame

interface GameSource {
    val name: String
    suspend fun fetch(): Result<List<FreeGame>>
}
