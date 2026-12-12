package com.tarjamp.music;
import android.app.Dialog;
import android.content.*;
import android.graphics.Color;
import android.media.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
/** Separate catalog surface: local files and remote metadata never enter the same playback queue. */
final class TsunaDiscovery {
 final MainActivity host; final Dialog dialog; final LinearLayout root,rows;final TextView status; final EditText search;
 final java.util.concurrent.ExecutorService network=java.util.concurrent.Executors.newSingleThreadExecutor();
 final Set<String> local=new HashSet<>();MediaPlayer preview;PlayerService pausedService;long pausedId=-1;volatile boolean closed;volatile int generation;String initial;
 static void show(MainActivity h,String artist){new TsunaDiscovery(h,artist,false);}
 static void showReleases(MainActivity h){new TsunaDiscovery(h,null,true);}
 static void copy(MainActivity h,String value){android.content.ClipboardManager c=(android.content.ClipboardManager)h.getSystemService(Context.CLIPBOARD_SERVICE);if(c!=null){c.setPrimaryClip(ClipData.newPlainText("Tsuna",value));Toast.makeText(h,"Скопировано",Toast.LENGTH_SHORT).show();}}
 static void follow(MainActivity h,String artist){boolean on=TsunaCatalog.toggle(h,artist);Toast.makeText(h,on?"Отслеживаем новые релизы: "+artist:"Подписка отключена",Toast.LENGTH_SHORT).show();}
 TsunaDiscovery(MainActivity h,String artist,boolean releases){
   host=h;initial=artist;for(Track t:h.tracks)local.add(TsunaCatalog.key(t.artist,t.title));
   dialog=new Dialog(h);root=h.vertical();root.setBackground(h.skin.sheet());root.setPadding(h.dp(18),h.dp(15),h.dp(18),h.dp(14));
   LinearLayout header=h.horizontal();header.setGravity(Gravity.CENTER_VERTICAL);h.weighted(header,h.text(releases?"Новые релизы":"Открытия",25,h.fg));header.addView(h.glyph("close",h.fg,22,dialog::dismiss),new LinearLayout.LayoutParams(h.dp(42),h.dp(42)));h.add(root,header);
   h.add(root,h.text(releases?"Отслеживаемые артисты · каталог iTunes":"Музыка вне твоей медиатеки · данные и демо iTunes",12,h.muted));h.gap(root,10);
   search=new EditText(h);search.setSingleLine(true);search.setTextColor(h.fg);search.setHintTextColor(h.muted);search.setText(artist==null?"":artist);search.setHint("Исполнитель");
   if(!releases){LinearLayout searchRow=h.horizontal();searchRow.setGravity(Gravity.CENTER_VERTICAL);h.weighted(searchRow,search);searchRow.addView(h.glyph("search",h.accent,24,()->load()),new LinearLayout.LayoutParams(h.dp(48),h.dp(48)));h.add(root,searchRow);search.setOnEditorActionListener((v,a,e)->{load();return true;});LinearLayout actions=h.horizontal();h.weighted(actions,h.button("Для тебя",()->{search.setText("");load();}));h.gap(actions,8);h.weighted(actions,h.button("Хочу послушать",()->showSaved()));h.add(root,actions);}
   status=h.text("",12,h.muted);h.add(root,status);ScrollView sc=new ScrollView(h);sc.setFillViewport(false);rows=h.vertical();sc.addView(rows);root.addView(sc,new LinearLayout.LayoutParams(-1,h.dp(Math.max(180,Math.min(480,h.getResources().getConfiguration().screenHeightDp-240)))));
   dialog.setOnDismissListener(x->{closed=true;generation++;network.shutdownNow();stopPreview(true);});h.showStyledSheet(dialog,root);
   if(releases)releaseRows();else load();
 }
 void reset(String message){generation++;stopPreview(true);rows.removeAllViews();status.setText(message);}
 void load(){reset("Загружаем каталог…");final int token=generation;String q=search.getText().toString().trim();ArrayList<String> artists=q.isEmpty()?TsunaIntelligence.preferredArtists(new ArrayList<>(host.tracks),host.favorites,host.historyPrefs().getAll(),3):new ArrayList<>(Collections.singletonList(q));
   if(artists.isEmpty()){status.setText("Введи имя артиста для поиска");return;}
   network.execute(()->{ArrayList<JSONObject> result=new ArrayList<>();Set<String> seen=new HashSet<>();boolean failed=false;for(String a:artists){if(Thread.currentThread().isInterrupted()||closed||generation!=token)break;try{JSONArray data=TsunaCatalog.search(a,false);if(data==null)continue;int count=0;for(int i=0;i<data.length();i++){JSONObject x=data.optJSONObject(i);if(x==null||x.optString("trackName").isEmpty())continue;String key=TsunaCatalog.key(x.optString("artistName"),x.optString("trackName"));if(local.contains(key)||!seen.add(key))continue;if(!TsunaCatalog.normalize(x.optString("artistName")).contains(TsunaCatalog.normalize(a)))continue;result.add(x);if(++count>=12)break;}Thread.sleep(1100);}catch(InterruptedException e){Thread.currentThread().interrupt();break;}catch(Exception e){failed=true;}}
     final boolean error=failed;host.runOnUiThread(()->{if(closed||generation!=token)return;status.setText(result.isEmpty()?(error?"Каталог недоступен. Попробуй позже.":"Не найдено новых композиций"):"Вне медиатеки · "+result.size()+" композиций");for(JSONObject x:result)trackRow(x);});});
 }
 void showSaved(){reset("Сохранённые композиции");JSONArray data=TsunaCatalog.read(host,"saved");for(int i=0;i<data.length();i++){JSONObject x=data.optJSONObject(i);if(x!=null)trackRow(x);}if(data.length()==0)status.setText("Пока ничего не сохранено");}
 void releaseRows(){reset("Подписки на артистов");Set<String> artists=TsunaCatalog.followed(host);for(String a:artists){LinearLayout r=host.horizontal();host.weighted(r,host.text(a,16,host.fg));r.addView(host.glyph("close",host.muted,20,()->{follow(host,a);releaseRows();}),new LinearLayout.LayoutParams(host.dp(44),host.dp(46)));host.add(rows,r);}
   host.add(rows,host.button("Проверить сейчас",()->{reset("Проверяем релизы…");final int token=generation;network.execute(()->{TsunaReleaseJob.check(host.getApplicationContext());host.runOnUiThread(()->{if(!closed&&token==generation)releaseRows();});});}));host.gap(rows,12);
   if(artists.isEmpty())host.add(rows,host.text("Подпишись на артиста в его карточке. Проверки проходят в фоне при доступе к сети.",14,host.muted));JSONArray data=TsunaCatalog.read(host,"releases");for(int i=0;i<data.length();i++){JSONObject x=data.optJSONObject(i);if(x==null||!TsunaCatalog.isFollowing(host,x.optString("artistName")))continue;String date=x.optString("releaseDate");String title=x.optString("collectionName");String artist=x.optString("artistName");host.add(rows,host.text(title,17,host.fg));host.add(rows,host.text(artist+" · "+date.substring(0,Math.min(10,date.length())),12,host.muted));host.add(rows,host.button("Открыть в iTunes",()->open(x.optString("collectionViewUrl"))));host.gap(rows,10);}
 }
 void trackRow(JSONObject x){String artist=x.optString("artistName"),name=x.optString("trackName"),album=x.optString("collectionName");String line=artist+" — "+name;
   LinearLayout item=host.vertical();item.setPadding(0,host.dp(10),0,host.dp(10));LinearLayout r=host.horizontal();r.setGravity(Gravity.CENTER_VERTICAL);LinearLayout words=host.vertical();TextView title=host.text(name,17,host.fg);title.setMaxLines(2);host.add(words,title);host.add(words,host.text(artist+" · "+album,12,host.muted));if(local.contains(TsunaCatalog.key(artist,name)))host.add(words,host.text("В медиатеке",11,host.accent));host.weighted(r,words);r.addView(host.glyph("more",host.fg,22,()->host.actionSheet(name,artist,new String[]{"Копировать артист — название","Копировать название","Копировать исполнителя","Хочу послушать","Открыть в iTunes"},new String[]{"edit","edit","edit","heart","info"},i->{if(i==0)copy(host,line);else if(i==1)copy(host,name);else if(i==2)copy(host,artist);else if(i==3){TsunaCatalog.remember(host,x);Toast.makeText(host,"Сохранено",0).show();}else open(x.optString("trackViewUrl"));})),new LinearLayout.LayoutParams(host.dp(38),host.dp(44)));host.add(item,r);LinearLayout controls=host.horizontal();String url=x.optString("previewUrl");if(url.startsWith("https://"))host.weighted(controls,host.button("Демо / стоп",()->play(url)));host.weighted(controls,host.button("Копировать",()->copy(host,line)));host.weighted(controls,host.button("iTunes",()->open(x.optString("trackViewUrl"))));host.add(item,controls);host.add(rows,item);View divider=new View(host);divider.setBackgroundColor(host.blend(host.panel,host.muted,.18f));rows.addView(divider,new LinearLayout.LayoutParams(-1,host.dp(1)));}
 void open(String url){if(!url.startsWith("https://"))return;try{host.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception ignored){}}
 void play(String url){if(preview!=null&&url.equals(activePreview)){stopPreview(true);status.setText("Демо остановлено");return;}stopPreview(false);activePreview=url;if(pausedService==null&&host.service!=null&&host.service.current()!=null&&host.service.isPlaying()){pausedService=host.service;pausedId=host.service.current().id;pausedService.pause();}
   try{MediaPlayer mp=new MediaPlayer();preview=mp;mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());mp.setDataSource(url);mp.setOnPreparedListener(p->{if(closed||preview!=p){return;}p.start();status.setText("Демо · iTunes");});mp.setOnCompletionListener(p->{if(preview==p)stopPreview(true);});mp.setOnErrorListener((p,w,e)->{if(preview==p){stopPreview(true);status.setText("Демо недоступно");}return true;});mp.prepareAsync();status.setText("Загрузка демо…");}catch(Exception e){stopPreview(true);status.setText("Демо недоступно");}
 }
 String activePreview="";
 void stopPreview(boolean resume){MediaPlayer p=preview;preview=null;activePreview="";if(p!=null){try{p.release();}catch(Exception ignored){}}if(resume&&pausedService!=null){PlayerService s=pausedService;long id=pausedId;pausedService=null;pausedId=-1;if(host.service==s&&s.current()!=null&&s.current().id==id&&!s.isPlaying()&&!s.playWhenReady)s.resume();}}
}
