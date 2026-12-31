package com.osrscompanion;
import java.util.*;
public class ObservationRecordsSmoke {
 public static void main(String[] args){
  if(!"Araxyte fang".equals(ObservationRecords.collectionItem("New item added to your collection log: <col=ff0000>Araxyte fang</col>")))throw new AssertionError("unlocks");
  if(ObservationRecords.collectionItem("Player: New item added to your collection log: Fake")!=null)throw new AssertionError("not game message");
  if(ObservationRecords.collectionItem("New item added to your collection log: ")!=null)throw new AssertionError("empty");
  List<Map<String,Object>> rows=ObservationRecords.aggregate(Arrays.asList(ObservationRecords.item(4151,"Abyssal whip",1),ObservationRecords.item(995,"Coins",2),ObservationRecords.item(995,"Coins",3),ObservationRecords.item(-1,"Empty",1)));
  if(rows.size()!=2||!Integer.valueOf(5).equals(rows.get(0).get("quantity"))||!Integer.valueOf(995).equals(rows.get(0).get("itemId")))throw new AssertionError("aggregation");
  System.out.println("ObservationRecords smoke tests passed");
 }
}
