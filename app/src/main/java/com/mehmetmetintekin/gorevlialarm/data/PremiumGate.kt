package com.mehmetmetintekin.gorevlialarm.data

import kotlinx.coroutines.flow.Flow

enum class PremiumFeature { EXTRA_VOICE_PACKS, MULTI_MISSION }

/**
 * Placeholder monetization structure. RevenueCat integration will replace the
 * body of [isLocked] before launch; UI should route every premium decision
 * through this class so the gate can be flipped in one place.
 */
class PremiumGate(repository: AlarmRepository) {

    val isPremium: Flow<Boolean> = repository.isPremium

    @Suppress("UNUSED_PARAMETER")
    fun isLocked(feature: PremiumFeature): Boolean = false // TODO: gate by subscription before launch
}
