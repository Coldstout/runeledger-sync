package com.osrscompanion;
import com.google.gson.Gson;
import com.google.inject.Provides;
import javax.inject.Inject;
import java.util.*;
import java.util.concurrent.ScheduledExecutorService;
import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.awt.Color;
import java.awt.Graphics2D;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.Filepath;
import java.nio.file.StandardCopyOption;
import java.io.BufferedReader;
import java.util.concurrent.atomic.AtomicBoolean;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.ChatMessageType;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.widgets.Widget;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.loottracker.LootReceived;
import okhttp3.*;

@PluginDescriptor(name="RuneLedger Sync",internalName="runeledger-sync",description="Opt-in read-only sync of your own farming, bank, loot, collection and skill progress.",tags={"farming","companion","loot","bank"},enabledByDefault=false)
public class CompanionPlugin extends Plugin {
 @Inject private Client client;
 @Inject private ConfigManager configManager;
 @Inject private CompanionConfig config;
 @Inject private OkHttpClient http;
 @Inject private Gson gson;
 private final AtomicBoolean requestPending=new AtomicBoolean();
 private final Object queueLock=new Object();
 @Inject private ClientToolbar toolbar;
 @Inject private ScheduledExecutorService executor;
 private static final String ORIGIN="https://runeledger-sync.runeledger-cloud.workers.dev";
 private final Object connectionLock=new Object();
 private volatile Connection connection;
 private volatile boolean running,storageReady;
 private volatile long generation;
 private volatile String pendingCode="";
 private volatile Call currentCall;
 private PairingPanel panel;
 private NavigationButton navigation;
 private static final class Connection {
  final String rsn,token;
  Connection(String rsn,String token){this.rsn=rsn;this.token=token;}
 }
 private boolean validConnection(Connection c){return c!=null&&c.rsn!=null&&c.rsn.matches("[A-Za-z0-9 _-]{1,12}")&&c.token!=null&&c.token.matches("[A-Za-z0-9_-]{43}");}
 private Filepath connectionFile() throws java.io.IOException{Filepath directory=getPluginDirectory();directory.createDirectories();return directory.joinSegment("connection.json");}
 private void setStatus(String message){PairingPanel p=panel;if(p!=null)SwingUtilities.invokeLater(()->p.setStatus(message));}
 private BufferedImage icon(){BufferedImage image=new BufferedImage(24,24,BufferedImage.TYPE_INT_ARGB);Graphics2D g=image.createGraphics();g.setColor(new Color(40,70,51));g.fillRoundRect(1,1,22,22,6,6);g.setColor(new Color(229,191,117));g.setFont(g.getFont().deriveFont(java.awt.Font.BOLD,16));g.drawString("R",6,18);g.dispose();return image;}
 @Override protected void startUp(){
  running=true;storageReady=false;connection=null;pendingCode="";final long version=++generation;
  panel=new PairingPanel(code->{if(running&&config.enabled()&&storageReady&&connection==null&&code.matches("[A-Za-z0-9_-]{43}")){pendingCode=code;setStatus("Waiting for an in-game login and pairing.");}else setStatus("Enable sync, wait for local storage, and disconnect any previous pairing first.");},this::disconnectLocal);
  navigation=NavigationButton.builder().tooltip("RuneLedger Sync").icon(icon()).priority(8).panel(panel).build();
  toolbar.addNavigation(navigation);
  executor.execute(()->{
   try{
    Filepath file=connectionFile();Connection saved=null;
    if(file.exists()&&file.size()<=1024){try(BufferedReader reader=file.openBufferedReader()){saved=gson.fromJson(reader,Connection.class);}}
    synchronized(connectionLock){if(!running||generation!=version)return;connection=validConnection(saved)?saved:null;storageReady=true;}
    setStatus(connection==null?"Not paired":"Paired to "+connection.rsn);
   }catch(Exception e){setStatus("Local storage unavailable. Reconnect after restarting.");}
  });
 }
 private void disconnectLocal(){
  final long version;
  synchronized(connectionLock){connection=null;pendingCode="";storageReady=false;version=++generation;Call call=currentCall;if(call!=null)call.cancel();}
  synchronized(queueLock){clearObservationState();}
  executor.execute(()->{
   synchronized(connectionLock){if(!running||generation!=version)return;try{connectionFile().deleteIfExists();storageReady=true;setStatus("Locally disconnected. Revoke on your phone to delete server data.");}catch(Exception e){setStatus("Could not remove local pairing. Revoke on your phone.");}}
  });
 }
 private void clearObservationState(){lootQueue.clear();pendingBank=null;activeRsn="";activePair="";lastSent="";lastBankSent="";lastProgressSent="";progressReadyAt=0;}
 private final ArrayDeque<Map<String,Object>> lootQueue=new ArrayDeque<>();
 private volatile long nextAttemptAt;
 private volatile int failures;
 private volatile String lastSent="",lastBankSent="",lastProgressSent="";
 private String activeRsn="",activePair="";
 private long checkedAt,lastBankObservation,lastProgressObservation,progressReadyAt;
 private Map<String,Object> pendingBank;
 @Provides CompanionConfig config(ConfigManager cm){return cm.getConfig(CompanionConfig.class);}
 private boolean normalWorld(){return running&&storageReady&&config.enabled()&&client.getGameState()==GameState.LOGGED_IN&&client.getLocalPlayer()!=null&&!client.getWorldType().contains(WorldType.SEASONAL)&&!client.getWorldType().contains(WorldType.DEADMAN)&&!client.getWorldType().contains(WorldType.TOURNAMENT_WORLD)&&!client.getWorldType().contains(WorldType.BETA_WORLD);}
 private boolean ready(){Connection c=connection;return normalWorld()&&validConnection(c)&&c.rsn.equalsIgnoreCase(client.getLocalPlayer().getName());}
 /** Drop pending local data on account or pairing change, preventing accidental cross-account upload. */
 private boolean establishIdentity(){
  if(!ready())return false;
  String rsn=client.getLocalPlayer().getName();
  if(rsn==null)return false;
  Connection paired=connection;if(paired==null)return false;String pair=paired.token;
  synchronized(queueLock){
   if(!rsn.equalsIgnoreCase(activeRsn)||!pair.equals(activePair)){
    lootQueue.clear();pendingBank=null;lastSent="";lastBankSent="";lastBankObservation=0;lastProgressObservation=0;lastProgressSent="";progressReadyAt=System.currentTimeMillis()/1000+10;
    activeRsn=rsn;activePair=pair;
   }
  }
  return true;
 }
 private Map<String,Object> readItem(int id,int quantity){
  if(id<0||quantity<=0)return null;
  ItemComposition def=client.getItemDefinition(id);
  String name=def==null?"":ObservationRecords.cleanName(def.getName());
  return name.isEmpty()?null:ObservationRecords.item(id,name,quantity);
 }
 private void captureBank(ItemContainer container){
  if(container==null)return;
  Widget bank=client.getWidget(InterfaceID.Bankmain.ITEMS);
  // Only a visible open normal bank, never an unknown/closed container or GIM shared storage.
  if(bank==null||bank.isHidden())return;
  List<Map<String,Object>> entries=new ArrayList<>();
  for(Item item:container.getItems()){
   if(item==null||item.getId()<0||item.getQuantity()<=0)continue;
   Map<String,Object> row=readItem(item.getId(),item.getQuantity());
   if(row==null)return; // partial/unknown snapshots must never erase bank rows
   entries.add(row);
  }
  List<Map<String,Object>> items=ObservationRecords.aggregate(entries);
  String signature=gson.toJson(items);
  synchronized(queueLock){
   if(signature.equals(lastBankSent)&&pendingBank==null)return;
   if(pendingBank!=null&&signature.equals(gson.toJson(pendingBank.get("items"))))return;
   pendingBank=new LinkedHashMap<>();
   lastBankObservation=Math.max(System.currentTimeMillis()/1000,lastBankObservation+1);
   pendingBank.put("observedAt",lastBankObservation);pendingBank.put("items",items);
  }
 }
 @Subscribe public void onItemContainerChanged(ItemContainerChanged e){
  if(e.getContainerId()!=InventoryID.BANK||!config.bankSync()||!establishIdentity())return;
  try{captureBank(e.getItemContainer());}catch(Exception ignored){}
 }
 private void enqueue(Map<String,Object> event){
  synchronized(queueLock){
   if(lootQueue.size()>=500)return; // bounded memory; overflow/restart is a documented pilot limitation
   lootQueue.addLast(event);
  }
 }
 @Subscribe public void onLootReceived(LootReceived e){
  if(!config.lootSync()||!establishIdentity()||e.getType()==null||e.getItems()==null)return;
  String kind=e.getType().name(),source=ObservationRecords.cleanName(e.getName());
  // PLAYER events may carry another user's identity, so omit PvP entirely.
  if("PLAYER".equals(kind)||source.isEmpty()||e.getItems().isEmpty())return;
  try{
   List<Map<String,Object>> entries=new ArrayList<>();
   for(ItemStack stack:e.getItems()){
    Map<String,Object> row=readItem(stack.getId(),stack.getQuantity());if(row!=null)entries.add(row);
   }
   List<Map<String,Object>> items=ObservationRecords.aggregate(entries);
   if(!items.isEmpty()&&items.size()<=100)enqueue(ObservationRecords.event(UUID.randomUUID().toString(),source,kind,System.currentTimeMillis()/1000,items));
  }catch(Exception ignored){}
 }
 @Subscribe public void onChatMessage(ChatMessage e){
  if(!config.collectionSync()||e.getType()!=ChatMessageType.GAMEMESSAGE||!establishIdentity())return;
  if(e.getName()!=null&&!e.getName().isEmpty()||e.getSender()!=null&&!e.getSender().isEmpty())return;
  String name=ObservationRecords.collectionItem(e.getMessage());
  if(name==null)return;
  // Game message gives a name, not a trustworthy ID. Do not guess or claim a bank quantity.
  enqueue(ObservationRecords.event(UUID.randomUUID().toString(),"Collection log","COLLECTION_LOG",System.currentTimeMillis()/1000,Collections.singletonList(ObservationRecords.item(null,name,1))));
 }
 private List<Map<String,Object>> readPatches(){
  Integer off=configManager.getRSProfileConfiguration("timetracking","farmTickOffset",int.class);
  Integer prec=configManager.getRSProfileConfiguration("timetracking","farmTickOffsetPrecision",int.class);
  List<Map<String,Object>> patches=new ArrayList<>();
  for(HerbSnapshot.Patch p:HerbSnapshot.PATCHES){
   Map<String,Object> record=HerbSnapshot.decode(p,configManager.getRSProfileConfiguration("timetracking",p.id()),off,prec);
   if(record!=null)patches.add(record);
  }
  return patches;
 }
 @Override protected void shutDown(){
  synchronized(connectionLock){running=false;storageReady=false;generation++;pendingCode="";connection=null;Call call=currentCall;if(call!=null)call.cancel();}
  synchronized(queueLock){clearObservationState();}
  if(navigation!=null)toolbar.removeNavigation(navigation);
  navigation=null;panel=null;
 }
 @Subscribe public void onConfigChanged(ConfigChanged e){
  if(!CompanionConfig.GROUP.equals(e.getGroup()))return;
  synchronized(queueLock){
   if(!config.enabled()){
    pendingCode="";clearObservationState();
    Call call=currentCall;if(call!=null)call.cancel();
   }else{
    if(!config.bankSync())pendingBank=null;
    lootQueue.removeIf(row->"COLLECTION_LOG".equals(row.get("kind"))?!config.collectionSync():!config.lootSync());
   }
  }
 }
 @Subscribe public void onGameTick(GameTick event){
  if(!normalWorld()){progressReadyAt=0;return;}
  long now=System.currentTimeMillis()/1000;
  if(progressReadyAt==0)progressReadyAt=now+10;
  if(now-checkedAt<5)return;checkedAt=now;
  Connection paired=connection;
  if(paired==null){
   String code=pendingCode;if(code.isEmpty()||now<nextAttemptAt||requestPending.get())return;
   Map<String,Object> pairBody=new LinkedHashMap<>();pairBody.put("code",code);pairBody.put("rsn",client.getLocalPlayer().getName());request("/v1/pair",null,pairBody,true,"","",null,Collections.emptyList());return;
  }
  if(!establishIdentity())return;
  if(config.bankSync()&&now>=nextAttemptAt)try{captureBank(client.getItemContainer(InventoryID.BANK));}catch(Exception ignored){}
  synchronized(queueLock){
   if(!config.bankSync())pendingBank=null;
   lootQueue.removeIf(e->"COLLECTION_LOG".equals(e.get("kind"))?!config.collectionSync():!config.lootSync());
  }
  if(requestPending.get()||now<nextAttemptAt)return;
  Map<String,Object> body=new LinkedHashMap<>();body.put("rsn",client.getLocalPlayer().getName());
  String patchSignature="";
  if(config.patchSync()){
   List<Map<String,Object>> patches=readPatches();
   if(!patches.isEmpty()){
    patchSignature=gson.toJson(patches);
    if(!patchSignature.equals(lastSent))body.put("patches",patches);
    else patchSignature="";
   }
  }
  String progressSignature="";
  if(config.progressSync()&&now>=progressReadyAt){
   Map<String,Object> progress=null;
   try{progress=ProgressSnapshot.capture(client);}catch(RuntimeException ignored){}
   if(progress!=null){
    progressSignature=gson.toJson(progress);
    if(!progressSignature.equals(lastProgressSent)){
     lastProgressObservation=Math.max(now,lastProgressObservation+1);
     progress.put("observedAt",lastProgressObservation);body.put("progress",progress);
    }else progressSignature="";
   }
  }
  Map<String,Object> bank;
  List<Map<String,Object>> batch=new ArrayList<>();
  synchronized(queueLock){
   bank=pendingBank;
   if(bank!=null)body.put("bank",bank);
   for(Map<String,Object> entry:lootQueue){if(batch.size()>=25)break;batch.add(entry);}
   if(!batch.isEmpty())body.put("loot",batch);
  }
  if(body.size()==1)return;
  request("/v1/observations",paired.token,body,false,patchSignature,progressSignature,bank,batch);
 }
 private void retry(){
  failures=Math.min(failures+1,7);
  nextAttemptAt=System.currentTimeMillis()/1000+Math.min(300,60L<<failures);
 }
 private void request(String path,String token,Map<String,?> body,boolean pairing,String patchSignature,String progressSignature,Map<String,Object> bank,List<Map<String,Object>> batch){
  final long version=generation;
  if(!running||!config.enabled()||!requestPending.compareAndSet(false,true))return;
  final String pairingRsn=pairing?client.getLocalPlayer().getName():"";
  nextAttemptAt=System.currentTimeMillis()/1000+(pairing?15:60);
  Request.Builder b=new Request.Builder().url(ORIGIN+path).post(RequestBody.create(MediaType.parse("application/json"),gson.toJson(body)));
  if(token!=null)b.header("Authorization","Bearer "+token);
  Call call=http.newBuilder().followRedirects(false).followSslRedirects(false).build().newCall(b.build());
  currentCall=call;
  call.enqueue(new Callback(){
   public void onFailure(Call call,java.io.IOException error){if(running&&generation==version)retry();requestPending.set(false);}
   public void onResponse(Call call,Response response){try(Response close=response){
    if(!running||generation!=version||!config.enabled()||call.isCanceled())return;
    if(!response.isSuccessful()){
      if(response.code()==401){if(pairing){pendingCode="";setStatus("Pairing code expired or invalid. Create a new code.");}else setStatus("Pairing no longer authorized. Disconnect locally and pair again.");}
      retry();return;
    }
    if(pairing&&response.body()!=null){
      Map<?,?> json=gson.fromJson(response.peekBody(4096).string(),Map.class);Object received=json.get("sourceToken");
      if(received instanceof String){
       Connection paired=new Connection(pairingRsn,(String)received);
       if(validConnection(paired)){
        synchronized(connectionLock){
         if(!running||generation!=version||!config.enabled())return;
         Filepath target=connectionFile();Filepath temporary=getPluginDirectory().createTempFile("connection-",".tmp");
         try{temporary.write(gson.toJson(paired));try{temporary.moveTo(target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(java.nio.file.AtomicMoveNotSupportedException e){temporary.moveTo(target,StandardCopyOption.REPLACE_EXISTING);}}
         finally{temporary.deleteIfExists();}
         connection=paired;pendingCode="";setStatus("Paired to "+paired.rsn);
        }
       }
      }
    }else if(token!=null&&connection!=null&&token.equals(connection.token)){
     synchronized(queueLock){
      if(!patchSignature.isEmpty()){lastSent=patchSignature;}
      if(!progressSignature.isEmpty())lastProgressSent=progressSignature;
      if(bank!=null){lastBankSent=gson.toJson(bank.get("items"));if(pendingBank==bank)pendingBank=null;}
      lootQueue.removeAll(batch);
     }
     setStatus("Last sync: "+java.time.LocalTime.now().withNano(0).toString());
    }
    failures=0;
   }catch(Exception ignored){retry();if(pairing){pendingCode="";setStatus("Pairing could not be saved. Revoke on your phone before retrying.");}else setStatus("Sync temporarily unavailable. Retrying later.");}finally{requestPending.set(false);}}
  });
 }
}
