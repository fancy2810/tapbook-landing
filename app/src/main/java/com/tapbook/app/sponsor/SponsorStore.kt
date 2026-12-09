package com.tapbook.app.sponsor

import com.tapbook.app.data.local.dao.SponsorDao
import com.tapbook.app.data.local.entity.CachedSponsorEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SponsorStore(private val dao: SponsorDao) {

    val slides: Flow<List<SponsorSlide>> = dao.observeActive().map { rows ->
        val now = System.currentTimeMillis()
        val live = rows.filter { it.isLive(now) }.sortedBy { it.sortOrder }
        val remote = live.filter { !it.builtIn }
        if (remote.isNotEmpty()) remote.map { it.toSlide() }
        else {
            val local = live.filter { it.builtIn }
            if (local.isNotEmpty()) local.map { it.toSlide() } else SponsorConfig.defaults
        }
    }

    suspend fun seedBuiltIns() {
        dao.upsertAll(SponsorConfig.defaults.map { CachedSponsorEntity.fromSlide(it) })
    }

    suspend fun cacheRemote(rows: List<CachedSponsorEntity>) {
        val now = System.currentTimeMillis()
        // Drop expired rows before caching so the carousel never briefly shows them.
        val live = rows.filter { it.isLive(now) }
        dao.deleteRemote()
        if (live.isNotEmpty()) dao.upsertAll(live)
        deactivateExpired(now)
        if (dao.count() == 0) {
            dao.upsertAll(SponsorConfig.defaults.map { CachedSponsorEntity.fromSlide(it) })
        }
    }

    suspend fun deactivateExpired(now: Long = System.currentTimeMillis()): Int =
        dao.deactivateExpired(now)
}
