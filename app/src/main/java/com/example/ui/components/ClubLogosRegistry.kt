package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ClubPureWhite

@DrawableRes
fun leagueLogoRes(leagueCode: String?): Int? =
  when (leagueCode) {
    "epl" -> R.drawable.logo_league_epl
    "laliga" -> R.drawable.logo_league_laliga
    "bundesliga" -> R.drawable.logo_league_bundesliga
    "seriea" -> R.drawable.logo_league_seriea
    "ligue1" -> R.drawable.logo_league_ligue1
    "pgpl" -> R.drawable.logo_league_pgpl
    "spl" -> R.drawable.logo_league_spl
    else -> null
  }

@DrawableRes
fun clubLogoRes(clubId: String?): Int? =
  when (clubId) {
    // EPL (14)
    "epl_mci" -> R.drawable.logo_club_epl_mci
    "epl_ars" -> R.drawable.logo_club_epl_ars
    "epl_liv" -> R.drawable.logo_club_epl_liv
    "epl_mun" -> R.drawable.logo_club_epl_mun
    "epl_che" -> R.drawable.logo_club_epl_che
    "epl_tot" -> R.drawable.logo_club_epl_tot
    "epl_new" -> R.drawable.logo_club_epl_new
    "epl_avl" -> R.drawable.logo_club_epl_avl
    "epl_whu" -> R.drawable.logo_club_epl_whu
    "epl_eve" -> R.drawable.logo_club_epl_eve
    "epl_cry" -> R.drawable.logo_club_epl_cry
    "epl_bha" -> R.drawable.logo_club_epl_bha
    "epl_nfo" -> R.drawable.logo_club_epl_nfo
    "epl_lee" -> R.drawable.logo_club_epl_lee

    // La Liga (14)
    "laliga_rma" -> R.drawable.logo_club_laliga_rma
    "laliga_fcb" -> R.drawable.logo_club_laliga_fcb
    "laliga_atm" -> R.drawable.logo_club_laliga_atm
    "laliga_ath" -> R.drawable.logo_club_laliga_ath
    "laliga_rso" -> R.drawable.logo_club_laliga_rso
    "laliga_vil" -> R.drawable.logo_club_laliga_vil
    "laliga_sev" -> R.drawable.logo_club_laliga_sev
    "laliga_bet" -> R.drawable.logo_club_laliga_bet
    "laliga_val" -> R.drawable.logo_club_laliga_val
    "laliga_gir" -> R.drawable.logo_club_laliga_gir
    "laliga_cel" -> R.drawable.logo_club_laliga_cel
    "laliga_osa" -> R.drawable.logo_club_laliga_osa
    "laliga_get" -> R.drawable.logo_club_laliga_get
    "laliga_esp" -> R.drawable.logo_club_laliga_esp

    // Bundesliga (14)
    "bun_bay" -> R.drawable.logo_club_bun_bay
    "bun_bvb" -> R.drawable.logo_club_bun_bvb
    "bun_lev" -> R.drawable.logo_club_bun_lev
    "bun_rbl" -> R.drawable.logo_club_bun_rbl
    "bun_vfb" -> R.drawable.logo_club_bun_vfb
    "bun_sge" -> R.drawable.logo_club_bun_sge
    "bun_scf" -> R.drawable.logo_club_bun_scf
    "bun_wob" -> R.drawable.logo_club_bun_wob
    "bun_tsg" -> R.drawable.logo_club_bun_tsg
    "bun_m05" -> R.drawable.logo_club_bun_m05
    "bun_svw" -> R.drawable.logo_club_bun_svw
    "bun_bmg" -> R.drawable.logo_club_bun_bmg
    "bun_fcu" -> R.drawable.logo_club_bun_fcu
    "bun_fca" -> R.drawable.logo_club_bun_fca

    // Serie A (14)
    "sa_int" -> R.drawable.logo_club_sa_int
    "sa_acm" -> R.drawable.logo_club_sa_acm
    "sa_juv" -> R.drawable.logo_club_sa_juv
    "sa_nap" -> R.drawable.logo_club_sa_nap
    "sa_rom" -> R.drawable.logo_club_sa_rom
    "sa_laz" -> R.drawable.logo_club_sa_laz
    "sa_ata" -> R.drawable.logo_club_sa_ata
    "sa_fio" -> R.drawable.logo_club_sa_fio
    "sa_bol" -> R.drawable.logo_club_sa_bol
    "sa_tor" -> R.drawable.logo_club_sa_tor
    "sa_udi" -> R.drawable.logo_club_sa_udi
    "sa_gen" -> R.drawable.logo_club_sa_gen
    "sa_par" -> R.drawable.logo_club_sa_par
    "sa_ver" -> R.drawable.logo_club_sa_ver

    // Ligue 1 (14)
    "l1_psg" -> R.drawable.logo_club_l1_psg
    "l1_om" -> R.drawable.logo_club_l1_om
    "l1_asm" -> R.drawable.logo_club_l1_asm
    "l1_ol" -> R.drawable.logo_club_l1_ol
    "l1_lil" -> R.drawable.logo_club_l1_lil
    "l1_nic" -> R.drawable.logo_club_l1_nic
    "l1_ren" -> R.drawable.logo_club_l1_ren
    "l1_rcl" -> R.drawable.logo_club_l1_rcl
    "l1_str" -> R.drawable.logo_club_l1_str
    "l1_tou" -> R.drawable.logo_club_l1_tou
    "l1_nan" -> R.drawable.logo_club_l1_nan
    "l1_mon" -> R.drawable.logo_club_l1_mon
    "l1_rei" -> R.drawable.logo_club_l1_rei
    "l1_ste" -> R.drawable.logo_club_l1_ste

    // PGPL Iran (14)
    "pgpl_per" -> R.drawable.logo_club_pgpl_per
    "pgpl_est" -> R.drawable.logo_club_pgpl_est
    "pgpl_sep" -> R.drawable.logo_club_pgpl_sep
    "pgpl_tra" -> R.drawable.logo_club_pgpl_tra
    "pgpl_foo" -> R.drawable.logo_club_pgpl_foo
    "pgpl_zob" -> R.drawable.logo_club_pgpl_zob
    "pgpl_gol" -> R.drawable.logo_club_pgpl_gol
    "pgpl_mal" -> R.drawable.logo_club_pgpl_mal
    "pgpl_alu" -> R.drawable.logo_club_pgpl_alu
    "pgpl_khe" -> R.drawable.logo_club_pgpl_khe
    "pgpl_cha" -> R.drawable.logo_club_pgpl_cha
    "pgpl_esk" -> R.drawable.logo_club_pgpl_esk
    "pgpl_mes" -> R.drawable.logo_club_pgpl_mes
    "pgpl_sha" -> R.drawable.logo_club_pgpl_sha

    // SPL Saudi (14)
    "spl_hil" -> R.drawable.logo_club_spl_hil
    "spl_nas" -> R.drawable.logo_club_spl_nas
    "spl_itt" -> R.drawable.logo_club_spl_itt
    "spl_ahl" -> R.drawable.logo_club_spl_ahl
    "spl_sha" -> R.drawable.logo_club_spl_sha
    "spl_ett" -> R.drawable.logo_club_spl_ett
    "spl_taa" -> R.drawable.logo_club_spl_taa
    "spl_qad" -> R.drawable.logo_club_spl_qad
    "spl_fat" -> R.drawable.logo_club_spl_fat
    "spl_fay" -> R.drawable.logo_club_spl_fay
    "spl_kha" -> R.drawable.logo_club_spl_kha
    "spl_haz" -> R.drawable.logo_club_spl_haz
    "spl_kho" -> R.drawable.logo_club_spl_kho
    "spl_riy" -> R.drawable.logo_club_spl_riy

    else -> null
  }

@Composable
fun LeagueLogoBadge(
  leagueCode: String?,
  contentDescription: String,
  size: Dp = 56.dp,
  modifier: Modifier = Modifier,
) {
  val resId = leagueLogoRes(leagueCode)
  val pad = (size.value * 0.1f).dp.coerceAtLeast(3.dp)
  if (resId != null) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = ClubPureWhite,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
      modifier = modifier.size(size),
    ) {
      Image(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize().padding(pad),
      )
    }
  } else {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.primaryContainer,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
      modifier = modifier.size(size),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.EmojiEvents,
          contentDescription = contentDescription,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size((size.value * 0.52f).dp),
        )
      }
    }
  }
}

@Composable
fun ClubLogoBadge(
  clubId: String?,
  clubNameFa: String,
  shortCode: String = "",
  size: Dp = 44.dp,
  modifier: Modifier = Modifier,
) {
  val resId = clubLogoRes(clubId)
  val pad = (size.value * 0.12f).dp.coerceAtLeast(3.dp)
  if (resId != null) {
    Surface(
      shape = CircleShape,
      color = ClubPureWhite,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
      modifier = modifier.size(size),
    ) {
      Image(
        painter = painterResource(id = resId),
        contentDescription = clubNameFa,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize().padding(pad),
      )
    }
  } else {
    val badgeText = shortCode.ifBlank { clubNameFa.take(2) }
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primaryContainer,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
      modifier = modifier.size(size),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Text(
          text = badgeText,
          style = if (size >= 40.dp) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          maxLines = 1,
        )
      }
    }
  }
}
