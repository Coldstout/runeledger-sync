package com.osrscompanion;
import java.util.*;
import net.runelite.api.Skill;
public class ProgressSnapshotSmoke {
 public static void main(String[] args) {
  if(ProgressSnapshot.xpForLevel(99)!=13_034_431||ProgressSnapshot.xpForLevel(50)!=101_333)throw new AssertionError("OSRS XP table");
  if(ProgressSnapshot.skillRecord(50,101_333)==null||ProgressSnapshot.skillRecord(49,101_333)!=null)throw new AssertionError("level bounds");
  if(ProgressSnapshot.skillRecord(99,200_000_000)==null||ProgressSnapshot.skillRecord(99,200_000_001)!=null)throw new AssertionError("XP cap");
  if(!"runecrafting".equals(ProgressSnapshot.skillKey(Skill.RUNECRAFT))||!"sailing".equals(ProgressSnapshot.skillKey(Skill.SAILING)))throw new AssertionError("skill keys");
  Map<String,Object> ca=ProgressSnapshot.combatAchievementRecord(new int[]{1,2,3,4,5,6},new int[]{2,1,0,2,0,0});
  if(ca==null||!Integer.valueOf(91).equals(ca.get("points")))throw new AssertionError("CA weighted task points");
  Map<?,?> tiers=(Map<?,?>)ca.get("tiers");
  if(!Boolean.TRUE.equals(tiers.get("easy"))||!Boolean.FALSE.equals(tiers.get("medium"))||!Boolean.TRUE.equals(tiers.get("elite")))throw new AssertionError("CA completed state");
  if(ProgressSnapshot.combatAchievementRecord(new int[]{0,0,-1,0,0,0},new int[6])!=null)throw new AssertionError("reject invalid counters");
  System.out.println("ProgressSnapshot smoke tests passed");
 }
}
