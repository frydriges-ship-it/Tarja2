package com.tarjamp.music;

import android.content.*;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
import java.net.*;
import java.io.*;

/** Native inline discovery shelves. Metadata and artwork only; previews stream on demand. */
final class OnlineDiscovery {
 static final ExecutorService NETWORK=Executors.newSingleThreadExecutor();
 static final ThreadPoolExecutor ART=new ThreadPoolExecutor(2,2,20,TimeUnit.SECONDS,new LinkedBlockingQueue<Runnable>(80),new ThreadPoolExecutor.DiscardOldestPolicy());
 static final android.util.LruCache<String,Bitmap> IMAGES=new android.util.LruCache<String,Bitmap>(4*1024*1024){protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};
 final MainActivity host;final SharedPreferences prefs;MurglarFeed murglar;LinearLayout root,releases,recommendations;TextView status,previewStatus;volatile boolean attached;boolean busy;volatile int generation;int artGeneration;List<JSONObject> displayed=new ArrayList<>();String activeUrl="";MediaPlayer preview;PlayerService paused;long pausedId=-1;
 final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,key)->{if(!attached||key==null)return;if(key.equals("releases")||key.equals("artists"))renderReleases();if(key.equals("networkEnabled")){stop(true);refresh(false);}};
 OnlineDiscovery(MainActivity h){host=h;prefs=TsunaCatalog.prefs(h);}
 int dp(float v){return host.dp(v);}
 TextView text(String value,int size,int color,int lines){TextView t=host.text(value,size,color);t.setMaxLines(lines);t.setEllipsize(TextUtils.TruncateAt.END);return t;}
 void gap(LinearLayout p,int size){host.gap(p,size);}
 void add(LinearLayout p,View v){host.add(p,v);}
 void heading(LinearLayout p,String title,String action,Runnable run){LinearLayout row=host.horizontal();row.setGravity(Gravity.CENTER_VERTICAL);TextView t=text(title,23,host.fg,1);t.setTypeface(FontCatalog.medium(host.fontStyle));host.weighted(row,t);if(action!=null){TextView a=text(action,12,host.accent,1);a.setGravity(Gravity.CENTER);a.setPadding(dp(8),dp(10),dp(8),dp(10));a.setOnClickListener(v->run.run());row.addView(a,new LinearLayout.LayoutParams(-2,-2));}add(p,row);}
 void mount(LinearLayout parent){
   root=host.vertical();releases=host.vertical();recommendations=host.vertical();status=text("",12,host.muted,3);previewStatus=text("",12,host.accent,2);previewStatus.setVisibility(View.GONE);
   add(root,releases);gap(root,22);add(root,recommendations);add(root,status);add(root,previewStatus);gap(root,28);murglar=new MurglarFeed(host,root,releases,recommendations);add(parent,root);
   root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
     public void onViewAttachedToWindow(View v){attached=true;prefs.registerOnSharedPreferenceChangeListener(listener);refresh(false);if(TsunaCatalog.enabled(host))for(String a:TsunaCatalog.followed(host))if(prefs.getLong("checked:"+TsunaCatalog.normalize(a),0)==0)TsunaReleaseJob.refreshArtist(host,a);}
     public void onViewDetachedFromWindow(View v){attached=false;generation++;artGeneration++;busy=false;prefs.unregisterOnSharedPreferenceChangeListener(listener);stop(true);}
   });
   if(root.isAttachedToWindow()){attached=true;prefs.registerOnSharedPreferenceChangeListener(listener);refresh(false);}
 }
 List<JSONObject> array(String key){JSONArray a=TsunaCatalog.read(host,key);ArrayList<JSONObject> result=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x!=null)result.add(x);}return result;}
 String artist(JSONObject x){return x.optString("artistName");}
 String trackKey(JSONObject x){return TsunaCatalog.songKey(artist(x),x.optString("trackName"));}
 String albumKey(JSONObject x){return WaveSelection.artistKey(artist(x))+"|"+TsunaCatalog.normalize(x.optString("collectionName"));}
 String date(JSONObject x){String s=x.optString("releaseDate");return s.substring(0,Math.min(10,s.length()));}
 String year(JSONObject x){String s=date(x);return s.length()>=4?s.substring(0,4):"";}
 Set<String> localKeys(){HashSet<String> out=new HashSet<>();for(Track t:host.tracks)out.add(TsunaCatalog.songKey(t.artist,t.title));return out;}
 Set<String> localAlbums(){HashSet<String> out=new HashSet<>();for(Track t:host.tracks)out.add(WaveSelection.artistKey(t.artist)+"|"+TsunaCatalog.normalize(t.album));return out;}
 void renderReleases(){
   releases.removeAllViews();heading(releases,"Новые релизы","Избранные артисты",()->TsunaDiscovery.showReleases(host));
   LinkedHashMap<String,JSONObject> unique=new LinkedHashMap<>();Set<String> owned=localAlbums();
   for(JSONObject x:array("releases"))if(TsunaCatalog.isFollowing(host,artist(x)))unique.put(albumKey(x),x);
   for(JSONObject x:array("feedReleases"))if(!owned.contains(albumKey(x))&&TsunaCatalog.releaseTime(x)>=System.currentTimeMillis()-365L*86400000)unique.putIfAbsent(albumKey(x),x);
   ArrayList<JSONObject> items=new ArrayList<>(unique.values());long now=System.currentTimeMillis();items.removeIf(x->TsunaCatalog.releaseTime(x)<=0);items.sort((a,b)->{long da=TsunaCatalog.releaseTime(a),db=TsunaCatalog.releaseTime(b);boolean fa=da>now,fb=db>now;if(fa!=fb)return fa?-1:1;return fa?Long.compare(da,db):Long.compare(db,da);});
   if(items.isEmpty()){add(releases,text(TsunaCatalog.enabled(host)?"Здесь появятся последние релизы знакомых и избранных артистов.":"Сеть отключена · сохранённые релизы",13,host.muted,3));return;}
   add(releases,text("По избранным артистам и музыкальным предпочтениям",12,host.muted,2));gap(releases,10);
   HorizontalScrollView sc=new HorizontalScrollView(host);sc.setHorizontalScrollBarEnabled(false);sc.setClipToPadding(false);LinearLayout row=host.horizontal();sc.addView(row,new FrameLayout.LayoutParams(-2,-2));
   int size=Math.max(112,Math.min(164,(host.getResources().getConfiguration().screenWidthDp-56)/2));
   Map<String,Integer> artists=new HashMap<>();int shown=0;for(JSONObject x:items){String a=WaveSelection.artistKey(artist(x));int count=artists.getOrDefault(a,0);if(count>=3)continue;artists.put(a,count+1);
     LinearLayout cell=host.vertical();ImageView image=image(x,12);cell.addView(image,new LinearLayout.LayoutParams(dp(size),dp(size)));gap(cell,7);TextView name=text(x.optString("collectionName"),15,host.fg,2);name.setTypeface(FontCatalog.medium(host.fontStyle));add(cell,name);add(cell,text(artist(x),12,host.muted,1));add(cell,text((TsunaCatalog.releaseTime(x)>now?"Скоро · ":"")+date(x)+(owned.contains(albumKey(x))?" · В коллекции":""),11,host.accent,2));TextView source=text("iTunes",11,host.muted,1);add(cell,source);cell.setOnClickListener(v->releaseDetails(x));row.addView(cell,new LinearLayout.LayoutParams(dp(size),-2));gap(row,12);if(++shown>=12)break;
   }add(releases,sc);
 }
 ImageView image(JSONObject x,int corner){ImageView v=new ImageView(host);v.setScaleType(ImageView.ScaleType.CENTER_CROP);v.setBackground(host.shape(host.panel,corner));v.setClipToOutline(true);String url=x.optString("artworkUrl100");v.setTag(url);Bitmap cached=IMAGES.get(url);if(cached!=null){v.setImageBitmap(cached);return v;}if(!TsunaCatalog.enabled(host)||!url.startsWith("https://"))return v;
   ART.execute(()->{try{URL u=new URL(url);if(!u.getHost().endsWith(".mzstatic.com"))return;HttpURLConnection cn=(HttpURLConnection)u.openConnection();cn.setConnectTimeout(6000);cn.setReadTimeout(6000);try{if(cn.getResponseCode()!=200)return;try(InputStream in=cn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>400000||Thread.currentThread().isInterrupted())return;out.write(b,0,n);}byte[] data=out.toByteArray();Bitmap bitmap=BitmapFactory.decodeByteArray(data,0,data.length);if(bitmap!=null){IMAGES.put(url,bitmap);host.runOnUiThread(()->{if(attached&&!host.destroyed&&url.equals(v.getTag())&&v.isAttachedToWindow())v.setImageBitmap(bitmap);});}}}finally{cn.disconnect();}}catch(Exception ignored){}});return v;
 }
 void releaseDetails(JSONObject x){stop(true);AlbumTracks.show(host,x);}
 void open(String url){if(!url.startsWith("https://"))return;try{host.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception ignored){}}
 // Persist the order of exposures; unseen tracks first, then least recently shown.
 ArrayList<String> exposureHistory(){
   ArrayList<String> out=new ArrayList<>();
   try{JSONArray history=new JSONArray(prefs.getString("remoteExposureOrder","[]"));for(int i=0;i<history.length();i++){String k=history.optString(i);if(!k.isEmpty()&&!out.contains(k))out.add(k);}}catch(Exception ignored){}
   if(out.isEmpty())out.addAll(prefs.getStringSet("remoteExposure",Collections.emptySet()));
   return out;
 }
 void selectRemote(boolean rotate){
   Set<String> local=localKeys(),hidden=prefs.getStringSet("remoteHidden",Collections.emptySet());
   LinkedHashMap<String,JSONObject> unique=new LinkedHashMap<>();
   for(JSONObject x:array("feedTracks"))if(!local.contains(trackKey(x))&&!hidden.contains(trackKey(x))&&!x.optString("trackName").isEmpty())unique.put(trackKey(x),x);
   ArrayList<JSONObject> pool=new ArrayList<>(unique.values());
   ArrayList<String> history=exposureHistory();Map<String,Integer> recency=new HashMap<>();
   for(int i=0;i<history.size();i++)recency.put(history.get(i),i);
   long seed=rotate?System.nanoTime():prefs.getLong("feedSeed",0);if(seed==0)seed=System.nanoTime();
   Collections.shuffle(pool,new Random(seed));pool.sort(Comparator.comparingInt(x->recency.getOrDefault(trackKey(x),-1)));
   ArrayList<JSONObject> out=new ArrayList<>();Map<String,Integer> count=new HashMap<>();Set<String> chosen=new HashSet<>();Set<String> known=new HashSet<>();for(Track t:host.tracks)known.add(TsunaCatalog.songArtist(t.artist));
   for(int pass=0;pass<3&&out.size()<12;pass++){int target=pass==0?6:12;for(JSONObject x:pool){String a=TsunaCatalog.songArtist(artist(x)),key=trackKey(x);if(chosen.contains(key)||pass==0&&known.contains(a)||count.getOrDefault(a,0)>=(pass==2?2:1))continue;out.add(x);chosen.add(key);count.merge(a,1,Integer::sum);if(out.size()>=target)break;}}
   displayed=out;for(JSONObject x:out){String key=trackKey(x);history.remove(key);history.add(key);}
   while(history.size()>1200)history.remove(0);
   prefs.edit().putLong("feedSeed",seed).putString("remoteExposureOrder",new JSONArray(history).toString()).remove("remoteExposure").apply();renderRecommendations();
 }
 void renderRecommendations(){
   Set<String> owned=localKeys();displayed.removeIf(x->owned.contains(trackKey(x)));
   recommendations.removeAllViews();heading(recommendations,"Вам может понравиться","Сохранённые",()->TsunaDiscovery.saved(host));add(recommendations,text("Только музыка вне твоей медиатеки",12,host.muted,2));gap(recommendations,10);
   if(displayed.isEmpty()){add(recommendations,text(TsunaCatalog.enabled(host)?"Новые композиции появятся после проверки каталога.":"Нет сохранённых рекомендаций",13,host.muted,2));return;}
   for(JSONObject x:displayed){String a=artist(x),name=x.optString("trackName"),url=x.optString("previewUrl");LinearLayout item=host.vertical();LinearLayout row=host.horizontal();row.setGravity(Gravity.CENTER_VERTICAL);ImageView cover=image(x,10);row.addView(cover,new LinearLayout.LayoutParams(dp(54),dp(54)));gap(row,11);LinearLayout labels=host.vertical();TextView title=text(name,16,host.fg,2);title.setTypeface(FontCatalog.medium(host.fontStyle));add(labels,title);add(labels,text(a,13,host.muted,1));String genre=x.optString("primaryGenreName");if(x.has("similarTo"))add(labels,text("Похоже на "+x.optString("similarTo"),12,host.accent,1));else add(labels,text(year(x)+(genre.isEmpty()?"":" · "+genre),11,host.muted,1));host.weighted(row,labels);
     if(TsunaCatalog.enabled(host)&&url.startsWith("https://")){TextView play=host.glyph(activeUrl.equals(url)?"pause":"play",host.accent,23,()->play(url,a+" — "+name));play.setContentDescription("Демо iTunes · "+name);row.addView(play,new LinearLayout.LayoutParams(dp(40),dp(46)));}
     TextView copy=host.glyph("edit",host.muted,20,()->TsunaDiscovery.copy(host,a+" — "+name));copy.setContentDescription("Копировать артист — название");row.addView(copy,new LinearLayout.LayoutParams(dp(36),dp(46)));
     TextView save=host.glyph(TsunaCatalog.saved(host,x)?"heartFill":"heart",host.accent,20,()->{});save.setContentDescription("Хочу послушать");save.setOnClickListener(v->{boolean saved=TsunaCatalog.saved(host,x);if(saved)TsunaCatalog.forget(host,x);else TsunaCatalog.remember(host,x);host.symbol(save,saved?"heart":"heartFill",host.accent,20);});row.addView(save,new LinearLayout.LayoutParams(dp(36),dp(46)));add(item,row);
     LinearLayout meta=host.horizontal();TextView album=text(x.optString("collectionName")+" · iTunes",11,host.muted,1);album.setPadding(dp(65),dp(2),0,dp(6));host.weighted(meta,album);album.setOnClickListener(v->open(x.optString("trackViewUrl")));TextView more=host.glyph("more",host.muted,17,()->trackActions(x));more.setContentDescription("Действия с рекомендацией");meta.addView(more,new LinearLayout.LayoutParams(dp(36),dp(30)));add(item,meta);row.setOnLongClickListener(v->{trackActions(x);return true;});add(recommendations,item);View divider=new View(host);divider.setBackgroundColor(host.blend(host.panel,host.muted,.13f));recommendations.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));gap(recommendations,8);
   }
 }
 void trackActions(JSONObject x){String a=artist(x),n=x.optString("trackName");host.actionSheet(n,a,new String[]{"Копировать артист — название","Копировать название","Копировать исполнителя","Не рекомендовать","Открыть в iTunes","Найти в Murglar"},new String[]{"edit","edit","edit","close","info","search"},i->{if(i==5)ServicePicker.find(host,a,n);else if(i==0)TsunaDiscovery.copy(host,a+" — "+n);else if(i==1)TsunaDiscovery.copy(host,n);else if(i==2)TsunaDiscovery.copy(host,a);else if(i==3){Set<String> hidden=new HashSet<>(prefs.getStringSet("remoteHidden",Collections.emptySet()));hidden.add(trackKey(x));prefs.edit().putStringSet("remoteHidden",hidden).apply();displayed.removeIf(v->trackKey(v).equals(trackKey(x)));renderRecommendations();}else open(x.optString("trackViewUrl"));});}
 void refresh(boolean force){if(!attached||host.destroyed)return;if(murglar!=null)murglar.refresh(force);renderReleases();if(!displayed.isEmpty()){Set<String> owned=localKeys();if(displayed.removeIf(x->owned.contains(trackKey(x))))selectRemote(false);}if(busy)return;if(!TsunaCatalog.enabled(host)){if(force||displayed.isEmpty())selectRemote(force);status.setText("Сеть отключена · показываем кеш");return;}long now=System.currentTimeMillis();long last=prefs.getLong("feedLastFetch",0);if(last>0&&now-last<(force?60000:6*60*60*1000L)&&!array("feedTracks").isEmpty()){if(force||displayed.isEmpty())selectRemote(force);status.setText("Подборка из кеша · обновление по кнопке ↻");return;}if(displayed.isEmpty())selectRemote(false);
   ArrayList<Track> all=new ArrayList<>(host.tracks);if(all.isEmpty()){if(force)selectRemote(true);status.setText("Добавь музыку, чтобы подобрать рекомендации автоматически");return;}
   Map<String,?> history=host.historyPrefs().getAll();Set<String> liked=new HashSet<>(host.favorites);ArrayList<String> preferred=TsunaIntelligence.preferredArtists(all,liked,history,80);if(preferred.isEmpty())return;
   int cursor=Math.floorMod(prefs.getInt("feedArtistCursor",0),preferred.size());ArrayList<String> seeds=new ArrayList<>();for(int i=0;i<Math.min(3,preferred.size());i++)seeds.add(preferred.get((cursor+i)%preferred.size()));
   Map<String,Double> genres=new HashMap<>();for(Track t:all){String genre=t.genre==null?"":t.genre.trim();if(genre.isEmpty()||genre.length()>40)continue;double weight=.1+Math.log1p(TsunaIntelligence.n(history,"count:"+t.id))+(liked.contains(""+t.id)?2:0);genres.merge(genre,weight,Double::sum);}
   ArrayList<String> gs=new ArrayList<>(genres.keySet());gs.sort((a,b)->Double.compare(genres.get(b),genres.get(a)));String genre=gs.isEmpty()?"":gs.get(Math.floorMod(prefs.getInt("feedGenreCursor",0),Math.min(8,gs.size())));
   Set<String> local=localKeys();List<JSONObject> prior=array("feedTracks"),priorAlbums=array("feedReleases");final int token=++generation;busy=true;status.setText("Обновляем рекомендации и релизы…");Context ctx=host.getApplicationContext();int nextCursor=(cursor+seeds.size())%preferred.size();
   HashSet<String> ownedArtists=new HashSet<>();
   for(Track t:all)ownedArtists.add(WaveSelection.artistKey(t.artist));
   NETWORK.execute(()->{LinkedHashMap<String,JSONObject> songs=new LinkedHashMap<>(),albums=new LinkedHashMap<>();for(JSONObject x:prior)if(!local.contains(trackKey(x)))songs.put(trackKey(x),x);for(JSONObject x:priorAlbums)albums.put(albumKey(x),x);int success=0;boolean failed=false;try{
      for(String a:seeds){if(!attached||generation!=token||!TsunaCatalog.enabled(ctx)||host.destroyed)return;try{JSONArray data=TsunaCatalog.search(a,false);if(data!=null){
        success++;collectTracks(songs,data,local,a,"");
        if(success==1&&!songs.isEmpty()&&TsunaCatalog.enabled(ctx)){
            prefs.edit().putString("feedTracks",bounded(songs,360).toString()).apply();
            host.runOnUiThread(()->{
                if(attached&&generation==token&&!host.destroyed&&displayed.isEmpty())selectRemote(false);
            });
        }
      }}catch(Exception e){failed=true;}Thread.sleep(1200);}
      if(!attached||generation!=token)return;
      if(TsunaCatalog.enabled(ctx)&&!host.destroyed){
        String seed=seeds.get(0);
        List<String> related=RelatedArtists.find(ctx,seed,ownedArtists);
        for(int i=0;i<Math.min(2,related.size())&&TsunaCatalog.enabled(ctx);i++){
          String name=related.get(i);
          try{
            JSONArray hits=TsunaCatalog.search(name,false);
            if(hits!=null){
              for(int j=0;j<hits.length();j++)if(hits.optJSONObject(j)!=null)hits.getJSONObject(j).put("similarTo",seed);
              collectTracks(songs,hits,local,name,"");
              success++;
            }
          }catch(Exception ignored){}
          Thread.sleep(1100);
        }
      }
      if(!attached||generation!=token)return;
      if(!genre.isEmpty()&&TsunaCatalog.enabled(ctx)){try{JSONArray data=TsunaCatalog.search(genre,false,TsunaCatalog.country(),false);if(data!=null){success++;collectTracks(songs,data,local,"",genre);}}catch(Exception e){failed=true;}Thread.sleep(1200);}
      for(String a:seeds.subList(0,Math.min(2,seeds.size()))){if(!attached||generation!=token||!TsunaCatalog.enabled(ctx))return;try{ArrayList<JSONObject> result=TsunaReleaseJob.matches(TsunaCatalog.search(a,true),a);result.sort((x,y)->Long.compare(TsunaCatalog.releaseTime(y),TsunaCatalog.releaseTime(x)));int n=0;for(JSONObject x:result){albums.put(albumKey(x),x);if(++n>=6)break;}success++;}catch(Exception e){failed=true;}Thread.sleep(1200);}
   }catch(InterruptedException e){Thread.currentThread().interrupt();}final int ok=success;final boolean error=failed;
   if(ok>0&&TsunaCatalog.enabled(ctx)){JSONArray trackArray=bounded(songs,360),albumArray=bounded(albums,120);prefs.edit().putString("feedTracks",trackArray.toString()).putString("feedReleases",albumArray.toString()).putLong("feedLastFetch",System.currentTimeMillis()).putInt("feedArtistCursor",nextCursor).putInt("feedGenreCursor",prefs.getInt("feedGenreCursor",0)+1).apply();}
   host.runOnUiThread(()->{if(!attached||host.destroyed||generation!=token)return;busy=false;renderReleases();selectRemote(true);status.setText(ok>0?(displayed.isEmpty()?"Новых композиций пока не найдено · обнови подборку":error?"Часть каталога недоступна · показаны найденные записи":"Подборка обновлена"):"Каталог недоступен · сохранённые результаты");});});
 }
 static JSONArray bounded(LinkedHashMap<String,JSONObject> values,int limit){ArrayList<JSONObject> list=new ArrayList<>(values.values());JSONArray a=new JSONArray();for(int i=Math.max(0,list.size()-limit);i<list.size();i++)a.put(list.get(i));return a;}
 void collectTracks(Map<String,JSONObject> result,JSONArray data,Set<String> local,String artist,String genre){int count=0;String a=WaveSelection.artistKey(artist),g=TsunaCatalog.normalize(genre);for(int i=0;i<data.length();i++){JSONObject x=data.optJSONObject(i);if(x==null||x.optString("trackName").isEmpty())continue;String key=trackKey(x),actual=WaveSelection.artistKey(artist(x)),tag=TsunaCatalog.normalize(x.optString("primaryGenreName"));if(local.contains(key)||!a.isEmpty()&&!a.equals(actual)||!g.isEmpty()&&(tag.isEmpty()||!tag.contains(g)&&!g.contains(tag)))continue;if(!result.containsKey(key)){result.put(key,x);if(++count>=35)break;}}}
 void play(String url,String label){if(!TsunaCatalog.enabled(host))return;if(preview!=null&&url.equals(activeUrl)){stop(true);return;}stop(false);activeUrl=url;if(paused==null&&host.service!=null&&host.service.current()!=null&&host.service.isPlaying()){paused=host.service;pausedId=paused.current().id;paused.pause();}try{MediaPlayer mp=new MediaPlayer();preview=mp;mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());mp.setDataSource(url);mp.setOnPreparedListener(p->{if(!attached||preview!=p)return;if(host.service!=null&&host.service.isPlaying()){stop(false);return;}p.start();previewStatus.postDelayed(()->{if(preview==p)stop(true);},30000);previewStatus.setText("Демо iTunes · "+label+" · нажми для остановки");});mp.setOnCompletionListener(p->{if(preview==p)stop(true);});mp.setOnErrorListener((p,w,e)->{if(preview==p){stop(true);status.setText("Демо недоступно");}return true;});mp.prepareAsync();previewStatus.setText("Загрузка демо · "+label);previewStatus.setVisibility(View.VISIBLE);previewStatus.setOnClickListener(v->stop(true));renderRecommendations();}catch(Exception e){stop(true);status.setText("Демо недоступно");}}
 void stop(boolean resume){MediaPlayer p=preview;preview=null;activeUrl="";if(p!=null)try{p.release();}catch(Exception ignored){}if(previewStatus!=null)previewStatus.setVisibility(View.GONE);if(resume&&paused!=null){PlayerService s=paused;long id=pausedId;paused=null;pausedId=-1;if(host.service==s&&s.current()!=null&&s.current().id==id&&!s.isPlaying()&&!s.playWhenReady)s.resume();}if(attached&&p!=null)renderRecommendations();}
 void localPlayback(Track t){if(murglar!=null)murglar.onLocalPlayback();if(preview!=null&&host.service!=null&&(host.service.isPlaying()||host.service.playWhenReady)){paused=null;pausedId=-1;stop(false);}}
}
