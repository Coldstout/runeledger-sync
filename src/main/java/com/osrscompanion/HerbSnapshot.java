package com.osrscompanion;
import java.util.*;
/** Read-only decoder for normal-world herb patches. Region/varbit and crop bands cross-checked
 * with RuneLite FarmingWorld/PatchImplementation and Farming Profit (BSD-2-Clause).
 * No private APIs, reflection or game input. */
final class HerbSnapshot {
 static final class Patch {
  final int region,varbit; final String name;
  Patch(int r,int v,String n){region=r;varbit=v;name=n;}
  String id(){return region+"."+varbit;}
 }
 static final Patch[] PATCHES={
  new Patch(11062,4774,"Catherby"),new Patch(12083,4774,"Falador"),new Patch(10548,4774,"Ardougne"),new Patch(14391,4774,"Morytania"),new Patch(6967,4774,"Hosidius"),new Patch(6192,4774,"Civitas illa Fortis"),new Patch(4922,4775,"Farming Guild"),new Patch(11321,4771,"Troll Stronghold"),new Patch(11325,4771,"Weiss"),new Patch(15148,4772,"Harmony")
 };
 static final String[] CROPS={"Guam","Marrentill","Tarromin","Harralander","Ranarr","Toadflax","Irit","Avantoe","Huasca","Kwuarm","Snapdragon","Cadantine","Lantadyme","Dwarf weed","Torstol"};
 static final int[] LO={4,11,18,25,32,39,46,53,60,68,75,82,89,96,103}, HI={10,17,24,31,38,45,52,59,66,74,81,88,95,102,109};
 static Map<String,Object> decode(Patch p,String raw,Integer offset,Integer precision) {
  if(raw==null)return null;String[] bits=raw.split(":");if(bits.length!=2)return null;
  int value;long obs;try{value=Integer.parseInt(bits[0]);obs=Long.parseLong(bits[1]);}catch(NumberFormatException e){return null;}
  if(obs<=0)return null;
  String state="UNKNOWN",crop="Unknown",accuracy="unknown";long finish=0;
  if(value>=0&&value<=3)state="EMPTY";
  else if(value>=170&&value<=172)state="DEAD";
  else if(value>=128&&value<=169||value>=173&&value<=175)state="DISEASED";
  else for(int i=0;i<LO.length;i++)if(value>=LO[i]&&value<=HI[i]){
   crop=CROPS[i];if(value>=HI[i]-2){state="READY";}else if(value<=LO[i]+3){state="GROWING";int remaining=4-(value-LO[i]);
   if(offset!=null&&precision!=null&&precision>=20){long off=Math.floorMod(offset,20)*60L;finish=Math.floorDiv(obs+off,1200)*1200+remaining*1200L-off;accuracy="tick-aligned";}
   else {finish=obs+remaining*1200L;accuracy="conservative";}
   }break;
  }
  Map<String,Object> data=new LinkedHashMap<>();data.put("id",p.id());data.put("name",p.name);data.put("crop",crop);data.put("state",state);data.put("observedAt",obs);data.put("readyAt",finish);data.put("precision",accuracy);return data;
 }
}
