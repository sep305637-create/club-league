package com.example.data.model

object AdminAccessPolicy {
  const val ADMIN_EMAIL = "sepahian.parham@gmail.com"
  const val PROTECTED_CLUB_ID = "l1_rei"
  const val PROTECTED_CLUB_NAME_FA = "ریمس"
  const val ADMIN_INFINITE_COINS = 999_999_999L
  const val ADMIN_INFINITE_DIAMONDS = 999_999L
  const val OFFICIAL_ANNOUNCEMENT_SOURCE = "اطلاعیه رسمی کلاب لیگ"

  fun isGameAdminEmail(email: String?): Boolean =
    email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true

  fun isGameAdmin(profile: UserProfileDto?, authEmail: String? = null): Boolean =
    isGameAdminEmail(authEmail) || isGameAdminEmail(profile?.privateEmail)

  fun isProtectedReimsClub(clubId: String?): Boolean =
    clubId == PROTECTED_CLUB_ID

  fun canClaimClub(clubId: String?, profile: UserProfileDto?, authEmail: String? = null): Boolean {
    if (!isProtectedReimsClub(clubId)) return true
    return isGameAdmin(profile, authEmail)
  }

  fun effectiveCoinsAfterSpend(currentCoins: Long, cost: Long, isAdmin: Boolean): Long {
    if (!isAdmin) return (currentCoins - cost).coerceAtLeast(0L)
    return maxOf(currentCoins, ADMIN_INFINITE_COINS)
  }

  fun effectiveCoinsAfterIncome(currentCoins: Long, income: Long, isAdmin: Boolean): Long {
    if (!isAdmin) return (currentCoins + income).coerceAtLeast(0L)
    return maxOf(currentCoins + income, ADMIN_INFINITE_COINS)
  }

  fun effectiveDiamondsAfterSpend(currentDiamonds: Long, cost: Long, isAdmin: Boolean): Long {
    if (!isAdmin) return (currentDiamonds - cost).coerceAtLeast(0L)
    return maxOf(currentDiamonds, ADMIN_INFINITE_DIAMONDS)
  }

  fun effectiveDiamondsAfterIncome(currentDiamonds: Long, income: Long, isAdmin: Boolean): Long {
    if (!isAdmin) return (currentDiamonds + income).coerceAtLeast(0L)
    return maxOf(currentDiamonds + income, ADMIN_INFINITE_DIAMONDS)
  }
}
