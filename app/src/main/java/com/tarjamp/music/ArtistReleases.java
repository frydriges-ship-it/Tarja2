package com.tarjamp.music;

import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;

final class ArtistReleases extends LinearLayout implements SharedPreferences.OnSharedPreferenceChangeListener {
    final MainActivity h;
    final Set<Integer> expanded=new HashSet<>();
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
        Discography.request(h,artist,false);
        catalog.registerOnSharedPreferenceChangeListener(this);
        if(TsunaCatalog.enabled(h)&&System.currentTimeMillis()-catalog.getLong("checked:"+TsunaCatalog.normalize(artist),0)>21600000L)
            TsunaReleaseJob.refreshArtist(h,artist);
    }
    @Override protected void onDetachedFromWindow(){
        catalog.unregisterOnSharedPreferenceChangeListener(this);
        super.onDetachedFromWindow();
    }
    public void onSharedPreferenceChanged(SharedPreferences p,String key){
        if(key!=null&&(key.startsWith(Discography.key(artist))||key.equals("releases")||key.equals("releaseStatus:"+TsunaCatalog.normalize(artist))))render();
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
        if(!items.isEmpty())h.add(this,h.text("Последние релизы",18,h.fg));
        for(int i=0;i<Math.min(3,items.size());i++)row(items.get(i),albums);
        String key=Discography.key(artist);
        JSONArray data=TsunaCatalog.read(h,key);
        h.gap(this,14);
        h.add(this,h.settingsLink("refresh","Дискография",Discography.pending.contains(key)?"Обновляем каталог…":data.length()+" изданий · обновить",()->{Discography.request(h,artist,true);render();}));
        for(int i=0;i<Discography.types.length;i++){
            final int type=i;
            ArrayList<JSONObject> section=new ArrayList<>();
            for(int j=0;j<data.length();j++){
                JSONObject x=data.optJSONObject(j);
                if(x!=null&&x.optInt("category",4)==type)section.add(x);
            }
            if(section.isEmpty())continue;
            section.sort((a,b)->Long.compare(TsunaCatalog.releaseTime(b),TsunaCatalog.releaseTime(a)));
            h.gap(this,10);
            h.add(this,h.text(Discography.types[type]+" · "+section.size(),17,h.fg));
            int limit=expanded.contains(type)?section.size():type==0?6:3;
            for(int j=0;j<Math.min(limit,section.size());j++)row(section.get(j),albums);
            if(section.size()>(type==0?6:3))h.add(this,h.button(expanded.contains(type)?"Свернуть":"Показать все",()->{
                if(!expanded.add(type))expanded.remove(type);render();
            }));
        }
        h.add(this,h.text("Apple Music · MusicBrainz",12,h.muted));
        h.gap(this,12);
    }
    void row(JSONObject x,Set<String> albums){
        String name=x.optString("collectionName"),date=x.optString("releaseDate");
        long age=System.currentTimeMillis()-TsunaCatalog.releaseTime(x);
        String state=albums.contains(TsunaCatalog.normalize(name))?"В медиатеке":age<0?"Скоро":age<2592000000L?"Новый релиз":x.optLong("collectionId")>0?"Треки":"MusicBrainz";
        LinearLayout link=h.settingsLink("album",name,state+" · "+date.substring(0,Math.min(10,date.length())),()->{
            if(x.optLong("collectionId")>0)AlbumTracks.show(h,x);
            else MurglarFeed.searchSource(h,artist+" "+name);
        });
        String url=x.optString("artworkUrl100");
        if(url.startsWith("https://")&&link.getChildCount()>0){
            ImageView image=new ImageView(h);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackground(h.shape(h.panel,9));image.setClipToOutline(true);
            link.removeViewAt(0);
            link.addView(image,0,new LinearLayout.LayoutParams(h.dp(46),h.dp(46)));
            android.graphics.Bitmap cached=OnlineDiscovery.IMAGES.get(url);
            if(cached!=null)image.setImageBitmap(cached);
            else if(TsunaCatalog.enabled(h))OnlineDiscovery.ART.execute(()->{
                try{
                    if(!new java.net.URL(url).getHost().endsWith(".mzstatic.com"))return;
                    android.graphics.Bitmap bitmap=OnlineArt.cached(h,url);
                    if(bitmap==null)return;
                    OnlineDiscovery.IMAGES.put(url,bitmap);
                    h.runOnUiThread(()->{if(!h.destroyed)image.setImageBitmap(bitmap);});
                }catch(Exception ignored){}
            });
        }
        h.add(this,link);
    }
}
