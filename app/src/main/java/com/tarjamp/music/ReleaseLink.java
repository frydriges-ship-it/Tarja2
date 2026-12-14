package com.tarjamp.music;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.DocumentsContract;
import android.widget.Toast;
import java.util.*;
import org.json.*;

final class ReleaseLink {
    private static final String APP="com.badmanners.murglar";
    private static final String DIR=DocumentsContract.Document.MIME_TYPE_DIR;
    private static final Map<MainActivity,CancellationSignal> requests=new WeakHashMap<>();
    static String clean(String title){
        return title.replaceFirst("(?iu)\\s*[-–—]\\s*(single|ep|сингл)\\s*$","").trim();
    }
    static void open(MainActivity h,JSONObject album){
        String artist=album.optString("artistName").trim(),title=clean(album.optString("collectionName"));
        if(title.isEmpty()||artist.isEmpty())return;
        if(!TsunaCatalog.enabled(h)){Toast.makeText(h,"Сетевой поиск отключён",0).show();return;}
        List<String> services=MurglarFeed.artistSources(h);
        CancellationSignal signal=new CancellationSignal();
        CancellationSignal previous=requests.put(h,signal);
        if(previous!=null)previous.cancel();
        String query=artist+" "+title;
        Toast.makeText(h,"Ищем релиз · "+title,0).show();
        Runnable fallback=()->{
            if(requests.get(h)!=signal)return;
            requests.remove(h);signal.cancel();
            if(h.destroyed||h.isFinishing()||!h.getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))return;
            h.actionSheet(title,"Прямой переход недоступен",new String[]{"Искать в Murglar","Подключить сервис","Скопировать название"},
                new String[]{"search","folder","info"},i->{if(i==0)MurglarFeed.searchSource(h,query);else if(i==1)ServiceLibrary.show(h);else TsunaDiscovery.copy(h,query);});
        };
        h.timer.postDelayed(fallback,8500);
        MurglarFeed.IO.execute(()->{
            LinkedHashSet<Uri> links=new LinkedHashSet<>();
            for(String raw:services){
                if(signal.isCanceled())return;
                try{
                    Uri tree=Uri.parse(raw);String root=DocumentsContract.getTreeDocumentId(tree);
                    Uri search=DocumentsContract.buildSearchDocumentsUri(MurglarFeed.AUTHORITY,root,query);
                    try(Cursor c=MurglarFeed.metadataCursor(h,search,signal)){
                        for(int i=0;c!=null&&i<80&&c.moveToNext();i++){
                            signal.throwIfCanceled();
                            if(!DIR.equals(MurglarFeed.field(c,"mime_type")))continue;
                            String[] parts=MurglarFeed.splitCredit(MurglarFeed.field(c,"_display_name"));
                            String by=MurglarFeed.field(c,"artist"),name=MurglarFeed.field(c,"album");
                            if(by.isEmpty())by=parts[0];
                            if(name.isEmpty())name=MurglarFeed.field(c,"title");
                            if(name.isEmpty())name=parts[1];
                            String id=MurglarFeed.field(c,"document_id");
                            if(!id.isEmpty()&&MurglarFeed.matchesArtist(by,artist)&&TsunaCatalog.normalize(clean(name)).equals(TsunaCatalog.normalize(title))){
                                links.add(DocumentsContract.buildDocumentUriUsingTree(tree,id));break;
                            }
                        }
                    }
                }catch(Exception ignored){}
                if(!links.isEmpty())break;
            }
            if(signal.isCanceled())return;
            // Do not hand an Apple collection id to a different catalogue.
            Intent probe=new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.deezer.com/album/1")).setPackage(APP);
            if(probe.resolveActivity(h.getPackageManager())!=null)try{
                String url="https://api.deezer.com/search/album?limit=12&q="+OnlineArt.encode(query);
                JSONArray data=new JSONObject(new String(OnlineArt.read(url,500000,2300,2600),java.nio.charset.StandardCharsets.UTF_8)).getJSONArray("data");
                for(int i=0;i<data.length();i++){
                    JSONObject record=data.getJSONObject(i);
                    if(!MurglarFeed.matchesArtist(record.getJSONObject("artist").optString("name"),artist)||
                       !TsunaCatalog.normalize(clean(record.optString("title"))).equals(TsunaCatalog.normalize(title)))continue;
                    long id=record.optLong("id");if(id>0)links.add(Uri.parse("https://www.deezer.com/album/"+id));
                }
            }catch(Exception ignored){}
            h.runOnUiThread(()->{
                if(requests.get(h)!=signal||h.destroyed||h.isFinishing())return;
                h.timer.removeCallbacks(fallback);
                if(!h.getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)){requests.remove(h);return;}
                for(Uri link:links)try{
                    Intent intent=new Intent(Intent.ACTION_VIEW).setPackage(APP);
                    if("content".equals(link.getScheme()))intent.setDataAndType(link,DIR);else intent.setData(link);
                    if(intent.resolveActivity(h.getPackageManager())==null)continue;
                    h.startActivity(intent);requests.remove(h);return;
                }catch(RuntimeException ignored){}
                fallback.run();
            });
        });
    }
}
