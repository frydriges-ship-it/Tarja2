package com.tarjamp.music;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import java.util.*;

public class PlayerService extends Service {
    static final String TOGGLE="com.tarjamp.TOGGLE", NEXT="com.tarjamp.NEXT", PREV="com.tarjamp.PREV", STOP="com.tarjamp.STOP", FAVORITE="com.tarjamp.FAVORITE";
    static final int NOTICE=8;
    final LocalBinder binder=new LocalBinder();
    final ArrayList<Track> queue=new ArrayList<>();
    final AudioTuning tuning=new AudioTuning();BassEngine bassEngine;
    static final java.util.concurrent.ExecutorService BASS_OPEN=java.util.concurrent.Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Tarja-BASS-open");t.setDaemon(true);return t;});
    static final java.util.concurrent.ExecutorService BASS_PREPARE=java.util.concurrent.Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Tarja-BASS-prepare");t.setDaemon(true);return t;});volatile long prepareGeneration;boolean preparingBass;final Handler audioDelivery=new Handler(Looper.getMainLooper());volatile long openGeneration;java.util.concurrent.Future<?> openingTask;boolean openingBass;long tuningRevision;boolean preferBass=true;String engineStatus="Android MediaPlayer";int mixerRate=48000;
    MediaPlayer player,preparedNext; int preparedIndex=-1; boolean nextReady=false,nextLinked=false,fading=false; int transitionMode=0,autoFadeMs=5000,activeManualMs=1500,balance=0; boolean replayGain=false; int replayGainRevision; float gain=1f,nextGain=1f,duck=1f; long fadeStart=0;int fadeStartPos=0,fadeLength=1; final java.util.concurrent.ExecutorService tagReader=java.util.concurrent.Executors.newSingleThreadExecutor(); android.media.audiofx.Equalizer equalizer; boolean eqEnabled; android.media.audiofx.BassBoost bass; android.media.audiofx.Virtualizer virtualizer; int bassStrength=0,virtualStrength=0,volume=100; float speed=1f; String audioDescription="",trackGenre=""; boolean repeatAll=false;int shuffleMode=0,shuffleGroup=0,shuffleDepth=100,manualFadeMs=1500;boolean manualCrossfade=true,manualFading=false; int restorePosition=0; long sleepUntil=0; final Handler handler=new Handler(Looper.getMainLooper()); final ArrayDeque<Integer> shuffleBag=new ArrayDeque<>(),history=new ArrayDeque<>(); MediaSession session; AudioManager audio; AudioFocusRequest focus;
    volatile long editingTrackId=-1; long historyMs=0,historyTick=0; boolean historyCounted=false; int index=-1; boolean ready=false, playWhenReady=false, foreground=false, resumeOnFocus=false, shuffle=false, repeat=false;
    Runnable listener; String error="";
    class LocalBinder extends Binder { PlayerService service(){ return PlayerService.this; } }
    @Override public IBinder onBind(Intent i){return binder;}
    @Override public void onCreate(){
        super.onCreate(); audio=getSystemService(AudioManager.class);
        AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs).setOnAudioFocusChangeListener(change->{
            if(change==AudioManager.AUDIOFOCUS_GAIN){ duck=1f;applyVolumes(); if(resumeOnFocus){resumeOnFocus=false; resume();} }
            else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK){duck=.2f;applyVolumes();}
            else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT){resumeOnFocus=isPlaying();pauseInternal(false);}
            else if(change==AudioManager.AUDIOFOCUS_LOSS){resumeOnFocus=false;pauseInternal(true);}
        }).build();
        session=new MediaSession(this,"Tsuna"); session.setCallback(new MediaSession.Callback(){
            @Override public void onPlay(){resume();} @Override public void onPause(){pause();} @Override public void onSkipToNext(){next();} @Override public void onSkipToPrevious(){previous();} @Override public void onSeekTo(long p){seek((int)p);} @Override public void onStop(){stopPlayback();}
        }); session.setActive(true);
        NotificationChannel ch=new NotificationChannel("playback","Воспроизведение",NotificationManager.IMPORTANCE_LOW); getSystemService(NotificationManager.class).createNotificationChannel(ch);
        IntentFilter filter=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(noisy,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(noisy,filter);
        android.content.SharedPreferences ap=getSharedPreferences("audio",0);fadeProfile=ap.getInt("fadeProfile",0);bassStrength=ap.getInt("bass",0);virtualStrength=ap.getInt("virtual",0);volume=ap.getInt("volume",100);speed=ap.getFloat("speed",1f);balance=ap.getInt("balance",0);transitionMode=ap.getInt("transitionMode",2);autoFadeMs=ap.getInt("autoFadeMs",1000*ap.getInt("crossfadeSeconds",5));replayGain=ap.getBoolean("replayGain",false);preferBass=ap.getBoolean("preferBass",true);mixerRate=ap.getInt("mixerRate",48000);tuning.read(ap);restoreQueue();handler.postDelayed(persistTick,5000);handler.postDelayed(transitionTick,250);
    }
    final BroadcastReceiver noisy=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){pause();}};
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent!=null){String a=intent.getAction();if(TOGGLE.equals(a))toggle();else if(NEXT.equals(a))next();else if(PREV.equals(a))previous();else if(STOP.equals(a))stopPlayback();else if(FAVORITE.equals(a)){Track t=current();if(t!=null){android.content.SharedPreferences prefs=getSharedPreferences("design",0);Set<String> ids=new HashSet<>(prefs.getStringSet("favorites",Collections.emptySet()));String key=Long.toString(t.id);if(!ids.add(key))ids.remove(key);prefs.edit().putStringSet("favorites",ids).apply();publishWidget();if(listener!=null)listener.run();}}}
        return START_NOT_STICKY;
    }
    Track current(){return index>=0&&index<queue.size()?queue.get(index):null;}
    boolean isPlaying(){return ready&&(bassEngine!=null?bassEngine.playing():player!=null&&player.isPlaying());}
    int position(){return ready?(bassEngine!=null?bassEngine.position():player!=null?player.getCurrentPosition():0):Math.max(0,restorePosition);}
    int duration(){return ready&&bassEngine!=null?bassEngine.duration():ready&&player!=null?player.getDuration():current()==null?0:(int)current().duration;}
    long queueRevision=0;
    void setQueue(List<Track> list,int selected,boolean random){if(selected<0||selected>=list.size()||list.get(selected).id==editingTrackId)return;shuffle=random;shuffleMode=random?1:0;setQueue(list,selected);}
    String sectionKind="";
    void setSection(String value){sectionKind=value;getSharedPreferences("session",0).edit().putString("sectionKind",value).apply();publish();}
    void setQueue(List<Track> list,int selected){if(selected<0||selected>=list.size()||list.get(selected).id==editingTrackId)return;releasePlayer();sectionKind="";if(scope==1)repeat=false;scope=0;originalList.clear();queueRevision++;queue.clear();queue.addAll(list);playedTrail.clear();trailCurrent=null;shuffleBag.clear();history.clear();index=selected;if(shuffle)refillShuffle();open(selected);saveQueue();}
    void open(int i){openInternal(i,true,0);}
    void openInternal(int i,boolean autoplay,int position){
        if(i<0||i>=queue.size()||queue.get(i).id==editingTrackId)return; releasePlayer();gain=1f;historyMs=0;historyTick=0;historyCounted=false;index=i; ready=false; error=""; playWhenReady=autoplay;restorePosition=position;audioDescription="";trackGenre="";
        if(preferBass||MurglarFeed.remote(current())){beginBassOpen(current(),position);return;}openMediaPlayer();
    }
    void openMediaPlayer(){if(closing||current()==null)return;MediaPlayer p=new MediaPlayer();player=p;
        try{
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());p.setDataSource(this,current().uri);
            p.setOnPreparedListener(mp->{if(player!=mp)return;ready=true;attachEq(mp);attachExtras(mp);if(restorePosition>0){mp.seekTo(Math.min(restorePosition,mp.getDuration()));restorePosition=0;}if(playWhenReady)resume();else publish();prepareNext();});
            p.setOnCompletionListener(mp->{if(player!=mp)return;if(lyricsHoldActive()){pause();return;}if(adoptPrepared())return;if(repeat)open(index);else if(shuffle&&(!shuffleBag.isEmpty()||repeatAll)||!shuffle&&(index+1<queue.size()||repeatAll))advance(false);else{playWhenReady=false;audio.abandonAudioFocusRequest(focus);publish();savePosition();}});
            p.setOnErrorListener((mp,w,e)->{if(player==mp){error="Не удалось воспроизвести файл";playWhenReady=false;releasePlayer();publish();}return true;});
            p.prepareAsync(); publish();savePosition();readDescription(current());readGain(current(),p,false);
        }catch(Exception e){error="Не удалось открыть аудиофайл";playWhenReady=false;releasePlayer();publish();}
    }
    void beginBassOpen(Track track,int position){
        final long request=++openGeneration,revision=tuningRevision;final int rate=mixerRate;final AudioTuning snapshot=new AudioTuning();snapshot.fromJson(tuning.json());openingBass=true;engineStatus=MurglarFeed.remote(track)?"Murglar · загрузка трека":"BASS · открытие файла";publish();savePosition();
        openingTask=BASS_OPEN.submit(()->{if(closing||request!=openGeneration)return;BassEngine result=null;String failure="";long started=android.os.SystemClock.elapsedRealtime();try{result=BassEngine.openExclusive(getApplicationContext(),rate,track,position,snapshot);}catch(Exception e){failure=e.getClass().getSimpleName();}final BassEngine engine=result;final String reason=failure;
            if(closing||request!=openGeneration){if(engine!=null)engine.close();return;}
            // Separate handler: onDestroy removes service timers, not delivery/cleanup.
            boolean posted=audioDelivery.post(()->{if(closing||request!=openGeneration||current()==null||current().id!=track.id||!current().uri.equals(track.uri)){if(engine!=null)engine.close();return;}openingBass=false;
                if(engine==null&&MurglarFeed.remote(track)){ready=false;playWhenReady=false;engineStatus="Murglar · ошибка";error="Не удалось загрузить или декодировать трек Murglar";publish();return;}if(engine==null){ready=false;engineStatus="MediaPlayer · резервный ("+reason+")";android.util.Log.w("TarjaAudio","BASS open failed: "+reason);openMediaPlayer();return;}
                try{bassEngine=engine;if(tuningRevision!=revision)engine.updateTuning(tuning);int wanted=restorePosition;if(wanted!=position&&!engine.seek(wanted))error="Не удалось перемотать аудиофайл";ready=true;restorePosition=0;engineStatus=MurglarFeed.remote(track)?"BASS + BASSmix · Murglar":"BASS + BASSmix";readDescription(current());readBassGain(current(),engine,false);applySpeed();applyVolumes();android.util.Log.i("TarjaAudio","BASS open delivered ms="+(android.os.SystemClock.elapsedRealtime()-started));if(playWhenReady)resume();else publish();savePosition();}
                catch(RuntimeException e){bassEngine=null;ready=false;engine.close();if(MurglarFeed.remote(track)){playWhenReady=false;error="Не удалось запустить Murglar";publish();return;}engineStatus="MediaPlayer · резервный";restorePosition=position;openMediaPlayer();}
            });if(!posted&&engine!=null)engine.close();
        });
    }
    void applyTuning(){tuningRevision++;tuning.save(getSharedPreferences("audio",0));if(bassEngine!=null)bassEngine.updateTuning(tuning);}
    void setAudioEngine(boolean nativeBass,int rate){int pos=position();boolean was=isPlaying()||playWhenReady;preferBass=nativeBass;mixerRate=rate;getSharedPreferences("audio",0).edit().putBoolean("preferBass",nativeBass).putInt("mixerRate",rate).apply();if(current()!=null)openInternal(index,was,pos);else engineStatus=nativeBass?"BASS · при запуске трека":"Android MediaPlayer";}
    void readBassGain(Track t,BassEngine engine,boolean upcoming){if(!replayGain||t==null||MurglarFeed.remote(t))return;final int request=replayGainRevision;tagReader.execute(()->{float value=ReplayGain.read(this,t.uri);handler.post(()->{if(bassEngine!=engine||!replayGain||request!=replayGainRevision)return;if(upcoming&&preparedIndex>=0&&preparedIndex<queue.size()&&queue.get(preparedIndex)==t){nextGain=value;applyVolumes();}else if(!upcoming&&current()==t){gain=value;applyVolumes();}});});}
    private float envelope=1;
    private int rampId;
    private boolean pausing;
    private void resetRamp(){
        rampId++;
        envelope=1;
        pausing=false;
    }
    void toggle(){
        if(!ready){if(playWhenReady)pause();else resume();return;}
        boolean down=!pausing&&isPlaying();
        if(!down&&!isPlaying()){
            envelope=0;
            resume();
            if(!playWhenReady){resetRamp();return;}
        }
        pausing=down;
        final float initial=envelope;
        final int id=++rampId;
        final long start=SystemClock.uptimeMillis();
        handler.post(new Runnable(){
            public void run(){
                if(id!=rampId||closing)return;
                float f=Math.min(1,(SystemClock.uptimeMillis()-start)/160f);
                envelope=down?initial*FadeCurve.out(f):initial+(1-initial)*FadeCurve.in(f);
                applyVolumes();
                if(f<1)handler.postDelayed(this,12);
                else if(down)pause();
            }
        });
    }
    void resume(){if(current()==null||current().id==editingTrackId)return;if(openingBass){playWhenReady=true;publish();return;}if(player==null&&bassEngine==null){openInternal(index,true,restorePosition);return;}playWhenReady=true;if(!ready){publish();return;}if(!foreground){startForeground(NOTICE,notification(current()));foreground=true;}if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){error="Аудиофокус недоступен";playWhenReady=false;publish();return;}error="";duck=1f;applyVolumes();if(bassEngine!=null){if(!bassEngine.play()){error="BASS: ошибка запуска";playWhenReady=false;publish();return;}prepareNext();publish();return;}player.start();if(fading&&preparedNext!=null)try{preparedNext.start();}catch(Exception e){cancelPrepared();}applySpeed();prepareNext();publish();}
    void pause(){resumeOnFocus=false;pauseInternal(true);}
    void pauseInternal(boolean abandon){resetRamp();if(bassEngine!=null){playWhenReady=false;bassEngine.pause();if(abandon)audio.abandonAudioFocusRequest(focus);publish();savePosition();return;}if(fading&&preparedNext!=null){try{preparedNext.pause();}catch(Exception ignored){cancelPrepared();}}else cancelPrepared();playWhenReady=false;if(isPlaying())player.pause();if(abandon)audio.abandonAudioFocusRequest(focus);publish();savePosition();}
    void seek(int p){if(!ready){if(current()!=null){restorePosition=Math.max(0,Math.min(p,duration()));publish();savePosition();}return;}if(ready&&bassEngine!=null){cancelPrepared();if(!bassEngine.seek(Math.max(0,Math.min(p,duration()))))error="Не удалось перемотать аудиофайл";else error="";publish();savePosition();prepareNext();return;}if(ready&&player!=null){cancelPrepared();player.seekTo(Math.max(0,Math.min(p,duration())));publish();savePosition();prepareNext();}}
    String groupKey(Track t){return shuffleGroup==1?t.artist:shuffleGroup==2?t.artist+" / "+t.album:t.folder;}
    long shuffleEpoch=new Random().nextLong(),wrapRevision=-1,wrapEpoch=-1;int wrapIndex=-1,wrapMode=-1,wrapGroup=-1;
    final ArrayList<Integer> wrapPlan=new ArrayList<>();
    ArrayList<Integer> shufflePlan(){ArrayList<String> groups=new ArrayList<>(queue.size());for(Track t:queue)groups.add(shuffleMode<=1?"":groupKey(t));ArrayList<Integer> plan=ShufflePolicy.plan(groups,index,shuffleMode,shuffleEpoch*0x9e3779b97f4a7c15L^queueRevision*1000003L^index^(index>=0&&index<queue.size()?queue.get(index).id:0),shuffleDepth);return shuffleMode==1&&shuffleDepth>0?smartIndices(queue,plan,current()==null?"":current().artist,true,getSharedPreferences("design",0).getBoolean("separateArtists",true)):plan;}
    ArrayList<Integer> plannedWrap(){if(wrapRevision!=queueRevision||wrapEpoch!=shuffleEpoch||wrapIndex!=index||wrapMode!=shuffleMode||wrapGroup!=shuffleGroup){wrapPlan.clear();wrapPlan.addAll(shufflePlan());wrapRevision=queueRevision;wrapEpoch=shuffleEpoch;wrapIndex=index;wrapMode=shuffleMode;wrapGroup=shuffleGroup;}return wrapPlan;}
    void refillShuffle(){ArrayList<Integer> plan=plannedWrap();shuffleBag.clear();shuffleBag.addAll(plan);shuffleEpoch++;}
    int shuffledNext(boolean wrap){for(int i:shuffleBag)if(i>=0&&i<queue.size()&&i!=index)return i;if(!wrap)return -1;ArrayList<Integer> plan=plannedWrap();return plan.isEmpty()?-1:plan.get(0);}
    void consumeForward(int n){if(!shuffle||n==index)return;if(shuffleBag.isEmpty())refillShuffle();shuffleBag.remove(n);if(index>=0)history.push(index);while(history.size()>Math.max(queue.size()*2,100))history.removeLast();}
    int previousIndex(){if(queue.size()<2||index<0)return -1;if(shuffle){for(int i:history)if(i>=0&&i<queue.size()&&i!=index)return i;return -1;}return (index-1+queue.size())%queue.size();}
    void consumePrevious(int n){if(!shuffle||n==index)return;while(!history.isEmpty()){if(history.pop()==n)break;}shuffleBag.remove(n);shuffleBag.remove(index);if(index>=0)shuffleBag.addFirst(index);}
    void selectQueueEntry(int n){if(n<0||n>=queue.size()||queue.get(n).id==editingTrackId)return;if(shuffle&&n!=index)consumeForward(n);open(n);}
    void setShuffleMode(int mode,int grouping,List<Track> all){if(mode==shuffleMode&&grouping==shuffleGroup&&all==null)return;cancelPrepared();shuffleMode=mode;shuffleGroup=grouping;shuffle=mode!=0;history.clear();if(mode==1&&all!=null&&current()!=null){Track now=current();ArrayList<Track> expanded=new ArrayList<>(all);int at=-1;for(int i=0;i<expanded.size();i++)if(expanded.get(i).id==now.id){at=i;break;}if(at<0){expanded.add(now);at=expanded.size()-1;}queue.clear();queue.addAll(expanded);index=at;queueRevision++;saveQueue();}if(shuffle)refillShuffle();else shuffleBag.clear();savePosition();publish();prepareNext();}
    void setManualFade(boolean on,int ms){manualCrossfade=on;manualFadeMs=ms;if(transitionMode==0){if(!on&&!manualFading)cancelPrepared();else if(on)prepareNext();}getSharedPreferences("audio",0).edit().putBoolean("manualCrossfade",on).putInt("manualFadeMs",ms).apply();}
    boolean manualSwitch(int n){if(n<0||n>=queue.size()||queue.get(n).id==editingTrackId)return false;Track departing=current();if(departing!=null&&n!=index&&isPlaying()&&historyMs>=1000&&historyMs<Math.min(12000,departing.duration/4)&&position()<Math.min(15000,departing.duration/3)){android.content.SharedPreferences h=getSharedPreferences("listen-history",0);String key="skip:"+departing.id;h.edit().putInt(key,Math.min(100000,h.getInt(key,0)+1)).apply();}if(bassEngine!=null&&isPlaying()&&manualCrossfade&&manualFadeMs>0&&n!=index&&!MurglarFeed.remote(departing)&&!MurglarFeed.remote(queue.get(n))){float incomingGain=1;
        int remaining=Math.max(1,duration()-position());
        boolean reused=nextReady&&preparedIndex==n&&!fading&&bassEngine.switchWithPreparedTail();if(reused){android.util.Log.i("TarjaAudio","manual crossfade reused prepared source");incomingGain=nextGain;prepareGeneration++;preparingBass=false;preparedIndex=-1;nextReady=nextLinked=fading=false;nextGain=1;}else cancelPrepared();if(reused||bassEngine.switchWithTail(queue.get(n))){bassEngine.tailGain=gain;index=n;gain=incomingGain;applySpeed();activeManualMs=Math.max(1,Math.min(remaining,FadeCurve.window(manualFadeMs,duration(),speed)));manualFading=true;historyMs=0;historyTick=0;historyCounted=false;audioDescription="";trackGenre="";error="";applyVolumes();readDescription(current());readBassGain(current(),bassEngine,false);publish();savePosition();return true;}}boolean keepPlaying=isPlaying()||playWhenReady;openInternal(n,keepPlaying,0);return true;}
    ArrayList<Integer> smartIndices(List<Track> list,List<Integer> order,String previous,boolean prioritize,boolean separate){android.content.SharedPreferences h=getSharedPreferences("listen-history",0);ArrayList<SmartOrder.Item> items=new ArrayList<>();for(int i:order){Track t=list.get(i);items.add(new SmartOrder.Item(i,WaveSelection.artistKey(t.artist),h.getLong("last:"+t.id,0),h.getInt("count:"+t.id,0)));}return new ArrayList<>(SmartOrder.arrange(items,WaveSelection.artistKey(previous),prioritize?getSharedPreferences("design",0).getInt("smartPriority",1):0,separate));}
    ArrayList<Track> smartTracks(List<Track> list,String last,boolean priority,boolean separate){ArrayList<Integer> order=new ArrayList<>();for(int i=0;i<list.size();i++)order.add(i);ArrayList<Track> out=new ArrayList<>();for(int i:smartIndices(list,order,last,priority,separate))out.add(list.get(i));return out;}
    int randomStart(List<Track> list){ArrayList<Integer> order=new ArrayList<>();for(int i=0;i<list.size();i++)order.add(i);Collections.shuffle(order);if(shuffleDepth>0)order=smartIndices(list,order,current()==null?"":current().artist,true,getSharedPreferences("design",0).getBoolean("separateArtists",true));return order.get(0);}
    void reapplySmartShuffle(){cancelPrepared();wrapRevision=-1;if(shuffle&&!shuffleBag.isEmpty()){HashSet<Integer> remaining=new HashSet<>(shuffleBag);ArrayList<Integer> plan=shufflePlan();shuffleBag.clear();for(int i:plan)if(remaining.remove(i))shuffleBag.add(i);}savePosition();publish();prepareNext();}
    void removeFile(Track t){originalList.removeIf(x->x.uri.equals(t.uri));for(int i=queue.size()-1;i>=0;i--)if(i!=index&&queue.get(i).uri.equals(t.uri))removeAt(i);if(current()!=null&&current().uri.equals(t.uri))removeAt(index);if(!queue.isEmpty())saveQueue();}
    void setShuffleDepth(int depth){
        depth=Math.max(0,Math.min(100,depth));if(shuffleDepth==depth)return;
        cancelPrepared();shuffleDepth=depth;wrapRevision=-1;
        if(shuffle&&!shuffleBag.isEmpty()){HashSet<Integer> remaining=new HashSet<>(shuffleBag);ArrayList<Integer> plan=shufflePlan();shuffleBag.clear();for(int i:plan)if(remaining.remove(i))shuffleBag.add(i);}
        getSharedPreferences("session",0).edit().putInt("shuffleDepth",depth).apply();savePosition();publish();prepareNext();
    }
    void setShuffle(boolean on){setShuffleMode(on?Math.max(1,shuffleMode):0,shuffleGroup,null);}
    int scope;
    final ArrayList<Track> originalList=new ArrayList<>();
    void changeScope(int mode,List<Track> library){
        Track now=current();
        if(now==null)return;
        if(originalList.isEmpty())originalList.addAll(queue);
        ArrayList<Track> list=new ArrayList<>();
        for(Track t:mode==0?originalList:library){
            if(mode==1&&now.id!=t.id)continue;
            if(mode==2&&!now.folder.equals(t.folder))continue;
            if(mode==3&&(!now.album.equals(t.album)||now.albumId!=t.albumId))continue;
            list.add(t);
        }
        if(mode==4)list.sort(Comparator.comparing((Track t)->t.folder,String.CASE_INSENSITIVE_ORDER).thenComparing(t->t.fileName,String.CASE_INSENSITIVE_ORDER));
        int at=0;
        while(at<list.size()&&list.get(at).id!=now.id)at++;
        if(at==list.size())list.add(now);
        cancelPrepared();
        scope=mode;sectionKind=mode==2?"folder":mode==3?"album":mode==4||mode==5||mode==1?"":sectionKind;
        repeat=mode==1;
        repeatAll=false;
        queueRevision++;
        queue.clear();
        queue.addAll(list);
        index=at;
        history.clear();
        shuffleBag.clear();
        if(shuffle)refillShuffle();
        saveQueue();
        savePosition();
        prepareNext();
        publish();
    }
    void cycleRepeat(){cancelPrepared();if(!repeat&&!repeatAll)repeatAll=true;else if(repeatAll){repeatAll=false;repeat=true;}else repeat=false;savePosition();publish();prepareNext();}
    int peekSwipe(int dir){if(queue.size()<2||index<0)return -1;if(dir<0)return previousIndex();return shuffle?shuffledNext(repeatAll):(index+1)%queue.size();}
    boolean swipeTo(long id,int dir){int n=peekSwipe(dir);if(n<0||n>=queue.size()||queue.get(n).id!=id||queue.get(n).id==editingTrackId)return false;if(dir>0)consumeForward(n);else consumePrevious(n);return manualSwitch(n);}
    void next(){advance(true);}void advance(boolean manual){if(queue.isEmpty())return;
        if(manual&&fading&&bassEngine!=null&&nextReady&&preparedIndex==predictedNext()){
            int pos=position();
            float fraction=Math.max(0,Math.min(1,(pos-fadeStartPos)/(float)Math.max(1,fadeLength)));
            int left=Math.max(1,duration()-pos);
            int quick=Math.min(left,Math.max(1,Math.round(manualFadeMs*speed)));
            fadeLength=Math.max(1,Math.round(quick/Math.max(.001f,1-fraction)));
            fadeStartPos=pos-Math.round(fraction*fadeLength);
            applyVolumes();
            return;
        }
if((!manual||isPlaying()||playWhenReady)&&bassEngine!=null&&transitionMode!=0&&(!manual||!manualCrossfade)&&nextReady&&preparedIndex==predictedNext()&&adoptBass())return;if((!manual||isPlaying()||playWhenReady)&&fading&&adoptPrepared())return;int n=manual?(queue.size()==1?index:peekSwipe(1)):repeat||repeatAll&&queue.size()==1?index:upcomingIndex();if(n<0||n>=queue.size()||queue.get(n).id==editingTrackId)return;consumeForward(n);if(manual)manualSwitch(n);else open(n);}
    void previous(){if(getSharedPreferences("design",0).getBoolean("previousRestart",true)&&position()>3000){seek(0);return;}if(!queue.isEmpty()){int n=queue.size()==1?index:previousIndex();if(n<0){seek(0);return;}if(queue.get(n).id==editingTrackId)return;consumePrevious(n);manualSwitch(n);}}
    void insertNext(Track track){if(index<0||index>=queue.size())return;int at=index+1;cancelPrepared();queue.add(at,track);queueRevision++;if(shuffle){ArrayDeque<Integer> next=new ArrayDeque<>();next.add(at);for(int i:shuffleBag)next.add(i>=at?i+1:i);shuffleBag.clear();shuffleBag.addAll(next);ArrayDeque<Integer> old=new ArrayDeque<>();for(int i:history)old.add(i>=at?i+1:i);history.clear();history.addAll(old);}saveQueue();publish();prepareNext();}
    void appendQueue(List<Track> items){if(items.isEmpty())return;int start=queue.size();queue.addAll(items);queueRevision++;if(shuffle){ArrayList<Integer> added=new ArrayList<>();for(int i=start;i<queue.size();i++)added.add(i);Collections.shuffle(added);shuffleBag.addAll(added);}cancelPrepared();saveQueue();publish();prepareNext();}
    void moveAt(int from,int to){if(from<0||from>=queue.size()||to<0||to>=queue.size()||from==to)return;queueRevision++;cancelPrepared();Track item=queue.remove(from);queue.add(to,item);index=QueueIndex.move(index,from,to);ArrayDeque<Integer> bag=new ArrayDeque<>(),past=new ArrayDeque<>();for(int i:shuffleBag)bag.add(QueueIndex.move(i,from,to));for(int i:history)past.add(QueueIndex.move(i,from,to));shuffleBag.clear();shuffleBag.addAll(bag);history.clear();history.addAll(past);saveQueue();publish();prepareNext();}
    boolean restoreQueueEntry(Track item,int at,long expectedRevision,Track expectedCurrent){if(item==null||shuffle||queueRevision!=expectedRevision||current()!=expectedCurrent||index<0||at<0||at>queue.size())return false;cancelPrepared();queue.add(at,item);if(at<=index)index++;queueRevision++;saveQueue();publish();prepareNext();return true;}
    void removeAt(int i){if(i<0||i>=queue.size())return;queueRevision++;cancelPrepared();if(i==index){if(queue.size()==1){stopPlayback();return;}boolean was=isPlaying()||playWhenReady;queue.remove(i);QueueIndex.remove(shuffleBag,i);QueueIndex.remove(history,i);index=Math.min(i,queue.size()-1);shuffleBag.remove(index);openInternal(index,was,0);}else{queue.remove(i);QueueIndex.remove(shuffleBag,i);QueueIndex.remove(history,i);if(i<index)index--;}saveQueue();publish();prepareNext();}
    final Runnable persistTick=new Runnable(){public void run(){recordListening();savePosition();MuseWidget.progress(PlayerService.this,position(),duration());handler.postDelayed(this,5000);}};
    final Runnable sleepAction=()->{sleepUntil=0;pause();};
    void sleep(int minutes){handler.removeCallbacks(sleepAction);sleepUntil=minutes>0?SystemClock.elapsedRealtime()+minutes*60000L:0;if(minutes>0)handler.postDelayed(sleepAction,minutes*60000L);}
    void recordListening(){long now=SystemClock.elapsedRealtime();long delta=historyTick==0?0:Math.min(6000,now-historyTick);historyTick=now;Track t=current();if(t==null||!isPlaying())return;historyMs+=delta;android.content.SharedPreferences h=getSharedPreferences("listen-history",0);String day="day:"+new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date());h.edit().putLong("ms:"+t.id,h.getLong("ms:"+t.id,0)+delta).putLong(day,h.getLong(day,0)+delta).putLong("last:"+t.id,System.currentTimeMillis()).apply();if(!historyCounted&&historyMs>=Math.min(30000,Math.max(8000,t.duration/2))){historyCounted=true;android.content.SharedPreferences sp=getSharedPreferences("listen-history",0);String key="count:"+t.id;String monthKey="month:"+new java.text.SimpleDateFormat("yyyy-MM",Locale.ROOT).format(new Date())+":"+t.id;sp.edit().putInt(key,sp.getInt(key,0)+1).putInt(monthKey,sp.getInt(monthKey,0)+1).putLong("last:"+t.id,System.currentTimeMillis()).apply();}}
    String encodeIndices(ArrayDeque<Integer> values){StringBuilder b=new StringBuilder();for(int n:values){if(b.length()>0)b.append(',');b.append(n);}return b.toString();}
    boolean restoreShuffleOrder(android.content.SharedPreferences sp){if(!sp.contains("shuffleRemaining")||sp.getInt("shuffleQueueSize",-1)!=queue.size()||sp.getInt("shuffleSavedIndex",-1)!=index)return false;
        try{HashSet<Integer> seen=new HashSet<>();for(String v:sp.getString("shuffleRemaining","").split(",")){if(v.isEmpty())continue;int i=Integer.parseInt(v);if(i<0||i>=queue.size()||i==index||!seen.add(i))throw new IllegalArgumentException();shuffleBag.add(i);}
          for(String v:sp.getString("shuffleHistory","").split(",")){if(v.isEmpty())continue;int i=Integer.parseInt(v);if(i<0||i>=queue.size())throw new IllegalArgumentException();history.add(i);}return true;
        }catch(Exception e){shuffleBag.clear();history.clear();return false;}}
    void rememberCurrent(){Track t=current();if(t==null||MurglarFeed.remote(t))return;getSharedPreferences("last-local-track",0).edit().putLong("id",t.id).putString("uri",t.uri.toString()).putInt("position",Math.max(0,position())).apply();}
    /** Select a local track only when the activity has finished loading its catalog.
     * A stopped wave stays stopped in the same process, and startup never autoplays. */
    void restoreLocalSelection(List<Track> available){
        if(current()!=null||available.isEmpty())return;
        android.content.SharedPreferences last=getSharedPreferences("last-local-track",0),historyPrefs=getSharedPreferences("listen-history",0);
        long wanted=last.getLong("id",Long.MIN_VALUE);String uri=last.getString("uri","");int candidate=-1;long recent=0;
        for(int i=0;i<available.size();i++){Track t=available.get(i);if(!uri.isEmpty()&&uri.equals(t.uri.toString())||uri.isEmpty()&&t.id==wanted){candidate=i;break;}long listened=historyPrefs.getLong("last:"+t.id,0);if(listened>recent){recent=listened;candidate=i;}}
        if(candidate<0)candidate=0;Track chosen=available.get(candidate);boolean same=!uri.isEmpty()?uri.equals(chosen.uri.toString()):wanted==chosen.id;
        queueRevision++;queue.clear();queue.addAll(available);originalList.clear();shuffleBag.clear();history.clear();scope=0;index=candidate;if(shuffle)refillShuffle();
        int seek=same?Math.max(0,Math.min(last.getInt("position",0),(int)Math.min(Integer.MAX_VALUE,chosen.duration))):0;
        openInternal(candidate,false,seek);saveQueue();android.util.Log.i("TarjaAudio","startup local selection restored id="+chosen.id+" position="+seek);
    }
    void savePosition(){if(index<0)return;rememberCurrent();getSharedPreferences("session",0).edit().putInt("index",index).putString("sectionKind",sectionKind).putString("currentUri",current()==null?"":current().uri.toString()).putInt("position",ready?position():restorePosition).putBoolean("shuffle",shuffle).putInt("shuffleMode",shuffle?shuffleMode:0).putInt("shuffleGroup",shuffleGroup).putString("shuffleRemaining",encodeIndices(shuffleBag)).putString("shuffleHistory",encodeIndices(history)).putInt("shuffleQueueSize",queue.size()).putInt("shuffleSavedIndex",index).putInt("playScope",scope).putBoolean("repeat",repeat).putBoolean("repeatAll",repeatAll).apply();}
    String encodeQueue(List<Track> items)throws org.json.JSONException{org.json.JSONArray a=new org.json.JSONArray();for(Track t:items){org.json.JSONObject j=new org.json.JSONObject();j.put("id",t.id);j.put("duration",t.duration);j.put("albumId",t.albumId);j.put("year",t.year);j.put("trackNumber",t.trackNumber);j.put("addedAt",t.addedAt);j.put("fileName",t.fileName);j.put("genre",t.genre);j.put("mime",t.mime);j.put("title",t.title);j.put("artist",t.artist);j.put("album",t.album);j.put("folder",t.folder);j.put("uri",t.uri.toString());a.put(j);}return a.toString();}
    void saveQueue(){try{getSharedPreferences("session",0).edit().putString("queue",encodeQueue(queue)).putString("originalList",scope==0?"[]":encodeQueue(originalList)).putInt("index",index).putString("currentUri",current()==null?"":current().uri.toString()).putInt("position",Math.max(0,position())).apply();savePosition();}catch(Exception ignored){}}
    void readTracks(String json,List<Track> items)throws org.json.JSONException{
        org.json.JSONArray a=new org.json.JSONArray(json);
        for(int i=0;i<a.length();i++){org.json.JSONObject j=a.optJSONObject(i);if(j==null)continue;String uri=j.optString("uri","");if(uri.isEmpty())continue;long id=j.optLong("id",Long.MIN_VALUE);if(id==Long.MIN_VALUE)continue;
            items.add(new Track(id,Math.max(0,j.optLong("duration",0)),j.optLong("albumId",0),j.optString("title","Без названия"),j.optString("artist","Неизвестный артист"),j.optString("album",""),android.net.Uri.parse(uri),j.optString("folder",""),j.optInt("year"),j.optInt("trackNumber"),j.optLong("addedAt",0),j.optString("fileName"),j.optString("genre"),j.optString("mime")));
        }
    }
    void restoreQueue(){android.content.SharedPreferences sp=getSharedPreferences("session",0);try{
        try{readTracks(sp.getString("queue","[]"),queue);}catch(org.json.JSONException corrupt){android.util.Log.w("TarjaAudio","Invalid saved queue",corrupt);}
        try{readTracks(sp.getString("originalList","[]"),originalList);}catch(org.json.JSONException corrupt){originalList.clear();}
        sectionKind=sp.getString("sectionKind","");shuffleMode=sp.getInt("shuffleMode",sp.getBoolean("shuffle",false)?1:0);shuffleGroup=sp.getInt("shuffleGroup",0);shuffleDepth=Math.max(0,Math.min(100,sp.getInt("shuffleDepth",100)));shuffle=shuffleMode!=0;manualCrossfade=getSharedPreferences("audio",0).getBoolean("manualCrossfade",true);manualFadeMs=getSharedPreferences("audio",0).getInt("manualFadeMs",1500);repeat=sp.getBoolean("repeat",false);scope=Math.max(0,Math.min(5,sp.getInt("playScope",repeat?1:0)));repeatAll=sp.getBoolean("repeatAll",false);if(!queue.isEmpty()){int i=Math.max(0,Math.min(queue.size()-1,sp.getInt("index",0)));String savedUri=sp.getString("currentUri","");if(!savedUri.isEmpty())for(int k=0;k<queue.size();k++)if(savedUri.equals(queue.get(k).uri.toString())){i=k;break;}index=i;if(shuffle&&!restoreShuffleOrder(sp))refillShuffle();if(MurglarFeed.remote(current())){restorePosition=sp.getInt("position",0);engineStatus="Murglar · готов к загрузке";}else openInternal(i,false,sp.getInt("position",0));}}catch(Exception ignored){}}
    void applyVolume(MediaPlayer mp,float g,float factor){if(mp==null)return;float v=Math.max(0,Math.min(1,volume/100f*envelope*g*factor*duck));float left=v*(balance>0?1-balance/100f:1),right=v*(balance<0?1+balance/100f:1);try{mp.setVolume(left,right);}catch(Exception ignored){}}
    int fadeProfile;
    void setFadeProfile(int value){
        fadeProfile=Math.max(0,Math.min(2,value));
        getSharedPreferences("audio",0).edit().putInt("fadeProfile",fadeProfile).apply();
    }
    void applyVolumes(){if(bassEngine!=null){bassEngine.fadeProfile=fadeProfile;if(manualFading){bassEngine.manualVolumes(volume/100f*envelope*duck,balance/100f,gain,Math.max(0,Math.min(1,position()/(float)activeManualMs)));return;}float f=fading?Math.max(0,Math.min(1,(position()-fadeStartPos)/(float)Math.max(1,fadeLength))):0;bassEngine.volumes(volume/100f*envelope*duck,balance/100f,gain,nextGain,f,fading);return;}float f=fading?Math.max(0,Math.min(1,(position()-fadeStartPos)/(float)Math.max(1,fadeLength))):0;float a=FadeCurve.incoming(1-f,fadeProfile),b=FadeCurve.incoming(f,fadeProfile),head=fading?FadeCurve.overlapHeadroom(gain*a,nextGain*b,gain,nextGain):1;applyVolume(player,gain,a*head);if(preparedNext!=null)applyVolume(preparedNext,nextGain,fading?b*head:1);}
    void setBalance(int v){balance=Math.max(-100,Math.min(100,v));getSharedPreferences("audio",0).edit().putInt("balance",balance).apply();applyVolumes();}
    void setTransition(int mode){cancelPrepared();transitionMode=mode;getSharedPreferences("audio",0).edit().putInt("transitionMode",mode).apply();prepareNext();}
    void setCrossfade(int ms){
        autoFadeMs=Math.max(0,Math.min(15000,ms));
        getSharedPreferences("audio",0).edit().putInt("autoFadeMs",autoFadeMs).apply();
    }
    void setReplayGain(boolean on){replayGainRevision++;replayGain=on;getSharedPreferences("audio",0).edit().putBoolean("replayGain",on).apply();gain=1;nextGain=1;applyVolumes();if(on&&bassEngine!=null){readBassGain(current(),bassEngine,false);if(preparedIndex>=0&&preparedIndex<queue.size())readBassGain(queue.get(preparedIndex),bassEngine,true);}else if(on){readGain(current(),player,false);if(preparedIndex>=0&&preparedIndex<queue.size())readGain(queue.get(preparedIndex),preparedNext,true);}}
    void readGain(Track t,MediaPlayer target,boolean next){if(!replayGain||t==null||target==null)return;final int request=replayGainRevision;tagReader.execute(()->{float g=ReplayGain.read(this,t.uri);handler.post(()->{if(!replayGain||request!=replayGainRevision)return;if(next&&preparedNext==target){nextGain=g;applyVolumes();}else if(player==target){gain=g;applyVolumes();}});});}
    long lyricsHoldTrack=-1;
    boolean lyricsHoldActive(){return current()!=null&&current().id==lyricsHoldTrack;}
    void beginLyricsHold(long id){lyricsHoldTrack=id;cancelPrepared();}
    void endLyricsHold(long id){if(lyricsHoldTrack==id){lyricsHoldTrack=-1;prepareNext();}}
    int predictedNext(){if(lyricsHoldActive())return -1;if(queue.size()<2||repeat||Math.abs(speed-1f)>.01f&&bassEngine==null||shuffle&&bassEngine==null)return -1;return upcomingIndex();}
    void cancelPrepared(){prepareGeneration++;preparingBass=false;if(bassEngine!=null){manualFading=false;bassEngine.clearTail();bassEngine.cancelNext();preparedIndex=-1;nextReady=nextLinked=fading=false;nextGain=1;applyVolumes();return;}MediaPlayer old=preparedNext;preparedNext=null;preparedIndex=-1;nextReady=false;fading=false;nextGain=1;if(nextLinked&&player!=null)try{player.setNextMediaPlayer(null);}catch(Exception ignored){}nextLinked=false;if(old!=null)try{old.release();}catch(Exception ignored){}applyVolume(player,gain,1);}
    long prepareRetryAt,prepareFailedRevision=-1;int prepareFailedIndex=-1;
    void prepareNext(){int next=predictedNext();if(MurglarFeed.remote(current())||next>=0&&next<queue.size()&&MurglarFeed.remote(queue.get(next)))return;if(next>=0&&prepareFailedRevision==queueRevision&&prepareFailedIndex==next&&android.os.SystemClock.elapsedRealtime()<prepareRetryAt)return;if(next>=0&&next<queue.size()&&queue.get(next).id==editingTrackId)return;if(bassEngine!=null){if(transitionMode==0&&!manualCrossfade||!ready||next<0||!isPlaying()||nextReady||preparingBass||manualFading)return;final BassEngine engine=bassEngine;final Track target=queue.get(next);final long generation=++prepareGeneration,revision=queueRevision;preparingBass=true;nextGain=1;BASS_PREPARE.execute(()->{if(generation!=prepareGeneration)return;BassEngine.Source source=engine.decodeDetached(target);boolean posted=audioDelivery.post(()->{if(generation!=prepareGeneration||closing||bassEngine!=engine){engine.discardDetached(source);return;}preparingBass=false;if(revision!=queueRevision||next!=predictedNext()||next>=queue.size()||queue.get(next)!=target||target.id==editingTrackId||transitionMode==0&&!manualCrossfade){engine.discardDetached(source);return;}if(engine.acceptPrepared(source)){preparedIndex=next;nextReady=true;engine.sourceSpeed(source,speed);android.util.Log.i("TarjaAudio","next source prepared off UI thread");readBassGain(target,engine,true);}else{engine.discardDetached(source);prepareFailedRevision=queueRevision;prepareFailedIndex=next;prepareRetryAt=android.os.SystemClock.elapsedRealtime()+5000;}});if(!posted)engine.discardDetached(source);});return;}if(transitionMode==0||!ready||player==null||next<0||!isPlaying()||preparedNext!=null)return;MediaPlayer n=new MediaPlayer();preparedNext=n;preparedIndex=next;nextGain=1;try{n.setAudioSessionId(player.getAudioSessionId());n.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());n.setDataSource(this,queue.get(next).uri);n.setOnPreparedListener(mp->{if(preparedNext!=mp)return;nextReady=true;if(transitionMode==1&&predictedNext()==preparedIndex){try{applyVolume(mp,nextGain,1);player.setNextMediaPlayer(mp);nextLinked=true;}catch(Exception ignored){nextLinked=false;}}});n.setOnErrorListener((mp,w,e)->{if(mp==preparedNext)cancelPrepared();return true;});n.prepareAsync();readGain(queue.get(next),n,true);}catch(Exception e){cancelPrepared();}}
    boolean adoptPrepared(){if(!nextReady||preparedNext==null||preparedIndex!=predictedNext()||!playWhenReady)return false;MediaPlayer old=player,n=preparedNext;int next=preparedIndex;float g=nextGain;boolean alreadyStarted=nextLinked||fading;preparedNext=null;preparedIndex=-1;nextReady=nextLinked=fading=false;nextGain=1;try{if(!alreadyStarted||!n.isPlaying())n.start();}catch(Exception e){try{n.release();}catch(Exception ignored){}return false;}player=n;consumeForward(next);index=next;gain=g;historyMs=0;historyTick=0;historyCounted=false;ready=true;error="";audioDescription="";trackGenre="";n.setOnPreparedListener(null);n.setOnErrorListener((mp,w,e)->{if(player==mp){error="Не удалось воспроизвести файл";playWhenReady=false;releasePlayer();publish();}return true;});n.setOnCompletionListener(mp->{if(player!=mp)return;if(lyricsHoldActive()){pause();return;}if(adoptPrepared())return;if(repeat)open(index);else if(shuffle&&(!shuffleBag.isEmpty()||repeatAll)||!shuffle&&(index+1<queue.size()||repeatAll))advance(false);else{playWhenReady=false;audio.abandonAudioFocusRequest(focus);publish();savePosition();}});try{old.release();}catch(Exception ignored){}applyVolumes();publish();savePosition();readDescription(current());prepareNext();return true;}
    boolean adoptBass(){if(bassEngine==null||!nextReady||preparedIndex!=predictedNext())return false;int n=preparedIndex;if(!bassEngine.adopt())return false;consumeForward(n);index=n;gain=nextGain;nextGain=1;nextReady=nextLinked=fading=false;preparedIndex=-1;historyMs=0;historyTick=0;historyCounted=false;audioDescription="";trackGenre="";applySpeed();applyVolumes();readDescription(current());publish();savePosition();prepareNext();return true;}
    void bassTick(){if(bassEngine==null||!ready||!playWhenReady)return;if(manualFading){applyVolumes();if(position()<activeManualMs&&!bassEngine.ended())return;manualFading=false;bassEngine.clearTail();applyVolumes();}int pos=position(),d=duration(),left=d-pos;if((transitionMode!=0||manualCrossfade)&&predictedNext()>=0&&!nextReady)prepareNext();if(transitionMode==2&&nextReady&&!fading&&left>0&&left<=FadeCurve.window(autoFadeMs,bassEngine.next==null?d:Math.min(d,bassEngine.next.duration),speed)){fadeStartPos=pos;fadeLength=Math.max(1,left);if(bassEngine.beginFade()){android.util.Log.i("TarjaAudio","automatic crossfade started ms="+fadeLength);fading=true;applyVolumes();}}if(fading){applyVolumes();if(position()-fadeStartPos>=fadeLength&&adoptBass())return;}if(bassEngine.ended()){if(lyricsHoldActive()){pause();return;}if(transitionMode!=0&&adoptBass())return;if(repeat)open(index);else if(shuffle&&(!shuffleBag.isEmpty()||repeatAll)||!shuffle&&(index+1<queue.size()||repeatAll))advance(false);else{playWhenReady=false;bassEngine.pause();audio.abandonAudioFocusRequest(focus);publish();savePosition();}}}
    int nextDuration(){try{return preparedNext==null?duration():Math.max(1,preparedNext.getDuration());}catch(Exception ignored){return duration();}}
    final Runnable transitionTick=new Runnable(){public void run(){if(bassEngine!=null){bassTick();handler.postDelayed(this,fading||manualFading?16:50);return;}if(transitionMode!=0&&isPlaying()&&predictedNext()>=0){if(preparedNext==null)prepareNext();if(transitionMode==2&&nextReady&&preparedNext!=null){int left=duration()-position();if(!fading&&left>0&&left<=FadeCurve.window(autoFadeMs,Math.min(duration(),nextDuration()),speed)){try{fadeStart=SystemClock.elapsedRealtime();fadeStartPos=position();fadeLength=Math.max(1,duration()-fadeStartPos);fading=true;applyVolumes();preparedNext.start();}catch(Exception e){cancelPrepared();}}if(fading)applyVolumes();}}handler.postDelayed(this,fading?16:50);}};
    void attachExtras(MediaPlayer mp){try{bass=new android.media.audiofx.BassBoost(0,mp.getAudioSessionId());bass.setStrength((short)bassStrength);bass.setEnabled(bassStrength>0);}catch(Exception ignored){}try{virtualizer=new android.media.audiofx.Virtualizer(0,mp.getAudioSessionId());virtualizer.setStrength((short)virtualStrength);virtualizer.setEnabled(virtualStrength>0);}catch(Exception ignored){}applyVolumes();}
    void setBass(int v){bassStrength=v;try{if(bass!=null){bass.setStrength((short)v);bass.setEnabled(v>0);}}catch(Exception ignored){}getSharedPreferences("audio",0).edit().putInt("bass",v).apply();}
    void setVirtual(int v){virtualStrength=v;try{if(virtualizer!=null){virtualizer.setStrength((short)v);virtualizer.setEnabled(v>0);}}catch(Exception ignored){}getSharedPreferences("audio",0).edit().putInt("virtual",v).apply();}
    void setVolume(int v){volume=v;applyVolumes();getSharedPreferences("audio",0).edit().putInt("volume",v).apply();}
    void setSpeed(float v){cancelPrepared();speed=v;getSharedPreferences("audio",0).edit().putFloat("speed",v).apply();if(isPlaying())applySpeed();prepareNext();}
    void applySpeed(){if(bassEngine!=null){bassEngine.speed(speed);return;}if(player!=null&&ready)try{player.setPlaybackParams(new PlaybackParams().allowDefaults().setSpeed(speed).setPitch(1f));}catch(Exception ignored){}}
    java.util.concurrent.Future<?> descriptionTask;void readDescription(Track t){if(descriptionTask!=null)descriptionTask.cancel(true);if(t==null)return;if(MurglarFeed.remote(t)){audioDescription=t.formatName().isEmpty()?"Murglar":t.formatName()+" · Murglar";trackGenre=t.genre;return;}descriptionTask=tagReader.submit(()->{MediaExtractor e=new MediaExtractor();String desc="";try{e.setDataSource(this,t.uri,null);for(int i=0;i<e.getTrackCount();i++){MediaFormat f=e.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("audio/")){String type=mime.substring(6).replace("mpeg","MP3").replace("mp4a-latm","AAC").toUpperCase(Locale.ROOT);desc=type+(f.containsKey(MediaFormat.KEY_BIT_RATE)?" · "+(f.getInteger(MediaFormat.KEY_BIT_RATE)/1000)+" Кбит/с":"")+(f.containsKey(MediaFormat.KEY_SAMPLE_RATE)?" · "+(f.getInteger(MediaFormat.KEY_SAMPLE_RATE)/1000f)+" kHz":"");break;}}}catch(Exception ignored){}finally{e.release();}String genre="";MediaMetadataRetriever r=new MediaMetadataRetriever();try{r.setDataSource(this,t.uri);String g=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE);genre=g==null?"":g;}catch(Exception ignored){}finally{try{r.release();}catch(Exception ignored){}}String result=desc,tag=genre;handler.post(()->{if(!closing&&current()==t){audioDescription=result;trackGenre=tag;publishWidget();if(listener!=null)listener.run();}});});}
    
    void attachEq(MediaPlayer mp){try{equalizer=new android.media.audiofx.Equalizer(0,mp.getAudioSessionId());android.content.SharedPreferences a=getSharedPreferences("audio",0);eqEnabled=a.getBoolean("enabled",false);short[] r=equalizer.getBandLevelRange();for(short i=0;i<equalizer.getNumberOfBands();i++)equalizer.setBandLevel(i,(short)Math.max(r[0],Math.min(r[1],a.getInt("band"+i,0))));equalizer.setEnabled(eqEnabled);}catch(Exception e){if(equalizer!=null)try{equalizer.release();}catch(Exception ignored){}equalizer=null;}}
    void saveEq(){if(equalizer==null)return;try{android.content.SharedPreferences.Editor e=getSharedPreferences("audio",0).edit().putBoolean("enabled",equalizer.getEnabled());for(short i=0;i<equalizer.getNumberOfBands();i++)e.putInt("band"+i,equalizer.getBandLevel(i));e.apply();}catch(Exception ignored){}}
    void releasePlayer(){resetRamp();openGeneration++;if(openingTask!=null){openingTask.cancel(true);openingTask=null;}openingBass=false;cancelPrepared();ready=false;if(bassEngine!=null){bassEngine.close();bassEngine=null;}engineStatus="Android MediaPlayer";if(bass!=null){try{bass.release();}catch(Exception ignored){}bass=null;}if(virtualizer!=null){try{virtualizer.release();}catch(Exception ignored){}virtualizer=null;}if(equalizer!=null){try{equalizer.release();}catch(Exception ignored){}equalizer=null;}if(player!=null){player.release();player=null;}}
    void stopPlayback(){rememberCurrent();releasePlayer();queueRevision++;queue.clear();originalList.clear();shuffleBag.clear();history.clear();playedTrail.clear();trailCurrent=null;scope=0;sectionKind="";resumeOnFocus=false;index=-1;getSharedPreferences("session",0).edit().clear().apply();playWhenReady=false;audio.abandonAudioFocusRequest(focus);publish();stopForeground(STOP_FOREGROUND_REMOVE);foreground=false;stopSelf();}
    final java.util.concurrent.ExecutorService sessionArtWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    final android.util.LruCache<String,android.graphics.Bitmap> sessionArtCache=new android.util.LruCache<>(12);
    final java.util.HashSet<String> noSessionArt=new java.util.HashSet<>();
    String sessionArtKey="";android.graphics.Bitmap sessionArt;java.util.concurrent.Future<?> sessionArtTask;int sessionArtGeneration;volatile boolean closing;
    void invalidateSessionArt(){sessionArtCache.evictAll();noSessionArt.clear();sessionArtKey="";publish();}
    void requestSessionArt(Track t){
        String key=t==null?"":t.id+":"+t.uri+":"+t.album;
        if(key.equals(sessionArtKey))return;sessionArtKey=key;sessionArt=null;int generation=++sessionArtGeneration;
        if(sessionArtTask!=null)sessionArtTask.cancel(true);
        if(t==null)return;sessionArt=sessionArtCache.get(key);if(sessionArt!=null||noSessionArt.contains(key)||closing)return;
        sessionArtTask=sessionArtWorker.submit(()->{android.graphics.Bitmap result=SessionArtwork.load(this,t);if(Thread.currentThread().isInterrupted())return;handler.post(()->{if(closing||generation!=sessionArtGeneration||!key.equals(sessionArtKey))return;if(result!=null)sessionArtCache.put(key,result);else{if(noSessionArt.size()>128)noSessionArt.clear();noSessionArt.add(key);}sessionArt=result;publish();});});
    }
    int upcomingIndex(){if(index<0||index>=queue.size()||repeat)return -1;if(shuffle)return shuffledNext(repeatAll);return index+1<queue.size()?index+1:repeatAll&&queue.size()>1?0:-1;}
    void publish(){
        Track t=current(); int state=isPlaying()?PlaybackState.STATE_PLAYING:playWhenReady&&!ready?PlaybackState.STATE_BUFFERING:t==null?PlaybackState.STATE_NONE:PlaybackState.STATE_PAUSED;
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_STOP).setState(state,position(),isPlaying()?speed:0).build());
        requestSessionArt(t);
        if(t!=null){MediaMetadata.Builder metadata=new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_MEDIA_ID,Long.toString(t.id)).putString(MediaMetadata.METADATA_KEY_TITLE,t.title).putString(MediaMetadata.METADATA_KEY_ARTIST,t.artist).putString(MediaMetadata.METADATA_KEY_ALBUM,t.album).putLong(MediaMetadata.METADATA_KEY_DURATION,duration());
            if(sessionArt!=null)metadata.putBitmap(MediaMetadata.METADATA_KEY_ART,sessionArt).putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART,sessionArt).putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON,sessionArt);
            session.setMetadata(metadata.build());
            Notification n=notification(t);if(isPlaying()||playWhenReady&&!ready){startForeground(NOTICE,n);foreground=true;}else if(!getSharedPreferences("design",0).getBoolean("notificationKeep",true)){if(foreground)stopForeground(STOP_FOREGROUND_REMOVE);foreground=false;getSystemService(NotificationManager.class).cancel(NOTICE);}else if(foreground){stopForeground(STOP_FOREGROUND_DETACH);foreground=false;getSystemService(NotificationManager.class).notify(NOTICE,n);}else if(ready)getSystemService(NotificationManager.class).notify(NOTICE,n);
        }else{getSystemService(NotificationManager.class).cancel(NOTICE);session.setMetadata(null);}
        publishWidget();if(listener!=null)listener.run();
    }
    final ArrayDeque<Track> playedTrail=new ArrayDeque<>();
    private Track trailCurrent;
    private void notePlayback(Track t){
        if(t==null){playedTrail.clear();trailCurrent=null;return;}
        if(!isPlaying()||t==trailCurrent)return;
        playedTrail.remove(t);
        if(trailCurrent!=null)playedTrail.addFirst(trailCurrent);
        while(playedTrail.size()>32)playedTrail.removeLast();
        trailCurrent=t;
    }
    void publishWidget(){Track t=current();notePlayback(t);int following=upcomingIndex();Track next=repeat?t:following>=0&&following<queue.size()?queue.get(following):null;MuseWidget.publish(this,t,sessionArt,isPlaying(),audioDescription,next,position(),duration(),t!=null&&getSharedPreferences("design",0).getStringSet("favorites",Collections.emptySet()).contains(Long.toString(t.id)));}
    PendingIntent action(String a,int r){return PendingIntent.getService(this,r,new Intent(this,PlayerService.class).setAction(a),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    Notification notification(Track t){return new Notification.Builder(this,"playback").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(t.title).setContentText(t.artist).setLargeIcon(sessionArt).setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("notificationPage",getSharedPreferences("design",0).getInt("notificationTarget",0)==1?"queue":"player"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).setVisibility(Notification.VISIBILITY_PUBLIC).setOnlyAlertOnce(true).setColorized(getSharedPreferences("design",0).getBoolean("notificationColor",false)).setColor(getSharedPreferences("design",0).getInt("accent",0xFFA9B7FF)).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_previous,"Назад",action(PREV,1)).build()).addAction(new Notification.Action.Builder(isPlaying()?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,isPlaying()?"Пауза":"Играть",action(TOGGLE,2)).build()).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_next,"Вперёд",action(NEXT,3)).build()).setDeleteIntent(action(STOP,4)).setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2)).build();}
    @Override public void onDestroy(){closing=true;sessionArtGeneration++;if(sessionArtTask!=null)sessionArtTask.cancel(true);sessionArtWorker.shutdownNow();savePosition();handler.removeCallbacksAndMessages(null);tagReader.shutdownNow();listener=null;unregisterReceiver(noisy);releasePlayer();audio.abandonAudioFocusRequest(focus);session.release();super.onDestroy();}
}
