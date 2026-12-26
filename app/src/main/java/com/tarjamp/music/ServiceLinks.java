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
  h.actionSheet(title,artist,new String[]{"Murglar · найти совпадение","Deezer · открыть релиз","Яндекс Музыка · поиск","Копировать название"},new String[]{"search","album","search","edit"},i->{
   if(i==0){if(album)ReleaseLink.open(h,item);else ServicePicker.find(h,artist,title);}
   else if(i==1)deezer(h,item,album,false);
   else if(i==2){String provided=item.optString("yandexUrl");Uri uri=Uri.parse(provided);if("https".equals(uri.getScheme())&&"music.yandex.ru".equals(uri.getHost())&&uri.getPath()!=null&&uri.getPath().startsWith("/album/"))launch(h,uri,"ru.yandex.music");else launch(h,Uri.parse("https://music.yandex.ru/search?text="+Uri.encode(artist+" "+title)),"ru.yandex.music");}
   else TsunaDiscovery.copy(h,artist+" — "+title);
  });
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
