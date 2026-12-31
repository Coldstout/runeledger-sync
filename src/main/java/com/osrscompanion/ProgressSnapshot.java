package com.osrscompanion;
import java.util.*;
import net.runelite.api.Client;
import net.runelite.api.Skill;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;

/** The player's unboosted skills and explicitly reported achievement state. */
final class ProgressSnapshot {
 static final String[] TIERS={"easy","medium","hard","elite","master","grandmaster"};
 private static final int[] COUNTS={
  VarbitID.CA_TOTAL_TASKS_COMPLETED_EASY,VarbitID.CA_TOTAL_TASKS_COMPLETED_MEDIUM,
  VarbitID.CA_TOTAL_TASKS_COMPLETED_HARD,VarbitID.CA_TOTAL_TASKS_COMPLETED_ELITE,
  VarbitID.CA_TOTAL_TASKS_COMPLETED_MASTER,VarbitID.CA_TOTAL_TASKS_COMPLETED_GRANDMASTER};
 private static final int[] STATES={
  VarbitID.CA_TIER_STATUS_EASY,VarbitID.CA_TIER_STATUS_MEDIUM,VarbitID.CA_TIER_STATUS_HARD,
  VarbitID.CA_TIER_STATUS_ELITE,VarbitID.CA_TIER_STATUS_MASTER,VarbitID.CA_TIER_STATUS_GRANDMASTER};
 private ProgressSnapshot(){}
 static int xpForLevel(int level){
  int sum=0;for(int i=1;i<level;i++)sum+=(int)(i+300*Math.pow(2,i/7.0));return sum/4;
 }
 static String skillKey(Skill skill){return skill==Skill.RUNECRAFT?"runecrafting":skill.name().toLowerCase(Locale.ROOT);}
 static Map<String,Object> skillRecord(int level,int xp){
  if(level<1||level>99||xp<0||xp>200_000_000||xp<xpForLevel(level)||(level<99&&xp>=xpForLevel(level+1)))return null;
  Map<String,Object> r=new LinkedHashMap<>();r.put("level",level);r.put("xp",xp);return r;
 }
 static Map<String,Object> combatAchievementRecord(int[] counts,int[] states){
  if(counts.length!=TIERS.length||states.length!=TIERS.length)return null;
  Map<String,Integer> taskCounts=new LinkedHashMap<>(),tierStatus=new LinkedHashMap<>();
  Map<String,Boolean> tiers=new LinkedHashMap<>();int points=0;
  for(int i=0;i<TIERS.length;i++){
   if(counts[i]<0||counts[i]>10_000||states[i]<0||states[i]>3)return null;
   points+=(i+1)*counts[i];
   taskCounts.put(TIERS[i],counts[i]);tierStatus.put(TIERS[i],states[i]);
   // RuneLite's public Varbits documentation defines 2 as completed.
   tiers.put(TIERS[i],states[i]==2);
  }
  if(points>60_000)return null;
  Map<String,Object> out=new LinkedHashMap<>();
  out.put("points",points);out.put("tiers",tiers);out.put("taskCounts",taskCounts);out.put("tierStatus",tierStatus);return out;
 }
 static Map<String,Object> capture(Client client){
  Map<String,Object> skills=new TreeMap<>();
  for(Skill skill:Skill.values()){
   if(skill==Skill.OVERALL)continue;
   Map<String,Object> row=skillRecord(client.getRealSkillLevel(skill),client.getSkillExperience(skill));
   if(row==null)return null; // incomplete initial login data must not replace good snapshots.
   skills.put(skillKey(skill),row);
  }
  if(skills.size()!=24||client.getRealSkillLevel(Skill.HITPOINTS)<10)return null;
  Map<String,Object> ca=null;Integer questPoints=null;
  try{
   int[] counts=new int[TIERS.length],states=new int[TIERS.length];
   for(int i=0;i<TIERS.length;i++){
    counts[i]=client.getVarbitValue(COUNTS[i]);
    states[i]=client.getVarbitValue(STATES[i]);
   }
   ca=combatAchievementRecord(counts,states);
  }catch(RuntimeException ignored){/* no achievement assertion when unreadable */}
  try{
   int qp=client.getVarpValue(VarPlayerID.QP);if(qp>=0&&qp<=10_000)questPoints=qp;
  }catch(RuntimeException ignored){}
  Map<String,Object> out=new LinkedHashMap<>();out.put("skills",skills);out.put("combatAchievements",ca);out.put("questPoints",questPoints);return out;
 }
}
