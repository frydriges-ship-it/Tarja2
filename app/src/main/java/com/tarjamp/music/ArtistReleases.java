package com.tarjamp.music;

import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;

final class ArtistReleases extends LinearLayout implements SharedPreferences.OnSharedPreferenceChangeListener {
    final MainActivity h;
    final String artist;
    final SharedPreferences catalog;
    ArtistReleases(MainActivity host,String artist){
        super(host);
        this.h=host;this.artist=artist;
        catalog=TsunaCatalog.prefs(host);
        setOrientation(VERTICAL);
        render();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        catalog.registerOnSharedPreferenceChangeListener(this);
        if(TsunaCatalog.enabled(h)&&System.currentTimeMillis()-catalog.getLong("checked:"+TsunaCatalog.normalize(artist),0)>21600000L)
            TsunaReleaseJob.refreshArtist(h,artist);
    }
    @Override protected void onDetachedFromWindow(){
        catalog.unregisterOnSharedPreferenceChangeListener(this);
        super.onDetachedFromWindow();
    }
    public void onSharedPreferenceChanged(SharedPreferences p,String key){
        if(key!=null&&(key.equals("releases")||key.equals("releaseStatus:"+TsunaCatalog.normalize(artist))))render();
    }
    void render(){
        removeAllViews();
        boolean subscribed=TsunaCatalog.isFollowing(h,artist);
        h.add(this,h.settingsLink(subscribed?"heartFill":"heart",subscribed?"Уведомления включены":"Следить за релизами",artist,()->{
            TsunaDiscovery.follow(h,artist);render();
        }));
        HashSet<String> albums=new HashSet<>();
        for(Track t:h.tracks)if(WaveSelection.sameArtist(t.artist,artist))albums.add(TsunaCatalog.normalize(t.album));
        LinkedHashMap<String,JSONObject> byAlbum=new LinkedHashMap<>();
        for(String source:new String[]{"releases","feedReleases"}){
            JSONArray data=TsunaCatalog.read(h,source);
            for(int i=0;i<data.length();i++){
                JSONObject x=data.optJSONObject(i);
                if(x!=null&&WaveSelection.sameArtist(artist,x.optString("artistName")))byAlbum.putIfAbsent(TsunaCatalog.normalize(x.optString("collectionName")),x);
            }
        }
        ArrayList<JSONObject> items=new ArrayList<>(byAlbum.values());
        items.sort((a,b)->Long.compare(TsunaCatalog.releaseTime(b),TsunaCatalog.releaseTime(a)));
        if(items.isEmpty())h.add(this,h.text(TsunaCatalog.releaseStatus(h,artist),13,h.muted));
        for(int i=0;i<Math.min(8,items.size());i++){
            JSONObject x=items.get(i);
            String name=x.optString("collectionName"),date=x.optString("releaseDate");
            long age=System.currentTimeMillis()-TsunaCatalog.releaseTime(x);
            String state=albums.contains(TsunaCatalog.normalize(name))?"В медиатеке":age<0?"Скоро":age<2592000000L?"Новый релиз":"Альбом";
            h.add(this,h.settingsLink("album",name,state+" · "+date.substring(0,Math.min(10,date.length())),()->AlbumTracks.show(h,x)));
        }
        h.gap(this,12);
    }
}
