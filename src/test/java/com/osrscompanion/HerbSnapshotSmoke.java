package com.osrscompanion;
import java.util.Map;
public class HerbSnapshotSmoke {
 static void verify(boolean x){if(!x)throw new AssertionError();}
 public static void main(String[] args){
  HerbSnapshot.Patch p=HerbSnapshot.PATCHES[0];
  Map<String,Object> first=HerbSnapshot.decode(p,"32:1700000000",null,null);
  verify(first.get("state").equals("GROWING")&&first.get("crop").equals("Ranarr")&&first.get("readyAt").equals(1700004800L));
  Map<String,Object> second=HerbSnapshot.decode(p,"35:1700000000",null,null);
  verify(second.get("readyAt").equals(1700001200L));
  verify(HerbSnapshot.decode(p,"36:1700000000",null,null).get("state").equals("READY"));
  verify(HerbSnapshot.decode(p,"128:1700000000",null,null).get("state").equals("DISEASED"));
  verify(HerbSnapshot.decode(p,"170:1700000000",null,null).get("state").equals("DEAD"));
  verify(HerbSnapshot.decode(p,"68:1700000000",7,20).get("precision").equals("tick-aligned"));
  verify(HerbSnapshot.decode(p,"invalid",null,null)==null);
  System.out.println("Herb snapshot stage/state smoke checks passed");
 }
}
