package com.zachvlat.lootify.network

import com.zachvlat.lootify.data.FreeGame

class CheapSharkService : GameSource {

    private companion object {
        const val URL = "https://www.cheapshark.com/api/1.0/deals?upperPrice=0&pageSize=60"
    }

    override val name = "CheapShark"
    private val parser = CheapSharkParser()

    override suspend fun fetch(): Result<List<FreeGame>> =
        JsonClient.get(URL, name).mapCatching { parser.parse(it) }
}
