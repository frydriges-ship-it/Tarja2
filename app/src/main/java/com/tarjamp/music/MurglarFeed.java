package com.tarjamp.music;

import android.app.Dialog;
import android.content.*;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.DocumentsContract;
import android.util.Size;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Optional SAF metadata feed. Never opens audio or recursively scans a service. */
final class MurglarFeed {
 static final int PICK_RELEASES=196,PICK_RECS=197,PICK_ARTIST_ROOT=198;
 static final ExecutorService IO=Executors.newFixedThreadPool(2);
 static final ExecutorService COVERS=Executors.newFixedThreadPool(2);
 static final ExecutorService ARTIST_IO=Executors.newSingleThreadExecutor();
 static final android.util.LruCache<String,Bitmap> ART=new android.util.LruCache<String,Bitmap>(6*1024*1024){protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};
 static final String[] KEYS={"releases","recommendations","artist-roots"};
 static final String[] TITLES={"Новые релизы","Вам может понравиться","Поиск новинок артиста"};
 static SharedPreferences prefs(MainActivity h){return h.getSharedPreferences("murglar-feed",0);}
 static ArrayList<String> sources(MainActivity h,int type){ArrayList<String> out=new ArrayList<>();try{JSONArray a=new JSONArray(prefs(h).getString("sources:"+KEYS[type],"[]"));for(int i=0;i<a.length();i++){String v=a.optString(i);if(!v.isEmpty()&&!out.contains(v))out.add(v);}}catch(Exception ignored){}String old=prefs(h).getString(KEYS[type],"");if(out.isEmpty()&&!old.isEmpty())out.add(old);return out;}
 static String source(MainActivity h,int type){return new JSONArray(sources(h,type)).toString();}
 static void saveSources(MainActivity h,int type,List<String> items){prefs(h).edit().putString("sources:"+KEYS[type],new JSONArray(items).toString()).remove(KEYS[type]).remove("cache:"+KEYS[type]).remove("time:"+KEYS[type]).remove("diagnostic:"+KEYS[type]).apply();}
 static void pick(MainActivity h,int type){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);try{h.startActivityForResult(i,type==0?PICK_RELEASES:type==1?PICK_RECS:PICK_ARTIST_ROOT);}catch(Exception e){Toast.makeText(h,"Системный выбор папки недоступен",Toast.LENGTH_LONG).show();}}
 static void accept(MainActivity h,int request,Intent data){if(data==null||data.getData()==null)return;int type=request==PICK_RELEASES?0:request==PICK_RECS?1:2;Uri uri=data.getData();try{DocumentsContract.getTreeDocumentId(uri);if(!AUTHORITY.equals(uri.getAuthority()))throw new IllegalArgumentException("Выберите Murglar");ArrayList<String> items=sources(h,type);if(items.contains(uri.toString())){Toast.makeText(h,"Этот источник уже подключён",0).show();return;}if(items.size()>=6){Toast.makeText(h,"До 6 разделов на подборку",0).show();return;}h.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);items.add(uri.toString());saveSources(h,type,items);Toast.makeText(h,"Источников: "+items.size(),0).show();if(h.page.equals("discover"))h.build();}catch(Exception e){Toast.makeText(h,"Не удалось получить доступ к разделу Murglar",Toast.LENGTH_LONG).show();}}
 static String sourceName(MainActivity h,String raw){return prefs(h).getString("name:"+raw,"Раздел Murglar");}
 static void resolveName(MainActivity h,String raw,TextView label){IO.execute(()->{try{Uri tree=Uri.parse(raw);Uri doc=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));String name;try(Cursor c=h.getContentResolver().query(doc,new String[]{"_display_name","summary"},null,null,null)){if(c==null||!c.moveToFirst())return;name=field(c,"_display_name");String summary=field(c,"summary");if(!summary.isEmpty()&&!summary.equals(name))name+=" · "+summary;}if(name.isEmpty())return;String text=name;prefs(h).edit().putString("name:"+raw,text).apply();h.runOnUiThread(()->{if(!h.destroyed)label.setText(text);});}catch(Exception ignored){}});}
 static void settings(MainActivity h){Dialog d=new Dialog(h);LinearLayout c=h.vertical();c.setPadding(h.dp(16),h.dp(16),h.dp(16),h.dp(16));c.setBackground(h.skin.sheet());h.add(c,h.text("Источники музыки",23,h.fg));h.add(c,h.text("Подключай несколько сервисов Murglar отдельно для новинок и рекомендаций. Результаты объединяются без повторов.",13,h.muted));ScrollView scroll=new ScrollView(h);LinearLayout list=h.vertical();scroll.addView(list);for(int i=0;i<3;i++){final int type=i;h.gap(list,12);ArrayList<String> items=sources(h,i);h.add(list,h.text(TITLES[i]+" · "+items.size(),17,h.fg));if(i==2)h.add(list,h.text("Если поиск внутри выбранных разделов недоступен, подключи корень сервиса (например Deezer) здесь. Вся медиатека не сканируется.",12,h.muted));for(String raw:items){LinearLayout row=h.horizontal();TextView name=h.text(sourceName(h,raw),14,h.fg);h.weighted(row,name);resolveName(h,raw,name);row.addView(h.glyph("close",h.muted,20,()->{ArrayList<String> remaining=sources(h,type);remaining.remove(raw);saveSources(h,type,remaining);d.dismiss();if(h.page.equals("discover"))h.build();settings(h);}),new LinearLayout.LayoutParams(h.dp(40),h.dp(44)));h.add(list,row);}h.add(list,h.button("+ Добавить сервис / раздел",()->{d.dismiss();pick(h,type);}));String diagnostic=prefs(h).getString("diagnostic:"+KEYS[type],"");if(!diagnostic.isEmpty())h.add(list,h.text(diagnostic,11,h.muted));}c.addView(scroll,new LinearLayout.LayoutParams(-1,h.dp(340)));h.add(c,h.button("Закрыть",d::dismiss));h.showStyledSheet(d,c);}
 static String field(Cursor c,String... names){for(String name:names){int i=c.getColumnIndex(name);if(i>=0&&!c.isNull(i)){String v=c.getString(i);if(v!=null&&!v.trim().isEmpty())return v.trim();}}return "";}

 // SAF providers are only required to return document IDs, display names and MIME types.
 static final String AUDIO_SUFFIX="(?i)\\.(mp3|flac|m4a|aac|ogg|opus|wav|wma|alac|aiff|ape|mp4|mka)$";
 static String cleanName(String name){return name.replaceFirst(AUDIO_SUFFIX,"").trim();}
 static String[] splitCredit(String name){for(String sep:new String[]{" - "," — "," – "," − "}){int at=name.indexOf(sep);if(at>0&&at+sep.length()<name.length())return new String[]{name.substring(0,at).trim(),name.substring(at+sep.length()).trim()};}return new String[]{"",name.trim()};}

 static final String AUTHORITY="com.badmanners.murglar.provider.nodes";
 static final class Node {final String id,label;final int depth,priority;Node(String i,String l,int d,int p){id=i;label=l;depth=d;priority=p;}}
 // Murglar's published provider contract: null projection returns all default metadata.
 static final String[] META_COLUMNS={"document_id","mime_type","_display_name","summary","last_modified","flags","_size","__flags","track_alt","title","artist","duration","album","track","year","genre","bitrate","rg_gain","rg_peak"};
 static Cursor metadataCursor(MainActivity h,Uri uri,CancellationSignal signal){try{Cursor c=h.getContentResolver().query(uri,META_COLUMNS,null,null,null,signal);if(c!=null){if(c.getColumnIndex("document_id")>=0&&c.getColumnIndex("mime_type")>=0&&c.getColumnIndex("_display_name")>=0)return c;c.close();}}catch(RuntimeException e){signal.throwIfCanceled();}return h.getContentResolver().query(uri,null,null,null,null,signal);}
 static int integer(Cursor c,String key){try{return Integer.parseInt(field(c,key));}catch(Exception e){return 0;}}
 static String labelKey(String raw){return WaveSelection.words(raw);}
 static int category(String raw,int type){String n=labelKey(raw);if(type==0){if(n.contains("новинк")||n.contains("новые релиз")||n.contains("новые альбом")||n.contains("новая музыка")||n.contains("new release")||n.contains("new album")||n.contains("new music")||n.contains("latest release"))return 3;if(n.equals("обзор")||n.equals("browse")||n.equals("explore")||n.equals("discover"))return 2;}else{if(n.contains("рекомендац")||n.contains("recommend")||n.contains("для вас")||n.contains("для тебя")||n.contains("специально для вас")||n.contains("for you")||n.contains("made for")||n.contains("mixes"))return 3;if(n.equals("flow"))return 2;}return 0;}
 static boolean otherCategory(String raw,int type){String n=labelKey(raw);return category(raw,1-type)>0||n.contains("любимые исполнители")&&type==0||n.contains("favorite artists")&&type==0||n.contains("миксы на основе")&&type==0||n.contains("flow")&&type==0||n.equals("история")||n.equals("history")||n.startsWith("мои ")||n.startsWith("my ")||n.equals("избранное")||n.equals("favorites");}
 static final class Scan {final JSONArray items;final int folders,rows,files,unknown,dirs,errors;final boolean limited;final String sample;Scan(JSONArray i,int f,int r,int a,int u,int d,int e,boolean l,String s){items=i;folders=f;rows=r;files=a;unknown=u;dirs=d;errors=e;limited=l;sample=s;}String summary(){return "Папок проверено: "+folders+" · вложенных: "+dirs+" · записей: "+rows+" · треков: "+files+(unknown>0?" · без артиста: "+unknown:"")+(errors>0?" · ошибок папок: "+errors:"")+(limited?" · достигнут лимит":"")+(sample.isEmpty()?"":"\nРазделы: "+sample);}}
 static Scan query(MainActivity h,String raw,int type,CancellationSignal signal,boolean force)throws Exception{
   Uri tree=Uri.parse(raw);String rootId=DocumentsContract.getTreeDocumentId(tree);JSONArray out=new JSONArray();
   if(force&&AUTHORITY.equals(tree.getAuthority()))try{h.getContentResolver().call(Uri.parse("content://"+AUTHORITY),"resetCache",DocumentsContract.buildDocumentUriUsingTree(tree,rootId).toString(),null);}catch(RuntimeException ignored){}
   PriorityQueue<Node> pending=new PriorityQueue<>((x,y)->{int p=Integer.compare(y.priority,x.priority);return p!=0?p:Integer.compare(y.depth,x.depth);});
   Set<String> visited=new HashSet<>(),unique=new HashSet<>();LinkedHashSet<String> samples=new LinkedHashSet<>();pending.add(new Node(rootId,"",0,0));int folders=0,rows=0,files=0,unknown=0,dirs=0,errors=0;
   // Prefer leaf playlists/albums and the selected discovery category. Never download tracks.
   while(!pending.isEmpty()&&folders<32&&rows<900&&out.length()<120){signal.throwIfCanceled();Node parent=pending.remove();if(!visited.add(parent.id))continue;folders++;Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parent.id);ArrayList<Node> childrenNodes=new ArrayList<>();
     try(Cursor c=metadataCursor(h,children,signal)){if(c==null){if(parent.depth==0)throw new IllegalStateException("Нет ответа");errors++;continue;}while(rows<900&&out.length()<120&&c.moveToNext()){rows++;signal.throwIfCanceled();String id=field(c,"document_id"),name=field(c,"_display_name"),mime=field(c,"mime_type");if(id.isEmpty()||name.isEmpty())continue;
       boolean dir=DocumentsContract.Document.MIME_TYPE_DIR.equals(mime);String artist=field(c,"artist","artist_name","artists"),title=field(c,"title","track_title","track_name"),album=field(c,"album","album_name"),date=field(c,"release_date","releaseDate","year"),summary=field(c,"summary");String[] parts=splitCredit(cleanName(name));
       if(dir){dirs++;if(samples.size()<5)samples.add(name.length()>45?name.substring(0,45):name);int cat=category(name,type),flags=integer(c,"__flags");if(parent.depth<6&&!otherCategory(name,type)){int priority=(cat>0?cat*100:0)+((flags&1)!=0?30:0)+parent.depth*4;childrenNodes.add(new Node(id,name,parent.depth+1,priority));}continue;}
       boolean murglar=AUTHORITY.equals(tree.getAuthority());boolean audio=murglar||mime.startsWith("audio/")||!field(c,"duration").isEmpty()||name.matches(".*"+AUDIO_SUFFIX)||mime.equals("application/octet-stream");if(!audio)continue;files++;
       if(title.isEmpty())title=parts[1];if(artist.isEmpty())artist=parts[0];if(title.isEmpty())continue;if(artist.isEmpty()){unknown++;continue;}
       if(type==0){int year=integer(c,"year");if(year!=java.util.Calendar.getInstance().get(java.util.Calendar.YEAR))continue;if(album.isEmpty())album=title;if(unique.add("album:"+albumKey(artist,album)))putItem(out,tree,c,id,artist,album,album,date,true);}
       else if(unique.add(creditKey(artist,title)))putItem(out,tree,c,id,artist,title,album,date,false);
     }}catch(Exception e){if(parent.depth==0||signal.isCanceled())throw e;errors++;android.util.Log.d("TsunaMurglar","Child directory unavailable",e);}
     // If the current level contains an explicit recommendations/new-releases section, do not browse siblings.
     int best=0;for(Node n:childrenNodes)best=Math.max(best,category(n.label,type));for(Node n:childrenNodes)if((best==0||category(n.label,type)==best)&&pending.size()<100)pending.add(n);
   }
   if(type==0){ArrayList<JSONObject> sorted=new ArrayList<>();for(int i=0;i<out.length();i++)sorted.add(out.optJSONObject(i));sorted.sort((x,y)->y.optString("date").compareTo(x.optString("date")));out=new JSONArray();for(JSONObject item:sorted)out.put(item);}String sample=android.text.TextUtils.join(" / ",samples);return new Scan(out,folders,rows,files,unknown,dirs,errors,!pending.isEmpty()&&(folders>=32||rows>=900||out.length()>=120),sample);
 }
 static String creditKey(String artist,String title){String[] names=artist.split(";");return TsunaCatalog.songKey(names[0],title);}
 static String albumKey(String artist,String album){return WaveSelection.artistKey(artist.split(";")[0])+"|"+TsunaCatalog.normalize(album);}
 static boolean remote(Track t){return t!=null&&AUTHORITY.equals(t.uri.getAuthority());}
 static Track track(JSONObject x){Uri uri=Uri.parse(x.optString("uri"));long id=-2L-(uri.toString().hashCode()&0xffffffffL);return new Track(id,x.optLong("duration"),0,x.optString("trackTitle",x.optString("title")),x.optString("artist").replace(";",", "),x.optString("album"),uri,"Murglar",x.optInt("year"),x.optInt("track"),0,x.optString("fileName"),x.optString("genre"),x.optString("mime"));}
 static void putItem(JSONArray out,Uri tree,Cursor c,String id,String artist,String title,String album,String date,boolean folder)throws JSONException{int flags=0;try{flags=Integer.parseInt(field(c,DocumentsContract.Document.COLUMN_FLAGS));}catch(Exception ignored){}out.put(new JSONObject().put("artist",artist).put("title",title).put("album",album).put("date",date).put("uri",DocumentsContract.buildDocumentUriUsingTree(tree,id).toString()).put("thumbnail",(flags&DocumentsContract.Document.FLAG_SUPPORTS_THUMBNAIL)!=0).put("folder",folder).put("trackTitle",field(c,"title").isEmpty()?splitCredit(cleanName(field(c,"_display_name")))[1]:field(c,"title")).put("duration",field(c,"duration")).put("year",integer(c,"year")).put("track",integer(c,"track")).put("fileName",field(c,"_display_name")).put("mime",field(c,"mime_type")).put("genre",field(c,"genre")));}

 static boolean matchesArtist(String credits,String artist){for(String name:credits.split(";"))if(WaveSelection.sameArtist(name.trim(),artist))return true;return false;}
 static ArrayList<String> artistSources(MainActivity h){LinkedHashSet<String> all=new LinkedHashSet<>(sources(h,2));all.addAll(sources(h,0));all.addAll(sources(h,1));return new ArrayList<>(all);}
 static JSONArray cachedArtist(MainActivity h,String artist){JSONArray out=new JSONArray();Set<String> seen=new HashSet<>();for(int type=0;type<2;type++){try{JSONArray a=new JSONArray(prefs(h).getString("cache:"+KEYS[type],"[]"));for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x==null||!matchesArtist(x.optString("artist"),artist)||x.optInt("year")!=Calendar.getInstance().get(Calendar.YEAR))continue;String album=x.optString("album");if(album.isEmpty())album=x.optString("title");if(seen.add(TsunaCatalog.normalize(album))){JSONObject copy=new JSONObject(x.toString());copy.put("title",album);out.put(copy);}}}catch(Exception ignored){}}return out;}
 static final class ArtistNode{final String id;final int depth;ArtistNode(String i,int d){id=i;depth=d;}}
 static JSONArray searchArtist(MainActivity h,String artist,List<String> sources,CancellationSignal signal)throws Exception{
   JSONArray out=new JSONArray();Set<String> seen=new HashSet<>();JSONArray cached=cachedArtist(h,artist);for(int i=0;i<cached.length();i++){JSONObject x=cached.optJSONObject(i);if(x!=null&&seen.add(TsunaCatalog.normalize(x.optString("title"))))out.put(x);}
   int searches=0,errors=0,foundRows=0;Set<String> roots=new HashSet<>();
   // Search accepts service root IDs, not arbitrary playlist or recommendation IDs.
   ArrayList<String> rootGrants=sources(h,2);if(rootGrants.isEmpty())rootGrants=new ArrayList<>(sources);
   for(String raw:rootGrants){signal.throwIfCanceled();Uri tree=Uri.parse(raw);String root=DocumentsContract.getTreeDocumentId(tree);if(!roots.add(root))continue;
     LinkedHashSet<String> terms=new LinkedHashSet<>();terms.add(artist);String latin=WaveSelection.artistKey(artist);if(!latin.equalsIgnoreCase(artist))terms.add(latin);
     for(String term:terms){signal.throwIfCanceled();ArrayDeque<ArtistNode> todo=new ArrayDeque<>();Set<String> visited=new HashSet<>();int folders=0;int scanned=0;
       try{Uri search=DocumentsContract.buildSearchDocumentsUri(tree.getAuthority(),root,term);try(Cursor c=metadataCursor(h,search,signal)){if(c==null){errors++;continue;}searches++;foundRows+=readArtistRows(out,seen,todo,tree,c,artist,0,signal);}}
       catch(Exception e){signal.throwIfCanceled();errors++;continue;}
       while(!todo.isEmpty()&&folders<18&&out.length()<48){signal.throwIfCanceled();ArtistNode n=todo.removeFirst();if(!visited.add(n.id))continue;folders++;try(Cursor c=metadataCursor(h,DocumentsContract.buildChildDocumentsUriUsingTree(tree,n.id),signal)){if(c!=null)scanned+=readArtistRows(out,seen,todo,tree,c,artist,n.depth,signal);}catch(Exception e){signal.throwIfCanceled();errors++;}if(scanned>700)break;}foundRows+=scanned;
     }
   }
   h.getSharedPreferences("murglar-feed",0).edit().putString("artist-diagnostic:"+WaveSelection.artistKey(artist),"Поисков: "+searches+" · записей: "+foundRows+" · ошибок: "+errors).apply();
   return out;
 }
 static int readArtistRows(JSONArray out,Set<String> seen,ArrayDeque<ArtistNode> todo,Uri tree,Cursor c,String artist,int depth,CancellationSignal signal)throws JSONException{
   int scanned=0;while(scanned<180&&out.length()<48&&c.moveToNext()){scanned++;signal.throwIfCanceled();String id=field(c,"document_id"),mime=field(c,"mime_type"),credit=field(c,"artist"),title=field(c,"title"),album=field(c,"album"),name=field(c,"_display_name");if(id.isEmpty())continue;
     if(DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){if(depth<3&&todo.size()<40)todo.add(new ArtistNode(id,depth+1));continue;}
     if(credit.isEmpty())credit=splitCredit(cleanName(name))[0];if(!matchesArtist(credit,artist))continue;
     int year=integer(c,"year");if(year!=Calendar.getInstance().get(Calendar.YEAR))continue;
     if(album.isEmpty())album=title;if(album.isEmpty())album=splitCredit(cleanName(name))[1];if(album.isEmpty()||!seen.add(TsunaCatalog.normalize(album)))continue;
     putItem(out,tree,c,id,credit,album,album,Integer.toString(year),true);
   }return scanned;
 }
 static final android.util.LruCache<String,JSONArray> ARTIST_RESULTS=new android.util.LruCache<>(32);
 static void artistShelf(MainActivity h,LinearLayout target,String artist,Runnable close){
   ArrayList<String> sources=artistSources(h);h.add(target,h.text("Новинки · Murglar",19,h.fg));if(sources.isEmpty()){h.add(target,h.button("Подключить музыкальные сервисы",()->settings(h)));return;}String key=WaveSelection.artistKey(artist)+"|"+new JSONArray(sources);TextView info=h.text("Новые релизы текущего года",12,h.muted);h.add(target,info);LinearLayout rows=h.vertical();h.add(target,rows);
   final CancellationSignal[] active={null};final java.util.function.Consumer<JSONArray> render=items->{rows.removeAllViews();int count=0;for(int i=0;i<items.length()&&count<12;i++){JSONObject x=items.optJSONObject(i);if(x==null)continue;LinearLayout row=h.horizontal();row.setGravity(Gravity.CENTER_VERTICAL);ImageView art=new ImageView(h);art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setBackground(h.shape(h.panel,10));art.setClipToOutline(true);String uri=x.optString("uri");Bitmap hit=ART.get(uri);if(hit!=null)art.setImageBitmap(hit);else if(x.optBoolean("thumbnail")&&TsunaCatalog.enabled(h))COVERS.execute(()->{try{Bitmap b=h.getContentResolver().loadThumbnail(Uri.parse(uri),new Size(120,120),null);ART.put(uri,b);h.runOnUiThread(()->{if(!h.destroyed&&art.isAttachedToWindow())art.setImageBitmap(b);});}catch(Exception ignored){}});row.addView(art,new LinearLayout.LayoutParams(h.dp(50),h.dp(50)));h.gap(row,10);LinearLayout words=h.vertical();h.add(words,h.text(x.optString("title"),15,h.fg));h.add(words,h.text(x.optString("artist").replace(";",", ")+" · "+x.optString("date"),12,h.muted));h.weighted(row,words);row.addView(h.glyph("play",h.accent,22,()->{if(!TsunaCatalog.enabled(h)||h.service==null)return;close.run();h.playFromList(Collections.singletonList(track(x)),0,false);}),new LinearLayout.LayoutParams(h.dp(42),h.dp(44)));h.add(rows,row);h.gap(rows,7);count++;}info.setText(count>0?"Murglar · "+count+" релизов":"Нет подтверждённых новинок текущего года. "+prefs(h).getString("artist-diagnostic:"+WaveSelection.artistKey(artist),"")+"\nДля поиска подключи корень сервиса.");};
   Runnable refresh=()->{if(active[0]!=null||!TsunaCatalog.enabled(h))return;CancellationSignal signal=new CancellationSignal();active[0]=signal;info.setText("Проверяем подключённые сервисы…");ARTIST_IO.execute(()->{try{JSONArray result=searchArtist(h,artist,sources,signal);if(signal.isCanceled())return;ARTIST_RESULTS.put(key,result);h.runOnUiThread(()->{if(active[0]!=signal||!target.isAttachedToWindow()||h.destroyed)return;active[0]=null;render.accept(result);});}catch(Exception e){h.runOnUiThread(()->{if(active[0]==signal){active[0]=null;info.setText("Не удалось проверить Murglar");}});}});};
   h.add(target,h.button("Проверить Murglar",refresh));h.add(target,h.button("Источники поиска",()->settings(h)));target.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){}public void onViewDetachedFromWindow(View v){if(active[0]!=null)active[0].cancel();active[0]=null;}});JSONArray cached=ARTIST_RESULTS.get(key);render.accept(cached==null?cachedArtist(h,artist):cached);if(cached==null)target.post(refresh);
 }
 final MainActivity h;final LinearLayout root;final LinearLayout[] shelves=new LinearLayout[2];final LinearLayout[] fallback;final CancellationSignal[] active=new CancellationSignal[2];final String[] loadedSource={"",""};final long[] requested={0,0};final int[] renderedLibrarySize={-1,-1};final JSONArray[] data={new JSONArray(),new JSONArray()};final TextView[] status=new TextView[2];boolean attached;
 MurglarFeed(MainActivity h,LinearLayout parent,LinearLayout releases,LinearLayout recommendations){this.h=h;fallback=new LinearLayout[]{releases,recommendations};root=h.vertical();h.add(root,h.settingsLink("search","Источники музыки","Murglar · новинки и рекомендации",()->settings(h)));for(int i=0;i<2;i++){shelves[i]=h.vertical();h.add(root,shelves[i]);}parent.addView(root,0);root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){attached=true;refresh(false);}public void onViewDetachedFromWindow(View v){attached=false;stopSample(true);for(int i=0;i<2;i++){if(active[i]!=null)active[i].cancel();active[i]=null;requested[i]=0;}}});if(root.isAttachedToWindow()){attached=true;refresh(false);}}
 void refresh(boolean force){if(!attached||h.destroyed)return;for(int i=0;i<2;i++){final int type=i;String raw=source(h,i);boolean sourceChanged=!raw.equals(loadedSource[i]);if(sourceChanged){loadedSource[i]=raw;requested[i]=0;if(active[i]!=null)active[i].cancel();active[i]=null;try{data[i]=prefs(h).getInt("schema:"+KEYS[i],0)==5?new JSONArray(prefs(h).getString("cache:"+KEYS[i],"[]")):new JSONArray();}catch(Exception ignored){data[i]=new JSONArray();}}if(raw.equals("[]")){shelves[i].removeAllViews();fallback[i].setVisibility(View.VISIBLE);continue;}if(sourceChanged||renderedLibrarySize[i]!=h.tracks.size()||status[i]==null){renderedLibrarySize[i]=h.tracks.size();render(i);}if(!TsunaCatalog.enabled(h)||active[i]!=null)continue;long now=System.currentTimeMillis();if(!force&&(now-requested[i]<60000||now-prefs(h).getLong("time:"+KEYS[i],0)<3600000&&prefs(h).getInt("schema:"+KEYS[i],0)==5))continue;requested[i]=now;CancellationSignal signal=new CancellationSignal();active[i]=signal;status[i].setText("Murglar · обновляем метаданные…");IO.execute(()->{try{ArrayList<JSONArray> batches=new ArrayList<>();StringBuilder diagnostic=new StringBuilder();JSONArray src=new JSONArray(raw);int successes=0;for(int j=0;j<src.length();j++){signal.throwIfCanceled();try{Scan scan=query(h,src.getString(j),type,signal,force);batches.add(scan.items);successes++;diagnostic.append("Источник ").append(j+1).append(": ").append(scan.summary()).append("\n");}catch(Exception e){signal.throwIfCanceled();diagnostic.append("Источник ").append(j+1).append(": недоступен\n");}}if(successes==0)throw new IllegalStateException("Нет доступных источников");JSONArray found=new JSONArray();Set<String> seen=new HashSet<>();for(int k=0;k<120&&found.length()<240;k++)for(JSONArray batch:batches){JSONObject item=batch.optJSONObject(k);if(item!=null&&seen.add(creditKey(item.optString("artist"),item.optString("title"))))found.put(item);}final String report=diagnostic.toString();h.runOnUiThread(()->{if(!attached||h.destroyed||active[type]!=signal||!raw.equals(source(h,type)))return;active[type]=null;data[type]=found;prefs(h).edit().putString("cache:"+KEYS[type],found.toString()).putLong("time:"+KEYS[type],System.currentTimeMillis()).putInt("schema:"+KEYS[type],5).putString("diagnostic:"+KEYS[type],report).apply();render(type);});}catch(Exception e){h.runOnUiThread(()->{if(!attached||active[type]!=signal)return;active[type]=null;status[type].setText("Murglar недоступен · сохранённые данные или iTunes");});}});}}

 void artwork(ImageView art,JSONObject x,int size){String key=x.optString("uri");art.setTag(key);art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setBackground(h.shape(h.panel,10));art.setClipToOutline(true);Bitmap hit=ART.get(key);if(hit!=null){art.setImageBitmap(hit);return;}art.setImageDrawable(new PlayerIcon("album",h.muted,h.dp(24),0));if(!x.optBoolean("thumbnail")||!TsunaCatalog.enabled(h))return;COVERS.execute(()->{try{Bitmap b=h.getContentResolver().loadThumbnail(Uri.parse(key),new Size(size,size),null);ART.put(key,b);h.runOnUiThread(()->{if(attached&&art.isAttachedToWindow()&&key.equals(art.getTag()))art.setImageBitmap(b);});}catch(Exception ignored){}});}
 private volatile android.media.MediaPlayer sample;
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
 private void stopSample(boolean resume){
   timer.removeCallbacks(timeout);
   android.media.MediaPlayer old=sample;
   sample=null;
   activeUri=null;
   if(old!=null)java.util.concurrent.ForkJoinPool.commonPool().execute(()->{synchronized(old){old.release();}});
   if(resume&&paused!=null){
     PlayerService previous=paused;
     paused=null;
     if(h.service==previous&&previous.current()!=null&&previous.current().id==pausedId&&!previous.playWhenReady&&!h.destroyed)previous.resume();
   }
 }
 private void openSource(JSONObject x){
   stopSample(false);
   paused=null;
   Uri uri=track(x).uri;
   if(AUTHORITY.equals(uri.getAuthority())){
     try{
       android.content.pm.ProviderInfo provider=h.getPackageManager().resolveContentProvider(AUTHORITY,0);
       if(provider!=null){
         Intent view=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"audio/*").setPackage(provider.packageName);
         h.startActivity(view);
         return;
       }
     }catch(RuntimeException ignored){}
   }
   String query=x.optString("artist")+" "+x.optString("trackTitle",x.optString("title"));
   searchSource(h,query);
 }
 static void searchSource(MainActivity h,String query){
   TsunaDiscovery.copy(h,query);
   try{
     Intent search=new Intent(Intent.ACTION_SEARCH).setPackage("com.badmanners.murglar").putExtra(android.app.SearchManager.QUERY,query);
     h.startActivity(search);
   }catch(RuntimeException noSearch){
     Intent app=h.getPackageManager().getLaunchIntentForPackage("com.badmanners.murglar");
     if(app!=null){try{h.startActivity(app);}catch(RuntimeException ignored){}}
     else Toast.makeText(h,"Скопировано для поиска в Murglar",Toast.LENGTH_SHORT).show();
   }
 }
 void play(JSONObject x,List<JSONObject> visible,int type){
   if(!attached||h.service==null||!TsunaCatalog.enabled(h))return;
   Uri uri=track(x).uri;
   if(uri.equals(activeUri)){stopSample(true);return;}
   stopSample(false);
   activeUri=uri;
   android.media.MediaPlayer p=new android.media.MediaPlayer();
   sample=p;
   p.setOnErrorListener((mp,what,extra)->{
     if(sample==mp){stopSample(true);actions(x,type,visible);}
     return true;
   });
   p.setOnCompletionListener(mp->{if(mp==sample)stopSample(true);});
   p.setOnPreparedListener(mp->{
     if(mp!=sample)return;
     if(!attached||h.service==null||h.destroyed||!TsunaCatalog.enabled(h)){stopSample(true);return;}
     if(h.service.isPlaying()&&h.service.current()!=null){
       paused=h.service;
       pausedId=paused.current().id;
       paused.pause();
     }
     timer.removeCallbacks(timeout);
     mp.start();
     timer.postDelayed(timeout,30000);
   });
   timer.postDelayed(timeout,15000);
   java.util.concurrent.ForkJoinPool.commonPool().execute(()->{
     try{
       try(android.content.res.AssetFileDescriptor fd=h.getContentResolver().openAssetFileDescriptor(uri,"r")){
         if(fd==null)throw new java.io.IOException();
         synchronized(p){if(sample!=p)return;p.setDataSource(fd);}
       }
       timer.post(()->{if(sample==p)try{p.prepareAsync();}catch(RuntimeException e){stopSample(true);actions(x,type,visible);}});
     }catch(Exception e){timer.post(()->{if(sample==p){stopSample(true);actions(x,type,visible);}});}
   });
 }
 void actions(JSONObject x,int type,List<JSONObject> visible){String artist=x.optString("artist"),title=x.optString("title");h.actionSheet(title,artist.replace(";",", "),new String[]{"Фрагмент · до 30 с","Открыть в Murglar","Копировать артист — название","Не рекомендовать"},new String[]{"play","search","edit","close"},i->{if(i==0)play(x,visible,type);else if(i==1)openSource(x);else if(i==2)TsunaDiscovery.copy(h,artist.replace(";",", ")+" — "+title);else{Set<String> hidden=new HashSet<>(TsunaCatalog.prefs(h).getStringSet("remoteHidden",Collections.emptySet()));hidden.add(creditKey(artist,title));TsunaCatalog.prefs(h).edit().putStringSet("remoteHidden",hidden).apply();render(type);}});}
 void render(int type){
   LinearLayout shelf=shelves[type];shelf.removeAllViews();LinearLayout bar=h.horizontal();h.weighted(bar,h.text(TITLES[type],22,h.fg));bar.addView(h.glyph("repeat",h.accent,20,()->refresh(true)),new LinearLayout.LayoutParams(h.dp(40),h.dp(44)));h.add(shelf,bar);status[type]=h.text("Murglar · выбранный раздел",12,h.muted);h.add(shelf,status[type]);status[type].setOnLongClickListener(v->{new MuseDialogs.Builder(h).setTitle("Диагностика Murglar").setMessage(prefs(h).getString("diagnostic:"+KEYS[type],"Ещё нет данных")).setPositiveButton("Закрыть",null).show();return true;});
   Set<String> owned=new HashSet<>(),ownedAlbums=new HashSet<>(),seen=new HashSet<>();for(Track t:h.tracks){owned.add(creditKey(t.artist,t.title));ownedAlbums.add(albumKey(t.artist,t.album));}
   Set<String> hidden=TsunaCatalog.prefs(h).getStringSet("remoteHidden",Collections.emptySet());ArrayList<JSONObject> visible=new ArrayList<>();Map<String,Integer> artistCount=new HashMap<>();
   for(int pass=0;pass<2&&visible.size()<16;pass++)for(int i=0;i<data[type].length()&&visible.size()<16;i++){JSONObject x=data[type].optJSONObject(i);if(x==null)continue;String artist=x.optString("artist"),title=x.optString("title"),key=creditKey(artist,title),main=WaveSelection.artistKey(artist.split(";")[0]);if(type==0&&x.optInt("year")!=Calendar.getInstance().get(Calendar.YEAR)||seen.contains(key)||owned.contains(key)||hidden.contains(key)||type==0&&ownedAlbums.contains(albumKey(artist,title))||artistCount.getOrDefault(main,0)>=(pass==0?1:2))continue;boolean duplicate=false;for(String credit:artist.split(";"))if(owned.contains(TsunaCatalog.songKey(credit,title))||type==0&&ownedAlbums.contains(albumKey(credit,title))){duplicate=true;break;}if(duplicate)continue;seen.add(key);artistCount.merge(main,1,Integer::sum);visible.add(x);}
   if(visible.isEmpty()){shelf.removeAllViews();shelf.setVisibility(View.VISIBLE);TextView note=h.text(type==0?"Murglar · нет подходящих новых релизов, показываем iTunes":"Murglar · нет подходящих рекомендаций, показываем iTunes",12,h.muted);status[type]=note;note.setOnClickListener(v->settings(h));h.add(shelf,note);fallback[type].setVisibility(View.VISIBLE);return;}shelf.setVisibility(View.VISIBLE);fallback[type].setVisibility(View.GONE);status[type].setText(type==0?"Murglar · релизы текущего года":"Murglar · музыка вне медиатеки");h.gap(shelf,8);
   if(type==0){HorizontalScrollView sc=new HorizontalScrollView(h);sc.setHorizontalScrollBarEnabled(false);LinearLayout strip=h.horizontal();sc.addView(strip);int size=Math.max(112,Math.min(164,(h.getResources().getConfiguration().screenWidthDp-56)/2));for(JSONObject x:visible){LinearLayout cell=h.vertical();ImageView art=new ImageView(h);artwork(art,x,300);cell.addView(art,new LinearLayout.LayoutParams(h.dp(size),h.dp(size)));h.gap(cell,6);TextView title=h.text(x.optString("title"),15,h.fg);title.setMaxLines(2);h.add(cell,title);TextView artist=h.text(x.optString("artist").replace(";",", "),12,h.muted);artist.setMaxLines(2);h.add(cell,artist);LinearLayout controls=h.horizontal();h.weighted(controls,h.text(x.optString("date"),11,h.muted));controls.addView(h.glyph("play",h.accent,20,()->play(x,visible,type)),new LinearLayout.LayoutParams(h.dp(36),h.dp(40)));controls.addView(h.glyph("more",h.muted,18,()->actions(x,type,visible)),new LinearLayout.LayoutParams(h.dp(32),h.dp(40)));h.add(cell,controls);cell.setOnClickListener(v->actions(x,type,visible));strip.addView(cell,new LinearLayout.LayoutParams(h.dp(size),-2));h.gap(strip,12);}h.add(shelf,sc);}
   else for(JSONObject x:visible){LinearLayout row=h.horizontal();row.setGravity(Gravity.CENTER_VERTICAL);ImageView art=new ImageView(h);artwork(art,x,120);row.addView(art,new LinearLayout.LayoutParams(h.dp(54),h.dp(54)));h.gap(row,10);LinearLayout words=h.vertical();TextView title=h.text(x.optString("title"),16,h.fg);title.setMaxLines(2);h.add(words,title);TextView artist=h.text(x.optString("artist").replace(";",", "),13,h.muted);artist.setMaxLines(1);h.add(words,artist);h.weighted(row,words);row.addView(h.glyph("play",h.accent,23,()->play(x,visible,type)),new LinearLayout.LayoutParams(h.dp(40),h.dp(46)));row.addView(h.glyph("more",h.muted,18,()->actions(x,type,visible)),new LinearLayout.LayoutParams(h.dp(34),h.dp(46)));row.setOnClickListener(v->play(x,visible,type));h.add(shelf,row);h.gap(shelf,8);}
   h.gap(shelf,18);
 }
}
