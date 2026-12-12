package com.example.samsungremote.profile

import com.example.samsungremote.profile.catalog.SamsungTvProfiles

/** Source of TV profiles. Swap the implementation to load from JSON, a database or a server. */
interface TvProfileRepository {
    fun allProfiles(): List<TvProfile>
    fun profile(id: String): TvProfile?
}

/**
 * Profiles compiled into the app; the first one is used by default.
 * Other catalog entries (e.g. LgTvProfiles) can be added to [profiles].
 */
class BuiltInTvProfileRepository(
    private val profiles: List<TvProfile> = listOf(SamsungTvProfiles.samsungTv),
) : TvProfileRepository {

    init {
        require(profiles.map { it.id }.toSet().size == profiles.size) { "Duplicate TV profile ids" }
    }

    override fun allProfiles(): List<TvProfile> = profiles

    override fun profile(id: String): TvProfile? = profiles.firstOrNull { it.id == id }
}
