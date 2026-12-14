package com.tarjamp.music;

import android.app.Dialog;
import android.net.Uri;
import android.widget.LinearLayout;
import android.widget.Toast;
import org.json.JSONObject;

final class LocalSample {
 final MainActivity h;
 Runnable finished;
 LocalSample(MainActivity host){h=host;}
 static void show(MainActivity host,JSONObject x){
   LocalSample player=new LocalSample(host);
   LinearLayout box=host.vertical();
   box.setPadding(host.dp(18),host.dp(18),host.dp(18),host.dp(12));
   host.add(box,host.text(x.optString("trackTitle",x.optString("title")),19,host.fg));
   host.add(box,host.text("Фрагмент Murglar · до 30 секунд",14,host.muted));
   Dialog d=host.showControls(box);
   player.finished=d::dismiss;
   d.setOnDismissListener(ignored->{player.finished=null;player.stopSample(true);});
   player.play(x,()->Toast.makeText(host,"Фрагмент недоступен",Toast.LENGTH_SHORT).show());
 }
 private volatile android.media.MediaPlayer sample;
 private java.util.concurrent.atomic.AtomicReference<PreviewStream> currentPipe;
 private android.os.CancellationSignal opening;
 private Runnable onTimeout;
 private PlayerService paused;
 private long pausedId;
 private Uri activeUri;
 private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
 private final Runnable timeout=()->stopSample(true);
 void onLocalPlayback(){
   if(sample!=null&&paused!=null&&h.service!=null&&h.service.playWhenReady){
     paused=null;stopSample(false);
   }
 }
 void stopSample(boolean resume){
   timer.removeCallbacks(timeout);
   if(onTimeout!=null){timer.removeCallbacks(onTimeout);onTimeout=null;}
   android.os.CancellationSignal signal=opening;opening=null;
   android.media.MediaPlayer old=sample;
   sample=null;
   activeUri=null;
   PreviewStream active=currentPipe==null?null:currentPipe.getAndSet(null);
   currentPipe=null;
   if(old!=null)java.util.concurrent.ForkJoinPool.commonPool().execute(()->{
       if(signal!=null)signal.cancel();
       if(active!=null)try{active.close();}catch(java.io.IOException ignored){}
       synchronized(old){old.release();}
   });
   if(resume&&finished!=null)finished.run();
   if(resume&&paused!=null){
     PlayerService previous=paused;
     paused=null;
     if(h.service==previous&&previous.current()!=null&&previous.current().id==pausedId&&!previous.playWhenReady&&!h.destroyed)previous.resume();
   }
 }
 void play(JSONObject x,Runnable failure){
   if(h.service==null||!TsunaCatalog.enabled(h)){stopSample(true);failure.run();return;}
   Uri uri=MurglarFeed.track(x).uri;
   if(uri.equals(activeUri)){stopSample(true);return;}
   stopSample(false);
   activeUri=uri;
   android.media.MediaPlayer p=new android.media.MediaPlayer();
   final java.util.concurrent.atomic.AtomicReference<PreviewStream> pipe=new java.util.concurrent.atomic.AtomicReference<>();
   currentPipe=pipe;
   sample=p;
   final android.os.CancellationSignal signal=new android.os.CancellationSignal();
   opening=signal;
   p.setOnErrorListener((mp,what,extra)->{
     if(sample==mp){stopSample(true);failure.run();}
     return true;
   });
   p.setOnCompletionListener(mp->{if(mp==sample)stopSample(true);});
   p.setOnPreparedListener(mp->{
     if(mp!=sample)return;
     if(h.service==null||h.destroyed||!TsunaCatalog.enabled(h)){stopSample(true);return;}
     if(h.service.isPlaying()&&h.service.current()!=null){
       paused=h.service;
       pausedId=paused.current().id;
       paused.pause();
     }
     if(onTimeout!=null)timer.removeCallbacks(onTimeout);
     timer.removeCallbacks(timeout);
     try{mp.start();}catch(RuntimeException e){stopSample(true);failure.run();return;}
     timer.postDelayed(timeout,30000);
   });
   onTimeout=()->{if(sample==p){stopSample(true);failure.run();}};
   timer.postDelayed(onTimeout,20000);
   java.util.concurrent.ForkJoinPool.commonPool().execute(()->{
     try{
       android.content.res.AssetFileDescriptor fd=h.getContentResolver().openAssetFileDescriptor(uri,"r",signal);
       if(fd==null)throw new java.io.IOException();
       boolean moved=false;
       try{
           synchronized(p){
               if(sample!=p)return;
               if(fd.getParcelFileDescriptor().getStatSize()<0){
                   PreviewStream data=new PreviewStream(fd.createInputStream());
                   moved=true;
                   if(!pipe.compareAndSet(null,data)){data.close();return;}
                   if(sample!=p){pipe.compareAndSet(data,null);data.close();return;}
                   p.setDataSource(data);
               }else p.setDataSource(fd);
           }
       }finally{if(!moved)fd.close();}
       timer.post(()->{if(sample==p)try{p.prepareAsync();}catch(RuntimeException e){stopSample(true);failure.run();}});
     }catch(Exception e){timer.post(()->{if(sample==p){stopSample(true);failure.run();}});}
   });
 }
}
