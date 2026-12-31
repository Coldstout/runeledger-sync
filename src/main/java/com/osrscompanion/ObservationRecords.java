package com.osrscompanion;

import java.util.*;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

/** Pure data normalization, no networking or game interaction. */
final class ObservationRecords {
 private static final Pattern COLLECTION = Pattern.compile("^New item added to your collection log: (.{1,120})$");
 private ObservationRecords() {}
 static String cleanName(String name) {
  if(name==null)return "";
  String v=name.replace('\u00a0',' ').trim();
  return v.length()>120||v.chars().anyMatch(c->c<32)?"":v;
 }
 static String collectionItem(String message) {
  if(message==null)return null;
  String raw=message.replaceAll("<[^>]+>", "").replace('\u00a0',' ').trim();
  Matcher m=COLLECTION.matcher(raw);
  if(!m.matches())return null;
  String name=cleanName(m.group(1));
  return name.isEmpty()?null:name;
 }
 static Map<String,Object> item(Integer id,String name,int qty) {
  Map<String,Object> item=new LinkedHashMap<>();
  item.put("itemId",id);item.put("name",name);item.put("quantity",qty);
  return item;
 }
 static List<Map<String,Object>> aggregate(List<Map<String,Object>> entries) {
  Map<Integer,Map<String,Object>> values=new TreeMap<>();
  for(Map<String,Object> entry:entries){
   Integer id=(Integer)entry.get("itemId");
   String name=cleanName((String)entry.get("name"));
   int qty=(Integer)entry.get("quantity");
   if(id==null||id<0||name.isEmpty()||qty<=0)continue;
   Map<String,Object> old=values.get(id);
   long combined=(old==null?0:(Integer)old.get("quantity"))+(long)qty;
   if(combined>Integer.MAX_VALUE)throw new IllegalArgumentException("Item quantity overflow");
   values.put(id,item(id,name,(int)combined));
  }
  return new ArrayList<>(values.values());
 }
 static Map<String,Object> event(String id,String source,String kind,long when,List<Map<String,Object>> items){
  Map<String,Object> data=new LinkedHashMap<>();
  data.put("eventId",id);data.put("source",source);data.put("kind",kind);data.put("observedAt",when);data.put("items",items);
  return data;
 }
}
