package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow

class GameOperationsRepository(
  db: FirebaseFirestore,
  auth: FirebaseAuth,
) {
  constructor(context: Context) : this(
    db = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id)),
    auth = FirebaseAuth.getInstance(),
  )

  val economyRepo = TrainingAndEconomyRepository(db, auth)
  val coachesRepo = CoachesAndSeasonRepository(db, auth, economyRepo)
  val transfersRepo = TransfersAndMatchesRepository(db, auth, economyRepo)
  val matchesRepo = MatchesAndLineupRepository(db, auth, economyRepo)
  val socialRepo = SocialAndMessagesRepository(db, auth, economyRepo)
  val maintenanceRepo = ClubMaintenanceRepository(db, auth, economyRepo)
  val seasonRepo = SeasonFinalizationRepository(db, auth, economyRepo)
  val adminRepo = AdminOperationsRepository(db, auth, economyRepo)

  fun observeMyCoaches(uid: String): Flow<List<CoachDto>> = economyRepo.observeMyCoaches(uid)
  fun observeMyTrainingLogs(uid: String): Flow<List<TrainingLogDto>> = economyRepo.observeMyTrainingLogs(uid)
  fun observeMyTransferOffers(uid: String): Flow<List<TransferOfferDto>> = transfersRepo.observeMyTransferOffers(uid)
  fun observeMyLoans(uid: String): Flow<List<LoanDto>> = transfersRepo.observeMyLoans(uid)
  fun observeTransferHistory(): Flow<List<TransferHistoryDto>> = transfersRepo.observeTransferHistory()
  fun observeNews(): Flow<List<NewsItemDto>> = socialRepo.observeNews()
  fun observeCoachingOffers(uid: String): Flow<List<CoachingOfferDto>> = socialRepo.observeCoachingOffers(uid)
  fun observeFriendlyRequests(uid: String): Flow<List<FriendlyRequestDto>> = socialRepo.observeFriendlyRequests(uid)

  suspend fun claimDailyFreePack(rewardCoins: Long, bonusDiamonds: Long = 1L): Result<Pair<Long, Long>> =
    economyRepo.claimDailyFreePack(rewardCoins, bonusDiamonds)

  suspend fun runTrainingSession(
    club: ClubDto,
    players: List<PlayerDto>,
    attributesByPlayerId: Map<String, List<PlayerAttributeKey>>,
    program: TrainingProgram,
    activeCoach: FixedCoachSpec?,
  ): Result<TrainingSessionQuote> =
    economyRepo.runTrainingSession(club, players, attributesByPlayerId, program, activeCoach)

  suspend fun upgradeTrainingClubLevel(club: ClubDto): Result<TrainingClubLevelSpec> =
    economyRepo.upgradeTrainingClubLevel(club)

  suspend fun buyFixedCoach(club: ClubDto, spec: FixedCoachSpec, activateNow: Boolean = true): Result<Unit> =
    coachesRepo.buyFixedCoach(club, spec, activateNow)

  suspend fun activateOwnedCoach(club: ClubDto, catalogCoachId: String): Result<Unit> =
    coachesRepo.activateOwnedCoach(club, catalogCoachId)

  suspend fun dismissOwnedCoach(club: ClubDto, catalogCoachId: String): Result<Unit> =
    coachesRepo.dismissOwnedCoach(club, catalogCoachId)

  suspend fun giveEnergyDrink(playerId: String, cost: Long): Result<Unit> =
    maintenanceRepo.giveEnergyDrink(playerId, cost)

  suspend fun giveEnergyDrinkTier(playerId: String, tier: Int): Result<EnergyDrinkOptionSpec> =
    maintenanceRepo.giveEnergyDrinkTier(playerId, tier)

  suspend fun renewContract(playerId: String, years: Int, cost: Long): Result<Unit> =
    maintenanceRepo.renewContract(playerId, years, cost)

  suspend fun releasePlayerFree(playerId: String): Result<Unit> =
    maintenanceRepo.releasePlayerFree(playerId)

  suspend fun updatePlayerShirtNumber(clubId: String, playerId: String, desiredNumber: Int): Result<JerseySwapPlan> =
    maintenanceRepo.updatePlayerShirtNumber(clubId, playerId, desiredNumber)

  suspend fun renameAndUpgradeStadium(club: ClubDto, newName: String?, upgradeType: String?, cost: Long): Result<Unit> =
    maintenanceRepo.renameAndUpgradeStadium(club, newName, upgradeType, cost)

  suspend fun advanceEndOfSeasonAging(club: ClubDto, squad: List<PlayerDto>): Result<Int> =
    coachesRepo.advanceEndOfSeasonAging(club, squad)

  suspend fun buyPlayerDirect(buyerClub: ClubDto, player: PlayerDto, useDiamonds: Boolean, allClubs: List<ClubDto> = emptyList()): Result<Unit> =
    transfersRepo.buyPlayerDirect(buyerClub, player, useDiamonds, allClubs)

  suspend fun signFreeAgent(player: PlayerDto, club: ClubDto): Result<Unit> =
    transfersRepo.signFreeAgent(player, club)

  suspend fun listPlayerForTransfer(
    player: PlayerDto,
    onTransferList: Boolean,
    listedPrice: Long?,
    currencyType: String = "coin",
    diamondPrice: Int? = null,
  ): Result<Unit> =
    transfersRepo.listPlayerForTransfer(player, onTransferList, listedPrice, currencyType, diamondPrice)

  suspend fun createTransferOffer(
    buyerClub: ClubDto,
    sellerClub: ClubDto,
    player: PlayerDto,
    offerType: String,
    offeredAmount: Long,
    currencyType: String = "coin",
    diamondAmount: Int = 0,
    loanDays: Int? = null,
    loanBuyout: Long? = null,
    windowCode: String = "S1_W1",
  ): Result<Unit> =
    transfersRepo.createTransferOffer(buyerClub, sellerClub, player, offerType, offeredAmount, currencyType, diamondAmount, loanDays, loanBuyout, windowCode)

  suspend fun acknowledgeTransferOfferNotification(offerId: String): Result<Unit> =
    transfersRepo.acknowledgeTransferOfferNotification(offerId)

  suspend fun respondToTransferOffer(offer: TransferOfferDto, accept: Boolean, allClubs: List<ClubDto> = emptyList()): Result<Unit> =
    transfersRepo.respondToTransferOffer(offer, accept, allClubs)

  suspend fun recallLoanEarly(loan: LoanDto): Result<Unit> =
    transfersRepo.recallLoanEarly(loan)

  suspend fun saveClubDefaultLineup(
    clubId: String,
    formation: String,
    tactic: String,
    strategy: String,
    lineupIds: List<String>,
    benchIds: List<String>,
    penaltyTakerId: String?,
    freeKickTakerId: String?,
  ): Result<Unit> =
    matchesRepo.saveClubDefaultLineup(clubId, formation, tactic, strategy, lineupIds, benchIds, penaltyTakerId, freeKickTakerId)

  suspend fun savePerMatchLineup(
    match: MatchDto,
    isHome: Boolean,
    formation: String,
    tactic: String,
    strategy: String,
    lineupIds: List<String>,
    benchIds: List<String>,
    penaltyTakerId: String?,
    freeKickTakerId: String?,
  ): Result<Unit> =
    matchesRepo.savePerMatchLineup(match, isHome, formation, tactic, strategy, lineupIds, benchIds, penaltyTakerId, freeKickTakerId)

  suspend fun scheduleFriendlyMatch(homeClub: ClubDto, awayClub: ClubDto, cost: Long): Result<Unit> =
    matchesRepo.scheduleFriendlyMatch(homeClub, awayClub, cost)

  suspend fun syncFriendlyMatchKickoffIfNeeded(match: MatchDto): Result<Boolean> =
    matchesRepo.syncFriendlyMatchKickoffIfNeeded(match)

  suspend fun processAutomaticMatchLifecycle(
    match: MatchDto,
    homeClub: ClubDto,
    awayClub: ClubDto,
    homePlayers: List<PlayerDto>,
    awayPlayers: List<PlayerDto>,
    allClubs: List<ClubDto> = emptyList(),
  ): Result<Boolean> =
    matchesRepo.processAutomaticMatchLifecycle(match, homeClub, awayClub, homePlayers, awayPlayers, allClubs)

  suspend fun settleUnclaimedLeagueMatchReward(match: MatchDto): Boolean =
    seasonRepo.settleUnclaimedLeagueMatchReward(match)

  suspend fun finalizeLeagueSeasonAndOwnAwards(
    league: LeagueSeed,
    allClubs: List<ClubDto>,
    allPlayers: List<PlayerDto>,
    allMatches: List<MatchDto>,
    seasonNumber: Int = 1,
  ): LeagueSeasonSummary? =
    seasonRepo.finalizeLeagueSeasonAndOwnAwards(league, allClubs, allPlayers, allMatches, seasonNumber)

  suspend fun sendFriendlyRequest(fromClub: ClubDto, toClub: ClubDto, fromOwnerName: String, offeredFee: Long): Result<Unit> =
    socialRepo.sendFriendlyRequest(fromClub, toClub, fromOwnerName, offeredFee)

  suspend fun respondToFriendlyRequest(req: FriendlyRequestDto, accept: Boolean): Result<Unit> =
    socialRepo.respondToFriendlyRequest(req, accept)

  suspend fun likeNews(news: NewsItemDto): Result<Unit> = socialRepo.likeNews(news)
  suspend fun submitAbuseReport(reportedUid: String, reason: String): Result<Unit> =
    socialRepo.submitAbuseReport(reportedUid, reason)
  suspend fun sendCoachingOffer(club: ClubDto, targetUserId: String): Result<Unit> =
    socialRepo.sendCoachingOffer(club, targetUserId)

  suspend fun publishAnnouncement(titleFa: String, body: String, importance: String = "important"): Result<Unit> =
    adminRepo.publishAnnouncement(titleFa, body, importance)
  suspend fun deleteNewsItem(newsId: String): Result<Unit> =
    adminRepo.deleteNewsItem(newsId)
  suspend fun createCustomFreeAgent(spec: CustomFreeAgentSpec): Result<Unit> =
    adminRepo.createCustomFreeAgent(spec)
  suspend fun deleteFreeAgent(player: PlayerDto): Result<Unit> =
    adminRepo.deleteFreeAgent(player)
  suspend fun giftOrAdjustCurrencyToUsers(recipientUids: List<String>, coinDelta: Long, diamondDelta: Long, noteFa: String = ""): Result<Int> =
    adminRepo.giftOrAdjustCurrencyToUsers(recipientUids, coinDelta, diamondDelta, noteFa)
  suspend fun setUserBanStatus(targetUid: String, banned: Boolean, reasonFa: String? = null): Result<Unit> =
    adminRepo.setUserBanStatus(targetUid, banned, reasonFa)
  suspend fun updateAppMaintenanceStatus(enabled: Boolean, minRequiredVersionCode: Int, messageFa: String, updateUrl: String): Result<Unit> =
    adminRepo.updateAppMaintenanceStatus(enabled, minRequiredVersionCode, messageFa, updateUrl)
  suspend fun syncSuperCupProgressionAndAwards(
    leagues: List<LeagueDto>,
    allClubs: List<ClubDto>,
    allPlayers: List<PlayerDto>,
    allMatches: List<MatchDto>,
    seasonNumber: Int = 1,
  ): SuperCupBracketState =
    seasonRepo.syncSuperCupProgressionAndAwards(leagues, allClubs, allPlayers, allMatches, seasonNumber)
}
