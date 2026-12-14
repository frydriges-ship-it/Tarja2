package com.tarjamp.music;

import android.content.SharedPreferences;
import android.view.View;
import android.widget.*;
import java.util.*;
import org.json.*;

final class FollowedReleases extends LinearLayout implements SharedPreferences.OnSharedPreferenceChangeListener {
    final MainActivity h;
    final OnlineDiscovery online;
    final SharedPreferences catalog;
    final Runnable repaint=this::render;
    String filter="";
    FollowedReleases(MainActivity host,OnlineDiscovery source){
        super(host);h=host;online=source;catalog=TsunaCatalog.prefs(h);setOrientation(VERTICAL);
    }
    void open(){
        setVisibility(VISIBLE);render();refresh(false);
    }
    void refresh(boolean force){
        if(!TsunaCatalog.enabled(h)){
            if(force)Toast.makeText(h,"Сетевой поиск отключён",0).show();
            return;
        }
        long now=System.currentTimeMillis();
        for(String artist:TsunaCatalog.followed(h)){
            if(!filter.isEmpty()&&!filter.equals(artist))continue;
            if(force||now-catalog.getLong("checked:"+TsunaCatalog.normalize(artist),0)>21600000L)
                TsunaReleaseJob.refreshArtist(h,artist);
        }
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();catalog.registerOnSharedPreferenceChangeListener(this);}
    @Override protected void onDetachedFromWindow(){catalog.unregisterOnSharedPreferenceChangeListener(this);removeCallbacks(repaint);super.onDetachedFromWindow();}
    public void onSharedPreferenceChanged(SharedPreferences p,String key){
        if(getVisibility()!=VISIBLE||key==null)return;
        if(key.equals("artists")||key.equals("feedReleases")||key.equals("releases")||key.startsWith("releaseStatus:")){
            removeCallbacks(repaint);postDelayed(repaint,180);
        }
    }
    void render(){
        if(h.destroyed)return;
        removeAllViews();
        ArrayList<String> names=new ArrayList<>(TsunaCatalog.followed(h));Collections.sort(names,String.CASE_INSENSITIVE_ORDER);
        if(!names.contains(filter))filter="";
        LinearLayout title=h.horizontal();h.weighted(title,h.text("Последние релизы",21,h.fg));h.add(this,title);
        h.gap(this,10);
        if(names.isEmpty()){
            h.add(this,h.text("Открой артиста в медиатеке и выбери «Новинки» → «Следить за релизами». Здесь появятся его альбомы и синглы.",15,h.muted));return;
        }
        title.addView(h.button("Обновить",()->refresh(true)));
        HorizontalScrollView bar=new HorizontalScrollView(h);bar.setHorizontalScrollBarEnabled(false);
        LinearLayout choices=h.horizontal();bar.addView(choices);h.add(this,bar);
        ArrayList<String> options=new ArrayList<>(names);options.add(0,"");
        for(String artist:options){
            TextView choice=h.button(artist.isEmpty()?"Все":artist,()->{filter=artist;render();});
            if(artist.equals(filter)){
                choice.setBackground(h.shape(h.accent,18));choice.setTextColor(h.readable(h.accent));
                choice.post(()->bar.scrollTo(Math.max(0,choice.getLeft()-h.dp(10)),0));
            }
            choices.addView(choice);h.gap(choices,6);
        }
        h.gap(this,14);
        HashSet<String> artists=new HashSet<>();
        for(String name:names)if(filter.isEmpty()||filter.equals(name))artists.add(WaveSelection.artistKey(name));
        LinkedHashMap<String,JSONObject> unique=new LinkedHashMap<>();
        for(String source:new String[]{"releases","feedReleases"}){
            JSONArray data=TsunaCatalog.read(h,source);
            for(int i=0;i<data.length();i++){
                JSONObject x=data.optJSONObject(i);
                if(x==null||!artists.contains(WaveSelection.artistKey(online.artist(x)))||TsunaCatalog.releaseTime(x)<=0)continue;
                unique.putIfAbsent(online.albumKey(x),x);
            }
        }
        List<JSONObject> past=new ArrayList<>(),future=new ArrayList<>();
        long now=System.currentTimeMillis();
        for(JSONObject x:unique.values())(TsunaCatalog.releaseTime(x)>now?future:past).add(x);
        past.sort((a,b)->Long.compare(TsunaCatalog.releaseTime(b),TsunaCatalog.releaseTime(a)));
        future.sort(Comparator.comparingLong(TsunaCatalog::releaseTime));
        if(!past.isEmpty())shelf(past);
        if(!future.isEmpty()){h.add(this,h.text("Скоро",18,h.fg));h.gap(this,8);shelf(future);}
        if(unique.isEmpty())h.add(this,h.text(TsunaCatalog.enabled(h)?"Пока нет сохранённых релизов":"Сеть отключена",14,h.muted));
        h.gap(this,14);h.add(this,h.text("Артисты · "+names.size(),18,h.fg));
        for(String artist:names)h.add(this,h.settingsLink("artist",artist,TsunaCatalog.releaseStatus(h,artist),()->TsunaDiscovery.showArtistReleases(h,artist)));
    }
    void shelf(List<JSONObject> items){
        RecordShelf shelf=new RecordShelf(h,this,false);
        for(int i=0;i<Math.min(32,items.size());i++){
            JSONObject x=items.get(i);
            shelf.add(online.image(x,16),x.optString("collectionName"),online.artist(x),online.date(x),"Murglar",()->online.releaseDetails(x),()->ReleaseLink.open(h,x));
        }
    }
}
