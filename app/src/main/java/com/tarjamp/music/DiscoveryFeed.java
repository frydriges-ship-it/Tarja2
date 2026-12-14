package com.tarjamp.music;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;

/** A local discovery feed: honest recommendations using catalog and listening history. */
final class DiscoveryFeed {
 static final java.util.concurrent.ExecutorService RANK=java.util.concurrent.Executors.newSingleThreadExecutor();
 final MainActivity host; int rankGeneration; LinearLayout content,localContent; ScrollView scroll; OnlineDiscovery online; long stamp=Long.MIN_VALUE,activeTrack=Long.MIN_VALUE;final long rotation;long lastFeatured;Random random;
 final int[] colors={0xff594996,0xff265d89,0xffa15158,0xff22756c,0xff91603c,0xff534a77};
 DiscoveryFeed(MainActivity host){this.host=host;rotation=System.nanoTime();lastFeatured=host.prefs.getLong("discoveryLastFeatured",Long.MIN_VALUE);random=new Random(rotation);}
 int dp(float v){return host.dp(v);}
 TextView words(String s,int size,int color){TextView t=host.text(s,size,color);t.setMaxLines(2);t.setEllipsize(TextUtils.TruncateAt.END);return t;}
 void add(LinearLayout p,View v){host.add(p,v);}
 void gap(LinearLayout p,int n){host.gap(p,n);}
 void mount(LinearLayout parent){
   LinearLayout header=host.horizontal();header.setGravity(Gravity.CENTER_VERTICAL);TextView title=words("Что послушать",28,host.fg);title.setTypeface(FontCatalog.medium(host.fontStyle));host.weighted(header,title);
   header.addView(host.glyph("search",host.fg,23,host::globalSearch),new LinearLayout.LayoutParams(dp(42),dp(46)));header.addView(host.glyph("refresh",host.fg,21,()->{stamp=Long.MIN_VALUE;refreshIfChanged();if(online!=null)online.refresh(true);}),new LinearLayout.LayoutParams(dp(38),dp(46)));add(parent,header);
   LinearLayout tabs=host.horizontal();
   tabs.setGravity(Gravity.CENTER_VERTICAL);
   add(parent,tabs);
   scroll=new ScrollView(host);
   scroll.setVerticalScrollBarEnabled(false);
   scroll.setClipToPadding(false);
   LinearLayout page=host.vertical();
   page.setPadding(dp(2),dp(10),dp(2),dp(20)+host.dockOverlapPx());
   scroll.addView(page);
   parent.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
   content=localContent=host.vertical();
   add(page,content);
   online=new OnlineDiscovery(host);
   online.mount(page);
   online.root.setVisibility(View.GONE);
   String[] names={"Для тебя","Онлайн","Murglar"};
   TextView[] buttons=new TextView[3];
   int[] active={0},positions=new int[2];
   for(int i=0;i<3;i++){
       final int index=i;
       TextView button=host.button(names[i],()->{
           if(index==2){online.stop(true);ServiceLibrary.show(host);return;}
           if(active[0]==index){scroll.smoothScrollTo(0,0);return;}
           positions[active[0]]=scroll.getScrollY();
           active[0]=index;
           if(index==0)online.stop(true);
           content.setVisibility(index==0?View.VISIBLE:View.GONE);
           online.root.setVisibility(index==1?View.VISIBLE:View.GONE);
           for(int j=0;j<2;j++)style(buttons[j],j==index);
           scroll.post(()->scroll.scrollTo(0,positions[index]));
           if(host.motion){
               View incoming=index==0?content:online.root;
               NativeMotion.cancelView(incoming);
               incoming.setTranslationX(dp(24)*(index==0?-1:1));
               incoming.setAlpha(.45f);
               NativeMotion.transform(incoming,0,0,1f,1f,230,null);
           }
       });
       buttons[i]=button;style(button,i==0);
       if(i>0)gap(tabs,6);host.weighted(tabs,button);
   }
   refreshIfChanged();
 }
 void style(TextView t,boolean selected){
   t.setTextSize(13);t.setSingleLine(true);t.setMinimumHeight(dp(42));t.setPadding(dp(4),0,dp(4),0);
   t.setTextColor(selected?host.readable(host.accent):host.fg);
   t.setBackground(host.shape(selected?host.accent:host.panel,18));
   t.setSelected(selected);
 }
 long signature(){long s=host.tracks.size()*31L+host.favorites.hashCode();if(!host.tracks.isEmpty())s=s*31+host.tracks.get(host.tracks.size()-1).id;return s;}
 void playbackChanged(Track t){if(online!=null)online.localPlayback(t);long id=t==null?-1:t.id;if(activeTrack==Long.MIN_VALUE){activeTrack=id;return;}if(activeTrack==id)return;activeTrack=id;refreshIfChanged();}
 void refreshIfChanged(){if(content==null)return;long next=signature();if(next==stamp)return;stamp=next;if(online!=null&&online.attached)online.refresh(false);int y=scroll.getScrollY();content.removeAllViews();render();scroll.post(()->scroll.scrollTo(0,y));}
 void section(String heading,String sub){TextView t=words(heading,24,host.fg);t.setTypeface(FontCatalog.medium(host.fontStyle));add(content,t);if(!sub.isEmpty())add(content,words(sub,12,host.muted));gap(content,12);}
 LinearLayout rail(){HorizontalScrollView h=new HorizontalScrollView(host);h.setHorizontalScrollBarEnabled(false);h.setClipToPadding(false);h.setFillViewport(false);LinearLayout row=host.horizontal();row.setGravity(Gravity.TOP);h.addView(row,new FrameLayout.LayoutParams(-2,-2));add(content,h);return row;}
 GradientDrawable gradient(int a,int b,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(radius));return d;}
 ImageView art(Track track,int radius){ImageView image=new ImageView(host);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setBackground(host.shape(host.panel,radius));image.setClipToOutline(true);host.loadThumb(image,track);return image;}
 void click(View v,Runnable r){v.setOnClickListener(x->r.run());host.press(v);}
 void play(List<Track> queue,int index){if(host.service==null||queue.isEmpty())return;host.startService(new Intent(host,PlayerService.class));host.service.setQueue(new ArrayList<>(queue),Math.max(0,Math.min(index,queue.size()-1)),false);host.refresh();}
 void shortcut(LinearLayout row,String title,String sub,Track track,Runnable run){LinearLayout item=host.horizontal();item.setGravity(Gravity.CENTER_VERTICAL);ImageView image=art(track,10);item.addView(image,new LinearLayout.LayoutParams(dp(52),dp(52)));gap(item,8);LinearLayout labels=host.vertical();TextView name=words(title,15,host.fg);name.setTypeface(FontCatalog.medium(host.fontStyle));add(labels,name);add(labels,words(sub,11,host.muted));host.weighted(item,labels);row.addView(item,new LinearLayout.LayoutParams(0,dp(66),1));click(item,run);}
 void banner(LinearLayout row,String sub,String title,int index,Runnable run){int tint=host.designInt("tsunamiCarouselStyle",0)==1?0xff434750:colors[Math.floorMod(index,colors.length)];int width=Math.max(180,Math.round((host.getResources().getConfiguration().screenWidthDp-32)*Math.min(.96f,.32f+host.designInt("tsunamiCarouselSpacing",59)/100f)));int height=host.designInt("tsunamiCarouselHeight",100);
   FrameLayout card=new FrameLayout(host);card.setBackground(gradient(tint,host.blend(tint,0xff171625,.38f),18));card.setClipToOutline(true);
   card.addView(new WaveArt(host,tint),new FrameLayout.LayoutParams(-1,-1));LinearLayout labels=host.vertical();labels.setGravity(Gravity.CENTER);labels.setPadding(dp(12),dp(5),dp(12),dp(5));
   if(host.designFlag("tsunamiCarouselHint",true)){TextView hint=words(sub,13,0xffe6dff3);hint.setGravity(Gravity.CENTER);add(labels,hint);}TextView name=words("▶  "+title,Math.max(13,Math.round(22*host.designInt("tsunamiCarouselScale",100)/100f)),Color.WHITE);name.setGravity(Gravity.CENTER);name.setTypeface(FontCatalog.medium(host.fontStyle));add(labels,name);card.addView(labels,new FrameLayout.LayoutParams(-1,-1));row.addView(card,new LinearLayout.LayoutParams(dp(width),dp(height)));gap(row,10);click(card,run);
 }
 void wave(String source,String mood,String tempo,int decade,String genre,String region,int order){host.openRecommendationWave(source,mood,tempo,decade,genre,region,order);}
 List<Track> album(Track sample){ArrayList<Track> result=new ArrayList<>();String key=AlbumArtKey.group(sample.artist,sample.album);for(Track t:host.tracks)if(AlbumArtKey.group(t.artist,t.album).equals(key))result.add(t);result.sort(Comparator.comparingInt(t->t.trackNumber));return result;}
 ArrayList<Track> uniqueAlbums(List<Track> from,int limit){HashSet<String> seen=new HashSet<>();ArrayList<Track> out=new ArrayList<>();for(Track t:from){if(seen.add(AlbumArtKey.group(t.artist,t.album)))out.add(t);if(out.size()>=limit)break;}return out;}
 void albumRail(List<Track> choices){LinearLayout row=rail();int side=Math.max(116,Math.min(184,(host.getResources().getConfiguration().screenWidthDp-48)/2));for(Track t:uniqueAlbums(choices,10)){LinearLayout cell=host.vertical();cell.addView(art(t,11),new LinearLayout.LayoutParams(-1,dp(side)));gap(cell,7);TextView name=words(t.album.isEmpty()?t.title:t.album,16,host.fg);name.setTypeface(FontCatalog.medium(host.fontStyle));add(cell,name);add(cell,words(t.artist,13,host.muted));row.addView(cell,new LinearLayout.LayoutParams(dp(side),-2));gap(row,12);click(cell,()->play(album(t),0));cell.setOnLongClickListener(v->{host.openArtist(t.artist,"discover");return true;});}}
 void feature(Track t,String heading,String note){section(heading,note);FrameLayout hero=new FrameLayout(host);hero.setBackground(host.shape(host.panel,18));hero.setClipToOutline(true);ImageView large=art(t,18);hero.addView(large,new FrameLayout.LayoutParams(-1,-1));String key="artist:"+t.artist;host.coverWorker.execute(()->{Bitmap photo=host.customBitmap(key);if(photo!=null&&!photo.isRecycled())host.runOnUiThread(()->{if(large.isAttachedToWindow()&&!host.destroyed){large.setTag(key);large.setImageBitmap(photo);}});});
   View shade=new View(host);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x08000000,0x30000000,0xdf000000}));hero.addView(shade,new FrameLayout.LayoutParams(-1,-1));
   LinearLayout bottom=host.horizontal();bottom.setGravity(Gravity.BOTTOM);bottom.setPadding(dp(12),dp(12),dp(12),dp(12));ImageView small=art(t,8);bottom.addView(small,new LinearLayout.LayoutParams(dp(68),dp(68)));gap(bottom,10);LinearLayout labels=host.vertical();TextView artist=words(t.artist,21,Color.WHITE);artist.setTypeface(FontCatalog.medium(host.fontStyle));add(labels,artist);add(labels,words(t.album.isEmpty()?t.title:t.album,13,0xffe6e2eb));host.weighted(bottom,labels);TextView p=words("▶",23,Color.BLACK);p.setGravity(Gravity.CENTER);p.setBackground(host.shape(Color.WHITE,24));bottom.addView(p,new LinearLayout.LayoutParams(dp(48),dp(48)));p.setContentDescription("Слушать "+t.title);click(p,()->{List<Track> queue=album(t);play(queue,Math.max(0,queue.indexOf(t)));});hero.addView(bottom,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));content.addView(hero,new LinearLayout.LayoutParams(-1,dp(238)));click(hero,()->host.openArtist(t.artist,"discover"));gap(content,26);
 }
 void render(){
   if(host.tracks.isEmpty()){add(content,words("Добавь музыку — здесь появятся персональные рекомендации из твоей коллекции.",16,host.muted));gap(content,12);add(content,host.button("Выбрать музыкальную папку",host::chooseRoot));return;}
   SharedPreferences history=host.historyPrefs();ArrayList<Track> all=new ArrayList<>(host.tracks),liked=new ArrayList<>(),recent=new ArrayList<>();HashMap<String,Integer> scores=new HashMap<>();
   for(Track t:all){boolean favorite=host.favorites.contains(Long.toString(t.id));int n=history.getInt("count:"+t.id,0)+(favorite?3:0);if(favorite)liked.add(t);if(history.getLong("last:"+t.id,0)>0)recent.add(t);if(n>0)scores.put(t.artist,scores.getOrDefault(t.artist,0)+n);}
   recent.sort((a,b)->Long.compare(history.getLong("last:"+b.id,0),history.getLong("last:"+a.id,0)));
   LinearLayout shortcuts=host.horizontal();shortcut(shortcuts,"Мне нравится",liked.size()+" треков",liked.isEmpty()?null:liked.get(0),()->host.openCategory("Избранное"));gap(shortcuts,10);shortcut(shortcuts,"История",recent.isEmpty()?"Пока пусто":recent.get(0).artist,recent.isEmpty()?null:recent.get(0),()->{host.statsTab=0;host.go("stats");});add(content,shortcuts);gap(content,20);
   final long current=host.service==null||host.service.current()==null?-1:host.service.current().id;
   final Map<String,?> historySnapshot=history.getAll(),features=host.mixPrefs().getAll(),excluded=host.getSharedPreferences("mix-excluded",0).getAll();
   final Set<String> likedSnapshot=new HashSet<>(host.favorites);final int token=++rankGeneration;final long seed=rotation+activeTrack;
   TextView loading=words("Подбираем музыку…",13,host.muted);add(content,loading);
   RANK.execute(()->{
     ArrayList<Track> shuffled=new ArrayList<>(all);Collections.shuffle(shuffled,new Random(seed));
     ArrayList<Track> candidates=TsunaIntelligence.rank(shuffled,all,likedSnapshot,historySnapshot,features,seed);
     ArrayList<Track> eligible=new ArrayList<>();for(Track t:candidates)if(t.id!=current&&!Boolean.TRUE.equals(excluded.get(WaveSelection.key(t))))eligible.add(t);
     if(eligible.isEmpty())eligible.addAll(candidates);
     host.runOnUiThread(()->{if(host.destroyed||host.discoveryFeed!=this||!host.page.equals("discover")||token!=rankGeneration)return;content.removeView(loading);renderRanked(all,shuffled,eligible,scores);});
   });
 }
 void renderRanked(ArrayList<Track> all,ArrayList<Track> shuffled,ArrayList<Track> eligible,HashMap<String,Integer> scores){
   SharedPreferences prefs=host.getSharedPreferences("tsuna-discovery",0);
   ArrayList<String> exposure=new ArrayList<>();
   try{org.json.JSONArray stored=new org.json.JSONArray(prefs.getString("localAlbumExposure","[]"));for(int i=0;i<stored.length();i++){String k=stored.optString(i);if(!k.isEmpty()&&!exposure.contains(k))exposure.add(k);}}catch(Exception ignored){}
   if(exposure.isEmpty()){Set<String> legacy=prefs.getStringSet("localExposure",Collections.emptySet());for(Track t:all)if(legacy.contains(""+t.id)){String k=AlbumArtKey.group(t.artist,t.album);if(!exposure.contains(k))exposure.add(k);}}
   Map<String,Integer> recency=new HashMap<>();for(int i=0;i<exposure.size();i++)recency.put(exposure.get(i),i);
   eligible.sort(Comparator.comparingInt(t->recency.getOrDefault(AlbumArtKey.group(t.artist,t.album),-1)));
   ArrayList<Track> personal=TsunaIntelligence.discovery(eligible,Collections.emptySet(),12);if(personal.isEmpty())return;
   Track featured=personal.get(0);lastFeatured=featured.id;
   for(Track t:personal){String k=AlbumArtKey.group(t.artist,t.album);exposure.remove(k);exposure.add(k);}
   while(exposure.size()>Math.min(8000,Math.max(300,all.size())))exposure.remove(0);
   prefs.edit().putString("localAlbumExposure",new org.json.JSONArray(exposure).toString()).remove("localExposure").apply();
   feature(featured,"Для тебя",scores.isEmpty()?"Находки из твоей коллекции":"Локальная подборка по истории прослушивания");
   if(personal.size()>1){section("Послушай из коллекции","Разные исполнители · локальная музыка");albumRail(personal.subList(1,personal.size()));gap(content,22);}
   if(host.designFlag("tsunamiMoods",true)){section("Под настроение","ЦУНАМИ");LinearLayout r=rail();String[] moods={"Энергичная","Спокойная","Позитивная","Меланхоличная"};for(int i=0;i<moods.length;i++){final String mood=moods[i];banner(r,"ЦУНАМИ по настроению",mood,i,()->wave("Вся коллекция",mood,"",0,"","",0));}gap(content,26);}
   ArrayList<Track> added=new ArrayList<>();for(Track t:all)if(t.addedAt>0)added.add(t);added.sort((a,b)->Long.compare(b.addedAt,a.addedAt));HashSet<String> personalAlbums=new HashSet<>();for(Track x:personal)personalAlbums.add(AlbumArtKey.group(x.artist,x.album));added.removeIf(t->personalAlbums.contains(AlbumArtKey.group(t.artist,t.album)));if(!added.isEmpty()){section("Недавно добавлено","Новые записи в твоей коллекции");albumRail(added);gap(content,26);}
   ArrayList<Track> related=new ArrayList<>();if(!featured.genre.trim().isEmpty()){for(Track t:shuffled)if(!t.artist.equals(featured.artist)&&t.genre.equalsIgnoreCase(featured.genre))related.add(t);}related.removeIf(t->personalAlbums.contains(AlbumArtKey.group(t.artist,t.album)));if(!related.isEmpty()){section("В стиле "+featured.artist,"По совпадению жанра в тегах");albumRail(related);gap(content,26);}
   if(host.designFlag("tsunamiSources",true)){section("Больше открытий","Персональные потоки");LinearLayout r=rail();String[] labels={"Забытая музыка","Любимые артисты","Вся коллекция","Избранное","Недавно слушал"};for(int i=0;i<labels.length;i++){String source=labels[i];banner(r,"ЦУНАМИ · подборка",source,i+2,()->wave(source,"","",0,"","",0));}gap(content,26);}
   if(host.designFlag("tsunamiGenres",true)){section("По жанрам","");LinearLayout r=rail();String[] genres=WaveSelection.GENRES;for(int i=0;i<genres.length;i++){String genre=genres[i];banner(r,"ЦУНАМИ по жанру",genre,i,()->wave("Вся коллекция","","",0,genre,"",0));}gap(content,26);}
   if(host.designFlag("tsunamiYears",true)){section("Музыка по десятилетиям","");LinearLayout r=rail();for(int y=1960;y<=2020;y+=10){final int year=y;banner(r,"ЦУНАМИ · десятилетие",year+"-е",(year-1960)/10,()->wave("Вся коллекция","","",year,"","",0));}gap(content,26);}
   if(host.designFlag("tsunamiTempos",true)){section("В твоём темпе","На основе анализа аудио");LinearLayout r=rail();String[] tempos={"Медленный темп","Средний темп","Быстрый темп"};for(int i=0;i<tempos.length;i++){String tempo=tempos[i];banner(r,"ЦУНАМИ по темпу",tempo,i+1,()->wave("Вся коллекция","",tempo,0,"","",0));}gap(content,26);}
   if(host.designFlag("tsunamiOrder",true)){section("Как слушать","");LinearLayout r=rail();String[] names={"Случайный микс","Давно не слушал","Чаще всего","Чередовать артистов"};for(int i=0;i<names.length;i++){final int order=i;banner(r,"Порядок воспроизведения",names[i],i,()->wave("Вся коллекция","","",0,"","",order));}gap(content,12);}
 }
 static final class WaveArt extends View { final Paint p=new Paint(3);final Path path=new Path();final int tint;WaveArt(MainActivity h,int tint){super(h);this.tint=tint;} @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();for(int i=0;i<3;i++){float y=h*(.20f+i*.29f);path.reset();path.moveTo(-w*.1f,y);path.cubicTo(w*.25f,y+h*.54f,w*.50f,y-h*.48f,w*1.1f,y+h*.18f);path.lineTo(w*1.1f,h*1.3f);path.lineTo(-w*.1f,h*1.3f);path.close();p.setShader(new LinearGradient(0,y-h*.3f,w*.8f,y+h*.35f,new int[]{0x05ffffff,0x32ffffff,0x08ffffff},null,Shader.TileMode.CLAMP));c.drawPath(path,p);}p.setShader(null);}}
}
