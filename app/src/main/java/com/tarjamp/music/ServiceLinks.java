package com.tarjamp.music;

import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import org.json.*;
import java.util.*;

/** Opens only resolved provider identifiers. Search is explicit when an exact ID is unavailable. */
final class ServiceLinks {
 static void show(MainActivity h,JSONObject item,boolean album){
  String artist=item.optString("artistName"),title=album?ReleaseLink.clean(item.optString("collectionName")):item.optString("trackName");
  if(artist.trim().isEmpty()||title.trim().isEmpty())return;
  h.actionSheet(title,artist,new String[]{"Murglar · найти совпадение","Deezer · открыть релиз","Яндекс Музыка · открыть релиз","Копировать название"},new String[]{"search","album","search","edit"},i->{
   if(i==0){if(album)ReleaseLink.open(h,item);else ServicePicker.find(h,artist,title);}
   else if(i==1)deezer(h,item,album,false);
   else if(i==2)yandex(h,item,album);
   else TsunaDiscovery.copy(h,artist+" — "+title);
  });
 }
 // MusicBrainz public URL relations can supply actual provider IDs without
 // guessing an ID or using undocumented authenticated Yandex endpoints.
 static final java.util.concurrent.ExecutorService YANDEX=java.util.concurrent.Executors.newSingleThreadExecutor();
 static long lastMbRequest;
 static JSONObject mb(String path)throws Exception{
  long wait=1100-(android.os.SystemClock.elapsedRealtime()-lastMbRequest);if(wait>0)Thread.sleep(wait);
  lastMbRequest=android.os.SystemClock.elapsedRealtime();
  return new JSONObject(new String(OnlineArt.read("https://musicbrainz.org/ws/2/"+path,700000,3500,3500),java.nio.charset.StandardCharsets.UTF_8));
 }
 static String quoted(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"")+"\"";}
 static Uri yandexUri(String raw,boolean album){
  Uri u=Uri.parse(raw);String host=u.getHost(),path=u.getPath();
  if(!"https".equals(u.getScheme())||!("music.yandex.ru".equals(host)||"music.yandex.com".equals(host))||path==null)return null;
  if(!path.matches(album?"/album/[0-9]+/?":"/album/[0-9]+/track/[0-9]+/?"))return null;
  return Uri.parse("https://music.yandex.ru"+path);
 }
 static Uri resolveYandex(JSONObject item,boolean album)throws Exception{
  String artist=item.optString("artistName"),title=album?ReleaseLink.clean(item.optString("collectionName")):item.optString("trackName");
  String entity=album?"release":"recording";String query=(album?"release:":"recording:")+quoted(title)+" AND artist:"+quoted(artist);
  JSONArray hits=mb(entity+"?fmt=json&limit=12&query="+OnlineArt.encode(query)).optJSONArray(album?"releases":"recordings");if(hits==null)return null;
  String id="";int best=-1;boolean ambiguous=false;
  for(int i=0;i<hits.length();i++){JSONObject x=hits.optJSONObject(i);if(x==null)continue;String candidate=x.optString("id");if(!candidate.matches("[0-9a-f-]{36}"))continue;
   if(!TsunaCatalog.normalize(album?ReleaseLink.clean(x.optString("title")):x.optString("title")).equals(TsunaCatalog.normalize(title)))continue;
   JSONArray credits=x.optJSONArray("artist-credit");boolean artistMatch=false;if(credits!=null)for(int j=0;j<credits.length();j++){JSONObject credit=credits.optJSONObject(j);if(credit==null)continue;if(TsunaCatalog.normalize(credit.optString("name")).equals(TsunaCatalog.normalize(artist)))artistMatch=true;}
   if(!artistMatch)continue;
   int rank=x.optInt("score");
   if(!album&&item.optInt("trackTimeMillis")>0&&x.optInt("length")>0){int delta=Math.abs(item.optInt("trackTimeMillis")-x.optInt("length"));if(delta>12000)continue;if(delta<3500)rank+=12;}
   if(rank>best){best=rank;id=candidate;ambiguous=false;}else if(rank==best&&!candidate.equals(id))ambiguous=true;
  }
  if(id.isEmpty()||ambiguous)return null;
  JSONArray relations=mb(entity+"/"+id+"?fmt=json&inc=url-rels").optJSONArray("relations");if(relations==null)return null;
  Uri found=null;for(int i=0;i<relations.length();i++){JSONObject relation=relations.optJSONObject(i);if(relation==null||relation.optJSONObject("url")==null)continue;Uri u=yandexUri(relation.optJSONObject("url").optString("resource"),album);if(u==null)continue;if(found!=null&&!found.equals(u))return null;found=u;}
  return found;
 }
 static void yandex(MainActivity h,JSONObject item,boolean album){
  Uri direct=yandexUri(item.optString("yandexUrl"),album);if(direct!=null){launch(h,direct,"ru.yandex.music");return;}
  if(!TsunaCatalog.enabled(h)){Toast.makeText(h,"Сетевой поиск отключён",0).show();return;}
  String query=item.optString("artistName")+" "+(album?ReleaseLink.clean(item.optString("collectionName")):item.optString("trackName"));
  Toast.makeText(h,"Ищем прямую ссылку Яндекс Музыки…",0).show();
  YANDEX.execute(()->{Uri found=null;try{found=resolveYandex(item,album);}catch(Exception ignored){}final Uri match=found;h.runOnUiThread(()->{
   if(h.destroyed||h.isFinishing())return;
   if(match!=null)launch(h,match,"ru.yandex.music");
   else{Toast.makeText(h,"Точная ссылка не найдена · открываем поиск",Toast.LENGTH_LONG).show();launch(h,Uri.parse("https://music.yandex.ru/search?text="+Uri.encode(query)),"ru.yandex.music");}
  });});
 }
 static void launch(MainActivity h,Uri uri,String pkg){
  if(h.destroyed||h.isFinishing())return;
  try{h.startActivity(new Intent(Intent.ACTION_VIEW,uri).setPackage(pkg));return;}catch(RuntimeException ignored){}
  try{h.startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(RuntimeException ex){Toast.makeText(h,"Нет приложения для открытия ссылки",Toast.LENGTH_SHORT).show();}
 }
 static void deezer(MainActivity h,JSONObject item,boolean album,boolean murglar){
  String artist=item.optString("artistName"),title=album?ReleaseLink.clean(item.optString("collectionName")):item.optString("trackName");String query=artist+" "+title;
  if(!TsunaCatalog.enabled(h)){Toast.makeText(h,"Сетевой поиск отключён",0).show();return;}
  Toast.makeText(h,"Ищем точное совпадение…",Toast.LENGTH_SHORT).show();
  MurglarFeed.IO.execute(()->{
   long id=0;int best=-1;boolean ambiguous=false;
   try{String endpoint="https://api.deezer.com/search/"+(album?"album":"track")+"?limit=30&q="+OnlineArt.encode(query);
    JSONArray data=new JSONObject(new String(OnlineArt.read(endpoint,500000,3500,3500),java.nio.charset.StandardCharsets.UTF_8)).optJSONArray("data");
    if(data!=null)for(int j=0;j<data.length();j++){JSONObject x=data.optJSONObject(j);if(x==null||x.optJSONObject("artist")==null)continue;String credit=x.optJSONObject("artist").optString("name");
     if(!MurglarFeed.matchesArtist(credit,artist)||!(album?TsunaCatalog.normalize(ReleaseLink.clean(x.optString("title"))).equals(TsunaCatalog.normalize(title)):TsunaCatalog.songTitle(x.optString("title")).equals(TsunaCatalog.songTitle(title))))continue;
     int rank=1;if(!album&&x.optJSONObject("album")!=null&&TsunaCatalog.normalize(x.optJSONObject("album").optString("title")).equals(TsunaCatalog.normalize(item.optString("collectionName"))))rank+=3;
     if(!album&&item.optInt("trackTimeMillis")>0&&Math.abs(x.optInt("duration")-item.optInt("trackTimeMillis")/1000)<4)rank+=2;
     long candidate=x.optLong("id");if(candidate<=0)continue;
     if(rank>best){best=rank;id=candidate;ambiguous=false;}else if(rank==best&&candidate!=id)ambiguous=true;
    }
   }catch(Exception ignored){}
   final long exact=ambiguous?0:id;h.runOnUiThread(()->{if(h.destroyed||h.isFinishing())return;
     if(exact>0)launch(h,Uri.parse("https://www.deezer.com/"+(album?"album/":"track/")+exact),murglar?"com.badmanners.murglar":"deezer.android.app");
     else{Toast.makeText(h,"Точный объект не найден · открываем поиск",Toast.LENGTH_LONG).show();launch(h,Uri.parse("https://www.deezer.com/search/"+Uri.encode(query)),"deezer.android.app");}
   });
  });
 }
}
