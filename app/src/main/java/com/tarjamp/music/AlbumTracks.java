package com.tarjamp.music;

import android.app.Dialog;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import java.util.concurrent.*;
import org.json.*;

final class AlbumTracks {
    final MainActivity h;
    final LinearLayout rows;
    final TextView message;
    final Handler timer=new Handler(Looper.getMainLooper());
    final Dialog dialog;
    MediaPlayer sample;
    PlayerService paused;
    long pausedId;
    boolean closed;
    String active="";
    static void show(MainActivity host,JSONObject album){new AlbumTracks(host,album);}
    AlbumTracks(MainActivity host,JSONObject album){
        h=host;
        LinearLayout c=h.vertical();
        c.setPadding(h.dp(18),h.dp(16),h.dp(18),h.dp(12));
        String title=album.optString("collectionName"),artist=album.optString("artistName");
        h.add(c,h.text(title,22,h.fg));
        h.add(c,h.text(artist,15,h.muted));
        h.gap(c,10);
        message=h.text("Загружаем треки…",13,h.accent);
        h.add(c,message);
        message.setOnClickListener(v->stop());
        rows=h.vertical();h.add(c,rows);
        h.add(c,h.button("Найти альбом в Murglar",()->{stop();MurglarFeed.searchSource(h,artist+" "+title);}));
        dialog=h.showControls(c);
        dialog.setOnDismissListener(d->{closed=true;stop();});
        long id=album.optLong("collectionId");
        String key="albumTracks:"+id;
        JSONArray cached=TsunaCatalog.read(h,key);
        if(cached.length()>0){render(cached);return;}
        if(!TsunaCatalog.enabled(h)||id<=0){render(cached);return;}
        MurglarFeed.IO.execute(()->{
            JSONArray tracks=new JSONArray();
            try{
                JSONArray results=TsunaCatalog.fetch("https://itunes.apple.com/lookup?id="+id+"&entity=song&country="+TsunaCatalog.country());
                if(results!=null)for(int i=0;i<results.length();i++){
                    JSONObject x=results.optJSONObject(i);
                    if(x!=null&&"song".equals(x.optString("kind"))&&x.optLong("collectionId")==id)tracks.put(x);
                }
                if(tracks.length()>0&&TsunaCatalog.enabled(h))TsunaCatalog.prefs(h).edit().putString(key,tracks.toString()).apply();
            }catch(Exception ignored){}
            timer.post(()->{if(!closed&&!h.destroyed)render(tracks);});
        });
    }
    void render(JSONArray tracks){
        message.setText(tracks.length()==0?"Список треков недоступен":"Фрагменты iTunes · до 30 секунд");
        for(int i=0;i<tracks.length();i++){
            JSONObject x=tracks.optJSONObject(i);if(x==null)continue;
            String name=x.optString("trackName"),artist=x.optString("artistName"),url=x.optString("previewUrl");
            boolean available=TsunaCatalog.enabled(h)&&url.startsWith("https://")&&String.valueOf(Uri.parse(url).getHost()).endsWith(".itunes.apple.com");
            String query=artist+" "+name;
            LinearLayout row=h.horizontal();
            h.weighted(row,h.settingsLink(available?"play":"search",name,available?"Послушать фрагмент":"Найти в Murglar",()->{
                if(available)play(url,name);else{stop();MurglarFeed.searchSource(h,query);}
            }));
            TextView open=h.glyph("more",h.muted,20,()->{stop();MurglarFeed.searchSource(h,query);});
            open.setContentDescription("Найти в Murglar · "+name);
            row.addView(open,new LinearLayout.LayoutParams(h.dp(44),h.dp(56)));
            h.add(rows,row);
        }
    }
    void play(String url,String name){
        if(!TsunaCatalog.enabled(h))return;
        if(active.equals(url)){stop();return;}
        release();
        active=url;message.setText("Загрузка · "+name);
        MediaPlayer p=new MediaPlayer();
        sample=p;
        try{
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build());
            p.setDataSource(url);
            p.setOnPreparedListener(mp->{
                if(closed||sample!=mp)return;
                if(h.service!=null&&h.service.current()!=null&&h.service.isPlaying()){
                    paused=h.service;pausedId=paused.current().id;paused.pause();
                }
                mp.start();message.setText("Остановить · "+name);
                timer.postDelayed(()->{if(sample==mp)stop();},30000);
            });
            p.setOnCompletionListener(mp->{if(sample==mp)stop();});
            p.setOnErrorListener((mp,w,e)->{if(sample==mp)fail();return true;});
            p.prepareAsync();
        }catch(Exception e){fail();}
    }
    void fail(){stop();message.setText("Фрагмент недоступен");}
    void release(){
        timer.removeCallbacksAndMessages(null);
        active="";
        if(sample!=null){sample.release();sample=null;}
    }
    void stop(){
        release();
        if(paused!=null&&paused==h.service&&paused.current()!=null&&paused.current().id==pausedId&&!h.destroyed&&!paused.playWhenReady)paused.resume();
        paused=null;
        if(!closed)message.setText("Фрагменты iTunes · до 30 секунд");
    }
}
