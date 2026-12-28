package com.tarjamp.music;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import android.text.TextUtils;
import java.util.*;

/** One vertically scrolling Tsunami surface, with a cover wheel and the collection directly below. */
final class TsunamiDeck {
 final MainActivity host; final MainActivity.TsunamiHero hero; ScrollView scroll;LinearLayout column,first,library;EngineUi.QueueWheel composeWheel;LinearLayout queuePanel;View idlePanel;NativeMotion.Handle queueShow;Boolean waveVisible;TextView recentHeading;long lastTrack=Long.MIN_VALUE,stamp=Long.MIN_VALUE;int recentSize;boolean revealPending;NativeMotion.Handle scrollMotion;
 TsunamiDeck(MainActivity h,MainActivity.TsunamiHero scene){host=h;hero=scene;}
 int dp(float v){return host.dp(v);}
 void mount(LinearLayout parent,boolean reveal){
   column=host.vertical();first=host.vertical();first.setBackgroundColor(Color.TRANSPARENT);library=host.vertical();library.setPadding(dp(host.designInt("deInset_home",16)),host.libraryTopInset()+dp(12),dp(host.designInt("deInset_home",16)),dp(24)+host.dockOverlapPx());library.setBackgroundColor(Color.TRANSPARENT);
   scroll=new RevealScrollView(host,false){
     private boolean initialLibraryPosition=reveal;
     @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
       super.onLayout(changed,l,t,r,b);
       // Back previews can draw immediately after layout, before posted work runs.
       if(initialLibraryPosition && b>t && library.getTop()>0){
         scrollTo(0,library.getTop());
         hero.back.setAlpha(0f);hero.back.setVisibility(View.INVISIBLE);hero.orb.setVisibility(View.INVISIBLE);
         initialLibraryPosition=false;
         revealPending=false;
       }
     }
     @Override public boolean dispatchTouchEvent(MotionEvent e){
       if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&scrollMotion!=null){scrollMotion.cancel();scrollMotion=null;revealPending=false;}
       return super.dispatchTouchEvent(e);
     }
     @Override protected void onMeasure(int ws,int hs){int height=View.MeasureSpec.getSize(hs);
       int inset=Math.max(dp(26),host.libraryTopInset())+dp(12);
       if(library.getPaddingTop()!=inset)library.setPadding(dp(host.designInt("deInset_home",16)),inset,dp(host.designInt("deInset_home",16)),dp(24)+host.dockOverlapPx());
       if(height>0&&first.getLayoutParams()!=null)first.getLayoutParams().height=Math.max(dp(180),height);if(height>0&&library.getMinimumHeight()!=height)library.setMinimumHeight(height);super.onMeasure(ws,hs);}};
   scroll.setOnScrollChangeListener((v,x,y,ox,oy)->{float f=Math.max(0,Math.min(1,y/(float)Math.max(1,first.getHeight())));hero.back.setAlpha(1-f*f*(3-2*f));int visibility=f>=.995f?View.INVISIBLE:View.VISIBLE;if(hero.back.getVisibility()!=visibility)hero.back.setVisibility(visibility);if(hero.orb.getVisibility()!=visibility)hero.orb.setVisibility(visibility);if(light!=null&&f>.75f)light.invalidate();});scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(true);scroll.setBackgroundColor(Color.TRANSPARENT);
   first.addView(hero,new LinearLayout.LayoutParams(-1,0,1));recentSize=host.designInt("tsunamiRecentSize",62);
   TextView down=host.text("Медиатека  ↓",13,0xffd7d4e0);down.setGravity(Gravity.CENTER);down.setContentDescription("Открыть медиатеку ниже");down.setOnClickListener(v->openLibrary());host.press(down);first.addView(down,new LinearLayout.LayoutParams(-1,dp(38)));
   if(host.designFlag("tsunamiRecentWheel",true)){
     FrameLayout queueArea=new FrameLayout(host);first.addView(queueArea,new LinearLayout.LayoutParams(-1,dp(recentSize+44)));
     queuePanel=host.vertical();queuePanel.setClipChildren(true);queueArea.addView(queuePanel,new FrameLayout.LayoutParams(-1,-1));
     LinearLayout choices=host.horizontal();choices.setGravity(Gravity.CENTER);choices.setPadding(dp(12),0,dp(12),0);idlePanel=choices;
     for(String source:new String[]{"Вся коллекция","Избранное","Забытая музыка"}){
       TextView chip=host.text(source,11,Color.WHITE);chip.setGravity(Gravity.CENTER);chip.setMaxLines(2);chip.setPadding(dp(7),dp(8),dp(7),dp(8));chip.setBackground(host.shape(0x303E4657,16));
       chip.setOnClickListener(v->{host.changeWave(0,source);host.startMix();});host.press(chip);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(42),1);cp.setMargins(dp(4),0,dp(4),0);choices.addView(chip,cp);
     }
     queueArea.addView(choices,new FrameLayout.LayoutParams(-1,-1));recentHeading=host.text("Очередь",14,Color.WHITE);recentHeading.setPadding(dp(16),0,dp(16),dp(4));recentHeading.setTypeface(FontCatalog.medium(host.fontStyle));host.add(queuePanel,recentHeading);
     composeWheel=new EngineUi.QueueWheel(host,recentSize);
     queuePanel.addView(composeWheel.getView(),new LinearLayout.LayoutParams(-1,dp(recentSize+16)));

     queuePanel.setAlpha(0f);queuePanel.setVisibility(View.INVISIBLE);

   }

   column.addView(first,new LinearLayout.LayoutParams(-1,dp(480)));host.add(column,library);scroll.addView(column,new FrameLayout.LayoutParams(-1,-2));((RevealScrollView)scroll).setRevealContainer(library);parent.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
   buildLibrary();refresh();revealPending=reveal;
 }
 void waveState(boolean active){
   if(queuePanel==null||Boolean.valueOf(active).equals(waveVisible))return;waveVisible=active;if(queueShow!=null)queueShow.cancel();if(idlePanel!=null){NativeMotion.cancelView(idlePanel);idlePanel.setVisibility(View.VISIBLE);if(host.motion&&idlePanel.isAttachedToWindow())NativeMotion.transform(idlePanel,0,active?dp(12):0,active?0:1,1,440,()->{if(active)idlePanel.setVisibility(View.INVISIBLE);});else{idlePanel.setAlpha(active?0:1);idlePanel.setVisibility(active?View.INVISIBLE:View.VISIBLE);}}
   // Reserve geometry once so the GPU portal is not resized on every reveal frame.
   float from=queuePanel.getAlpha(),target=active?1f:0f;queuePanel.setVisibility(View.VISIBLE);
   if(!host.motion||!queuePanel.isAttachedToWindow()){queuePanel.setAlpha(target);queuePanel.setVisibility(active?View.VISIBLE:View.INVISIBLE);return;}
   queueShow=NativeMotion.tweenFloat(from,target,440,f->{queuePanel.setAlpha(f);queuePanel.setTranslationY(dp(10)*(1-f));},()->{queuePanel.setVisibility(active?View.VISIBLE:View.INVISIBLE);queuePanel.setTranslationY(0);queueShow=null;});
 }
 boolean inLibrary(){return revealPending||scroll!=null&&first.getHeight()>0&&scroll.getScrollY()>first.getHeight()/2;}
 void openLibrary(){scrollSection(true);}
 void openWave(){scrollSection(false);}
 void scrollSection(boolean showLibrary){
   if(scroll==null)return;if(scrollMotion!=null){scrollMotion.cancel();scrollMotion=null;}
   revealPending=showLibrary;
   android.util.Log.i("TarjaMotion","tsunamiSection target="+showLibrary+" first="+first.getHeight()+" offset="+scroll.getScrollY());
   scroll.post(()->{if(!scroll.isAttachedToWindow()){revealPending=false;return;}
     int to=showLibrary?library.getTop():0;
     if(!host.motionFor("screenMotion"))scroll.scrollTo(0,to);
     else scroll.smoothScrollTo(0,to);
     revealPending=false;
   });
 }


 CollectionMark light;CollectionStrip fresh;long latestStamp=Long.MIN_VALUE;
 int generation;
 java.util.concurrent.Future<?> pending;
 void count(String name,int n){
   TextView label=library.findViewWithTag("collection-count:"+name);
   if(label!=null)label.setText(name.equals("Треки")?host.trackCount(n):String.valueOf(n));
 }
 void refresh(){
   count("Плейлисты",host.playlists.size());count("Избранное",host.favorites.size());
   Track current=host.service==null?null:host.service.current();long id=current==null?-1:current.id;long next=host.tracks.size()*31L+(host.tracks.isEmpty()?0:host.tracks.get(host.tracks.size()-1).id);if(id!=lastTrack)fresh.highlight();if(composeWheel!=null)bindQueue(host.service,current);if(next==stamp){lastTrack=id;return;}lastTrack=id;stamp=next;
   boolean rebuildStrip=latestStamp!=next;
   int request=++generation;
   if(pending!=null)pending.cancel(true);
   ArrayList<Track> snapshot=new ArrayList<>(host.tracks);


   count("Треки",snapshot.size());
   pending=host.worker.submit(()->{

     HashSet<String> artists=new HashSet<>(),albums=new HashSet<>(),folders=new HashSet<>();



     for(Track t:snapshot){
       if(Thread.currentThread().isInterrupted())return;
       artists.add(WaveSelection.artistKey(t.artist));albums.add(AlbumArtKey.group(t.artist,t.album));folders.add(t.folder);






     }







     if(rebuildStrip)snapshot.sort(MainActivity.BY_ADDED.reversed());
     library.post(()->{
       if(host.destroyed||host.mixDeck!=this||generation!=request)return;
       count("Артисты",artists.size());count("Альбомы",albums.size());count("Папки",folders.size());
       if(rebuildStrip){latestStamp=next;fresh.submit(snapshot);}

     });
   });
 }
 int active=-1;
 PlayerService boundService;
 long revision=-1,epoch=-1;
 int position=-2,trailSize=-1;
 final ArrayList<Integer> displayedSlots=new ArrayList<>();
 Track trailHead,selectedTrack;
 boolean shuffled;
 void bindQueue(PlayerService service,Track now){
   int at=now==null?-1:service.index;
   if(boundService==service&&position==at&&selectedTrack==now&&(now==null||
       revision==service.queueRevision&&epoch==service.shuffleEpoch&&shuffled==service.shuffle&&
       trailSize==service.playedTrail.size()&&trailHead==service.playedTrail.peek()))return;
   boundService=service;position=at;selectedTrack=now;displayedSlots.clear();active=-1;
   if(now==null){recentHeading.setText("Очередь пуста");composeWheel.submit(Collections.emptyList(),-1);return;}
   revision=service.queueRevision;epoch=service.shuffleEpoch;shuffled=service.shuffle;
   trailSize=service.playedTrail.size();trailHead=service.playedTrail.peek();
   ArrayList<Integer> order=new ArrayList<>();
   if(shuffled){
     for(int j:service.shuffleBag){if(j>=0&&j!=at&&j<service.queue.size())order.add(j);if(order.size()==32)break;}
   }else for(int j=at+1;j<service.queue.size()&&order.size()<32;j++)order.add(j);
   Collections.reverse(order);active=order.size();order.add(at);
   if(trailSize>0){
     IdentityHashMap<Track,Integer> slots=new IdentityHashMap<>();
     for(int j=0;j<service.queue.size();j++)slots.put(service.queue.get(j),j);
     for(Track t:service.playedTrail){Integer j=slots.get(t);if(j!=null&&!order.contains(j))order.add(j);}
   }
   active=DeThemeModel.reverseQueue(order,active);displayedSlots.addAll(order);
   int next=service.upcomingIndex();
   recentHeading.setGravity(Gravity.CENTER);recentHeading.setSingleLine(true);recentHeading.setEllipsize(TextUtils.TruncateAt.END);
   recentHeading.setText((at+1)+" / "+service.queue.size()+(next>=0&&next<service.queue.size()?"   ·   Далее: "+service.queue.get(next).title:""));
   recentHeading.setContentDescription("Очередь. Слева история, справа следующие треки. "+recentHeading.getText());
   ArrayList<EngineUi.QueueItem> items=new ArrayList<>();
   for(int i=0;i<order.size();i++){
       int slot=order.get(i);Track t=service.queue.get(slot);boolean past=i<active;
       items.add(new EngineUi.QueueItem(slot,t,past,()->{
           if(host.service!=service||slot>=service.queue.size()||service.queue.get(slot)!=t)return;
           if(service.index==slot)service.toggle();else service.selectQueueEntry(slot);host.refresh();
       },()->host.trackMenu(t)));
   }
   composeWheel.submit(items,active);
 }
 TextView symbol(String icon,int size){
   TextView v=host.glyph(icon,host.fg,size,()->{});v.setClickable(false);v.setFocusable(false);
   return v;
 }
 void buildLibrary(){
   Map<String,List<View>> groups=new LinkedHashMap<>();int startIndex=0;
   FrameLayout banner=new FrameLayout(host);
   banner.setBackground(host.shape(0xff00ac41,20));banner.setClipToOutline(true);
   light=new CollectionMark(host);banner.addView(light,-1,-1);
   LinearLayout message=host.vertical();message.setGravity(Gravity.CENTER);
   message.setPadding(dp(6),dp(10),dp(6),dp(10));
   TextView intro=host.text("Моя волна по коллекции",14,Color.WHITE);
   intro.setGravity(Gravity.CENTER);host.add(message,intro);
   TextView start=host.text("▶  ЦУНАМИ",21,Color.WHITE);start.setGravity(Gravity.CENTER);
   start.setTypeface(FontCatalog.medium(host.fontStyle));host.add(message,start);
   banner.addView(message,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
   android.graphics.drawable.GradientDrawable edge=host.shape(Color.TRANSPARENT,20);
   edge.setStroke(dp(1),0x51ffffff);banner.setForeground(edge);
   banner.setMinimumHeight(dp(74));banner.setContentDescription("Запустить волну");
   banner.setOnClickListener(v->host.startMix());host.press(banner);host.add(library,banner);
   host.gap(library,20);startIndex=group(groups,"wave",startIndex);
   LinearLayout all=host.horizontal();all.setGravity(Gravity.CENTER_VERTICAL);
   all.addView(symbol("music",34),dp(68),dp(68));host.gap(all,12);
   LinearLayout words=host.vertical();LinearLayout title=host.horizontal();title.setGravity(Gravity.CENTER_VERTICAL);
   TextView name=host.text("Все треки",host.designInt("deTitle_home",23),host.fg);name.setTypeface(FontCatalog.medium(host.fontStyle));
   title.addView(name);
   TextView next=host.glyph("forward",host.fg,17,()->{});next.setClickable(false);next.setFocusable(false);
   title.addView(next,dp(30),dp(34));host.add(words,title);
   TextView total=host.text("",14,host.muted);total.setTag("collection-count:Треки");host.add(words,total);
   host.weighted(all,words);all.setOnClickListener(v->host.openCategory("Треки"));host.press(all);
   TextView search=host.glyph("search",host.fg,22,host::globalSearch);search.setContentDescription("Поиск по медиатеке");
   all.addView(search,dp(44),dp(48));host.add(library,all);host.gap(library,9);startIndex=group(groups,"tracks",startIndex);
   fresh=new CollectionStrip(host);host.add(library,fresh);host.gap(library,16);startIndex=group(groups,"recent",startIndex);
   String[] names={"Папки","Артисты","Альбомы","Плейлисты","Избранное"};
   for(int i=0;i<names.length;i++){
     String section=names[i];LinearLayout row=host.horizontal();row.setGravity(Gravity.CENTER_VERTICAL);
     row.setPadding(dp(5),dp(6),0,dp(6));row.addView(symbol(new String[]{"folder","artist","album","queue","heart"}[i],25),dp(46),dp(46));host.gap(row,16);
     TextView label=host.text(section,18,host.fg);label.setTypeface(FontCatalog.medium(host.fontStyle));host.weighted(row,label);
     TextView count=host.text("",14,host.muted);count.setTag("collection-count:"+section);row.addView(count);
     TextView arrow=host.glyph("forward",host.muted,16,()->{});arrow.setClickable(false);arrow.setFocusable(false);
     row.addView(arrow,dp(35),dp(42));row.setOnClickListener(v->host.openCategory(section));host.press(row);host.add(library,row);
   }
   host.gap(library,18);startIndex=group(groups,"categories",startIndex);
   LinearLayout stats=host.horizontal();stats.setBackground(host.shape(host.panel,18));
   String[] labels={"История","Частое","Статистика"};
   for(int i=0;i<3;i++){
     int tab=i;TextView link=host.text(labels[i],13,host.fg);link.setGravity(Gravity.CENTER);
     link.setOnClickListener(v->{host.statsTab=tab;host.go("stats");});host.press(link);
     stats.addView(link,new LinearLayout.LayoutParams(0,dp(50),1));
   }
   host.add(library,stats);host.gap(library,14);startIndex=group(groups,"stats",startIndex);
   shortcut("Музыкальные папки","folder",host::chooseRoot);
   shortcut("Обновить медиатеку","refresh",host::requestLibrary);
   host.gap(library,12);group(groups,"shortcuts",startIndex);View tail=host.button("↑  Вернуться к ЦУНАМИ",this::openWave);host.add(library,tail);DeHomeLayout.apply(host,library,groups,tail);
 }
 int group(Map<String,List<View>> groups,String id,int start){ArrayList<View> views=new ArrayList<>();int end=library.getChildCount();for(int i=start;i<end;i++)views.add(library.getChildAt(i));groups.put(id,views);return end;}
 void shortcut(String name,String icon,Runnable action){
   LinearLayout line=host.horizontal();line.setGravity(Gravity.CENTER_VERTICAL);
   TextView mark=host.glyph(icon,host.muted,20,()->{});mark.setClickable(false);mark.setFocusable(false);
   line.addView(mark,dp(44),dp(48));host.weighted(line,host.text(name,15,host.fg));
   line.setOnClickListener(v->action.run());host.press(line);host.add(library,line);
 }
}
