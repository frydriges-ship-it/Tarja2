package com.tarjamp.music;

import android.content.Context;
import java.util.*;
import java.util.concurrent.*;
import java.net.*;
import org.json.*;

final class Discography {
    static final ExecutorService worker=Executors.newSingleThreadExecutor();
    static final Set<String> pending=ConcurrentHashMap.newKeySet();
    static final String[] types={"Студийные альбомы","Синглы и EP","Концертные записи","Сборники","Другие издания"};
    static String key(String artist){return "discography2:"+TsunaCatalog.normalize(artist);}
    static String title(String value){
        return TsunaCatalog.normalize(value.replaceFirst("(?iu) *- *(single|ep)$","").replaceFirst("(?iu) *[(](deluxe|special edition|remastered|expanded|anniversary).*",""));
    }
    static int guess(String name){
        String n=name.toLowerCase(Locale.ROOT);
        if(n.matches(".*(\\blive\\b|концерт|unplugged|in concert).*"))return 2;
        if(n.matches(".*(greatest hits|best of|anthology|сборник|compilation).*"))return 3;
        if(n.matches(".*- (ep|single)$"))return 1;
        return 4;
    }
    static void request(Context context,String artist,boolean force){
        Context c=context.getApplicationContext();
        String key=key(artist);
        if(!TsunaCatalog.enabled(c)||!force&&System.currentTimeMillis()-TsunaCatalog.prefs(c).getLong(key+":time",0)<86400000L||!pending.add(key))return;
        worker.execute(()->{
            try{
                LinkedHashMap<String,JSONObject> albums=new LinkedHashMap<>();
                for(String region:new LinkedHashSet<>(Arrays.asList(TsunaCatalog.country(),"us","de"))){
                    if(!TsunaCatalog.enabled(c))return;
                    try{
                        JSONArray found=TsunaCatalog.search(artist,true,region);
                        long id=0;
                        for(JSONObject x:TsunaReleaseJob.matches(found,artist)){
                            if(id==0)id=x.optLong("artistId");
                            add(albums,x,region);
                        }
                        if(id>0){
                            JSONArray more=TsunaCatalog.fetch("https://itunes.apple.com/lookup?id="+id+"&entity=album&limit=200&country="+region);
                            for(JSONObject x:TsunaReleaseJob.matches(more,artist))add(albums,x,region);
                        }
                    }catch(Exception ignored){}
                    if(!albums.isEmpty())save(c,key,albums,false);
                }
                if(!TsunaCatalog.enabled(c))return;
                try{
                    String query="artistname:\""+artist.replace("\""," ")+"\" AND primarytype:album";
                    JSONArray data=TsunaCatalog.fetch("https://musicbrainz.org/ws/2/release-group/?fmt=json&limit=100&query="+URLEncoder.encode(query,"UTF-8"),"release-groups");
                    if(data!=null)for(int i=0;i<data.length();i++){
                        JSONObject group=data.getJSONObject(i);
                        JSONArray credits=group.optJSONArray("artist-credit");
                        if(credits==null||credits.length()==0||!WaveSelection.sameArtist(artist,credits.getJSONObject(0).optString("name")))continue;
                        String name=group.optString("title"),date=group.optString("first-release-date");
                        if(name.isEmpty()||date.length()<4)continue;
                        JSONArray secondary=group.optJSONArray("secondary-types");
                        String tags=String.valueOf(secondary);
                        int type=tags.contains("Live")?2:tags.contains("Compilation")?3:secondary!=null&&secondary.length()==0?0:4;
                        String k=title(name);
                        JSONObject x=albums.get(k);
                        if(x==null)x=new JSONObject().put("collectionName",name).put("artistName",artist).put("mbid",group.optString("id"));
                        if(date.length()==4)date+="-01-01";else if(date.length()==7)date+="-01";
                        x.put("releaseDate",date+"T00:00:00Z").put("category",type);
                        albums.put(k,x);
                    }
                }catch(Exception ignored){}
                if(!albums.isEmpty()&&TsunaCatalog.enabled(c))save(c,key,albums,true);
            }finally{
                pending.remove(key);
                TsunaCatalog.prefs(c).edit().putLong(key+":done",System.currentTimeMillis()).apply();
            }
        });
    }
    static void add(Map<String,JSONObject> albums,JSONObject x,String region)throws JSONException{
        String name=x.optString("collectionName");
        if(name.isEmpty())return;
        String k=title(name);
        if(guess(name)==1)k+=":single";
        albums.putIfAbsent(k,x.put("region",region).put("category",guess(name)));
    }
    static void save(Context c,String key,LinkedHashMap<String,JSONObject> albums,boolean complete){
        if(!TsunaCatalog.enabled(c))return;
        JSONArray old=TsunaCatalog.read(c,key);
        LinkedHashMap<String,JSONObject> merged=new LinkedHashMap<>(albums);
        for(int i=0;i<old.length();i++){
            JSONObject x=old.optJSONObject(i);if(x==null)continue;
            String k=title(x.optString("collectionName"))+(x.optInt("category")==1?":single":"");
            JSONObject fresh=merged.get(k);
            if(fresh==null||fresh.optInt("category")==4&&x.optInt("category")==0&&x.optLong("collectionId")>0)merged.put(k,x);
        }
        android.content.SharedPreferences.Editor e=TsunaCatalog.prefs(c).edit().putString(key,new JSONArray(merged.values()).toString());
        if(complete)e.putLong(key+":time",System.currentTimeMillis());
        e.apply();
    }
}
