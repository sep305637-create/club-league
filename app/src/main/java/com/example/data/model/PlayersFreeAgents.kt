package com.example.data.model

internal val FREE_AGENT_SEEDS: List<RawFreeAgentEntry> = listOf(
  RawFreeAgentEntry(1, "GK", "GK", "Vicente Guaita", "وینسنت گوایتا", 74, 39, "اسپانیا"),
  RawFreeAgentEntry(2, "DF", "RB", "Nathaniel Clyne", "ناتانیل کلاین", 73, 35, "انگلیس"),
  RawFreeAgentEntry(3, "MF", "LM", "Jeffrey Schlupp", "جفری شلاپ", 74, 33, "غنا / انگلیس"),
  RawFreeAgentEntry(4, "FW", "LW", "Willian", "ویلیان", 75, 38, "برزیل"),
  RawFreeAgentEntry(5, "DF", "RB", "Mattia De Sciglio", "متیا دی شیلیو", 73, 34, "ایتالیا"),
  RawFreeAgentEntry(6, "FW", "RW", "Nathan Redmond", "ناتان ردموند", 72, 32, "انگلیس"),
  RawFreeAgentEntry(7, "GK", "GK", "Asmir Begović", "آسمیر بگوویچ", 73, 39, "بوسنی و هرزگوین"),
  RawFreeAgentEntry(8, "DF", "CB", "Willy Boly", "ویلی بولی", 75, 35, "ساحل عاج"),
  RawFreeAgentEntry(9, "DF", "CB", "Craig Dawson", "کریگ داوسون", 74, 36, "انگلیس"),
  RawFreeAgentEntry(10, "MF", "CAM", "Dele Alli", "دله الی", 72, 30, "انگلیس"),
  RawFreeAgentEntry(11, "DF", "LB", "Jamal Lewis", "جمی لوئیس", 71, 28, "ایرلند شمالی"),
  RawFreeAgentEntry(12, "MF", "CM", "Samuel Bastien", "سم باستین", 70, 30, "کنگو"),
  RawFreeAgentEntry(13, "MF", "CM", "Luke Berry", "لوک بری", 69, 34, "انگلیس"),
  RawFreeAgentEntry(14, "MF", "CAM", "Soroush Rafiei", "سروش رفیعی", 69, 36, "ایران"),
)

internal data class RawFreeAgentEntry(
  val slot: Int,
  val pos: String,
  val detailedPos: String,
  val nameOriginal: String,
  val nameFa: String,
  val ovr: Int,
  val age: Int,
  val nationalityFa: String,
)
