package com.zachvlat.lootify.network

import com.zachvlat.lootify.data.FreeGame

class GamerPowerService : GameSource {

    private companion object {
        const val URL = "https://www.gamerpower.com/api/giveaways?platform=pc&type=game&sort-by=date"
    }

    override val name = "GamerPower"
    private val parser = GamerPowerParser()

    override suspend fun fetch(): Result<List<FreeGame>> =
        JsonClient.get(URL, name).mapCatching { parser.parse(it) }
}
