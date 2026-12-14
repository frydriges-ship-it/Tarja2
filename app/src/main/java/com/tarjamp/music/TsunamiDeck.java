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
 final MainActivity host; final MainActivity.TsunamiHero hero; ScrollView scroll;LinearLayout column,first,library,wheelRow;HorizontalScrollView wheel;TextView recentHeading;long lastTrack=Long.MIN_VALUE,stamp=Long.MIN_VALUE;int recentSize;boolean revealPending;NativeMotion.Handle scrollMotion;
 TsunamiDeck(MainActivity h,MainActivity.TsunamiHero scene){host=h;hero=scene;}
 int dp(float v){return host.dp(v);}
 void mount(LinearLayout parent,boolean reveal){
   column=host.vertical();first=host.vertical();first.setBackgroundColor(Color.TRANSPARENT);library=host.vertical();library.setPadding(dp(16),host.libraryTopInset()+dp(12),dp(16),dp(24)+host.dockOverlapPx());library.setBackgroundColor(Color.TRANSPARENT);
   scroll=new ScrollView(host){
     @Override public boolean dispatchTouchEvent(MotionEvent e){
       if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&scrollMotion!=null){scrollMotion.cancel();scrollMotion=null;revealPending=false;}
       return super.dispatchTouchEvent(e);
     }
     @Override protected void onMeasure(int ws,int hs){int height=View.MeasureSpec.getSize(hs);
       int inset=Math.max(dp(26),host.libraryTopInset())+dp(12);
       if(library.getPaddingTop()!=inset)library.setPadding(dp(16),inset,dp(16),dp(24)+host.dockOverlapPx());
       if(height>0&&first.getLayoutParams()!=null)first.getLayoutParams().height=Math.max(dp(180),height);if(height>0&&library.getMinimumHeight()!=height)library.setMinimumHeight(height);super.onMeasure(ws,hs);}};
   scroll.setOnScrollChangeListener((v,x,y,ox,oy)->{float f=Math.max(0,Math.min(1,y/(float)Math.max(1,first.getHeight())));hero.back.setAlpha(1-f*f*(3-2*f));});scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(true);scroll.setBackgroundColor(Color.TRANSPARENT);
   first.addView(hero,new LinearLayout.LayoutParams(-1,0,1));recentSize=host.designInt("tsunamiRecentSize",62);
   if(host.designFlag("tsunamiRecentWheel",true)){
     recentHeading=host.text("Недавние треки",14,Color.WHITE);recentHeading.setPadding(dp(16),0,dp(16),dp(4));recentHeading.setTypeface(FontCatalog.medium(host.fontStyle));host.add(first,recentHeading);
     wheel=new HorizontalScrollView(host);wheel.setHorizontalScrollBarEnabled(false);wheel.setClipToPadding(false);wheel.setFillViewport(false);wheel.setOverScrollMode(View.OVER_SCROLL_NEVER);wheelRow=host.horizontal();wheelRow.setGravity(Gravity.CENTER_VERTICAL);wheel.addView(wheelRow,new FrameLayout.LayoutParams(-2,-1));first.addView(wheel,new LinearLayout.LayoutParams(-1,dp(recentSize+10)));
     wheel.setOnScrollChangeListener((view,x,y,oldX,oldY)->scaleWheel());
   }
   TextView down=host.text("Медиатека  ↓",13,0xffd7d4e0);down.setGravity(Gravity.CENTER);down.setContentDescription("Открыть медиатеку ниже");down.setOnClickListener(v->openLibrary());first.addView(down,new LinearLayout.LayoutParams(-1,dp(30)));
   column.addView(first,new LinearLayout.LayoutParams(-1,dp(480)));host.add(column,library);scroll.addView(column,new FrameLayout.LayoutParams(-1,-2));parent.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
   buildLibrary();refresh();revealPending=reveal;if(reveal)scroll.post(()->{scroll.scrollTo(0,library.getTop());revealPending=false;});
 }
 boolean inLibrary(){return revealPending||scroll!=null&&first.getHeight()>0&&scroll.getScrollY()>first.getHeight()/2;}
 void openLibrary(){scrollSection(true);}
 void openWave(){scrollSection(false);}
 void scrollSection(boolean showLibrary){if(scroll==null)return;if(scrollMotion!=null){scrollMotion.cancel();scrollMotion=null;}revealPending=showLibrary;scroll.post(()->{if(!scroll.isAttachedToWindow()){revealPending=false;return;}int from=scroll.getScrollY(),to=showLibrary?library.getTop():0;if(!host.motionFor("screenMotion")||Math.abs(to-from)<2){scroll.scrollTo(0,to);revealPending=false;return;}scrollMotion=NativeMotion.tweenFloat(from,to,host.motionTime(.78f,220,330),p->scroll.scrollTo(0,Math.round(p)),()->{scrollMotion=null;revealPending=false;});});}
 void scaleWheel(){if(wheel==null||wheel.getWidth()<=0)return;float center=wheel.getScrollX()+wheel.getWidth()*.5f;float range=Math.max(1,dp(recentSize+12)*2);for(int i=0;i<wheelRow.getChildCount();i++){View v=wheelRow.getChildAt(i);float f=Math.max(0,1-Math.abs(center-(v.getLeft()+v.getRight())*.5f)/range);float scale=.78f+.22f*f;v.setScaleX(scale);v.setScaleY(scale);v.setAlpha(.60f+.40f*f);}}
 LinearLayout fresh;long latestStamp=Long.MIN_VALUE;
 int generation;
 java.util.concurrent.Future<?> pending;
 void count(String name,int n){
   TextView label=library.findViewWithTag("collection-count:"+name);
   if(label!=null)label.setText(String.valueOf(n));
 }
 void refresh(){
   count("Плейлисты",host.playlists.size());count("Избранное",host.favorites.size());
   Track current=host.service==null?null:host.service.current();long id=current==null?-1:current.id;long next=host.tracks.size()*31L+(host.tracks.isEmpty()?0:host.tracks.get(host.tracks.size()-1).id);if(id==lastTrack&&next==stamp)return;lastTrack=id;stamp=next;
   int request=++generation;
   if(pending!=null)pending.cancel(true);
   ArrayList<Track> snapshot=new ArrayList<>(host.tracks);
   SharedPreferences history=host.historyPrefs();
   boolean wheelEnabled=wheelRow!=null;
   count("Треки",snapshot.size());
   pending=host.worker.submit(()->{
     Map<String,?> times=wheelEnabled?history.getAll():Collections.emptyMap();
     HashSet<String> artists=new HashSet<>(),albums=new HashSet<>(),folders=new HashSet<>();
     PriorityQueue<Track> added=new PriorityQueue<>(Comparator.comparingLong(t->t.addedAt));
     Map<Long,Long> played=new HashMap<>();
     PriorityQueue<Track> recent=new PriorityQueue<>(Comparator.comparingLong(t->played.get(t.id)));
     for(Track t:snapshot){
       if(Thread.currentThread().isInterrupted())return;
       artists.add(WaveSelection.artistKey(t.artist));albums.add(AlbumArtKey.group(t.artist,t.album));folders.add(t.folder);
       added.offer(t);if(added.size()>24)added.poll();
       if(!wheelEnabled)continue;
       Object time=times.get("last:"+t.id);
       if(time instanceof Long&&(Long)time>0){
         played.put(t.id,(Long)time);recent.offer(t);if(recent.size()>24)recent.poll();
       }
     }
     ArrayList<Track> newest=new ArrayList<>(added);
     newest.sort((l,r)->Long.compare(r.addedAt,l.addedAt));
     boolean fallback=recent.isEmpty();
     PriorityQueue<Track> source=fallback?added:recent;
     ArrayList<Track> picks=new ArrayList<>();
     while(!source.isEmpty()){Track t=source.poll();if(t.id!=id)picks.add(0,t);}
     if(current!=null)picks.add(0,current);
     if(picks.size()>24)picks.remove(24);
     library.post(()->{
       if(host.destroyed||host.mixDeck!=this||generation!=request)return;
       count("Артисты",artists.size());count("Альбомы",albums.size());count("Папки",folders.size());
       if(latestStamp!=next){latestStamp=next;bindFresh(newest);}
       if(wheelEnabled)bindPicks(picks,fallback);
     });
   });
 }
 void bindPicks(ArrayList<Track> picks,boolean fallback){
   recentHeading.setText(fallback?"Последние добавленные":"Недавние треки");wheelRow.removeAllViews();if(picks.isEmpty()){TextView empty=host.text("Здесь появятся обложки треков",12,0xffa5a4b4);wheelRow.addView(empty,new LinearLayout.LayoutParams(-2,-1));return;}
   int side=dp(recentSize),margin=dp(5);for(int i=0;i<picks.size();i++){Track t=picks.get(i);final int index=i;ImageView image=new ImageView(host);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setBackground(host.shape(0xff292936,12));image.setClipToOutline(true);image.setContentDescription(t.title+" · "+t.artist);host.loadThumb(image,t);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(side,side);lp.leftMargin=margin;lp.rightMargin=margin;wheelRow.addView(image,lp);image.setOnClickListener(v->{if(host.service==null)return;host.startService(new Intent(host,PlayerService.class));host.service.setQueue(new ArrayList<>(picks),index,false);host.refresh();});image.setOnLongClickListener(v->{host.trackMenu(t);return true;});}
   wheel.post(()->{if(wheel.getWidth()<=0)return;int pad=Math.max(0,(wheel.getWidth()-side)/2-margin);wheelRow.setPadding(pad,0,pad,0);wheel.post(()->{wheel.scrollTo(0,0);scaleWheel();});});
 }
 void bindFresh(ArrayList<Track> tracks){
   fresh.removeAllViews();
   if(tracks.isEmpty())return;
   TextView heading=host.text("Недавно добавлено",20,host.fg);
   heading.setTypeface(FontCatalog.medium(host.fontStyle));host.add(fresh,heading);host.gap(fresh,12);
   RecordShelf shelf=new RecordShelf(host,fresh,false);
   for(int i=0;i<Math.min(10,tracks.size());i++){
     int pos=i;Track t=tracks.get(i);
     ImageView art=new ImageView(host);art.setScaleType(ImageView.ScaleType.CENTER_CROP);host.loadThumb(art,t);
     Runnable start=()->{if(host.service==null)return;host.startService(new Intent(host,PlayerService.class));host.service.setQueue(new ArrayList<>(tracks),pos,false);host.refresh();};
     shelf.add(art,t.title,t.artist,"","",start,null);
     View cell=shelf.line.getChildAt(shelf.line.getChildCount()-1);
     cell.setOnLongClickListener(v->{host.trackMenu(t);return true;});
   }
   host.gap(fresh,22);
 }
 void buildLibrary(){
   LinearLayout top=host.horizontal();top.setGravity(Gravity.CENTER_VERTICAL);
   TextView title=host.text("Медиатека",27,host.fg);
   title.setTypeface(FontCatalog.medium(host.fontStyle));host.weighted(top,title);
   TextView search=host.glyph("search",host.fg,23,host::globalSearch);
   search.setContentDescription("Поиск по медиатеке");top.addView(search,dp(48),dp(48));
   host.add(library,top);host.gap(library,12);
   String[] names={"Треки","Папки","Артисты","Альбомы","Плейлисты","Избранное"};
   String[] icons={"music","folder","artist","album","queue","heart"};
   LinearLayout groups=host.vertical();
   groups.setBackground(host.shape(host.blend(host.panel,host.accent,.055f),24));
   groups.setPadding(dp(4),dp(8),dp(4),dp(8));host.add(library,groups);
   LinearLayout row=null;
   for(int i=0;i<names.length;i++){
     if(i%3==0){row=host.horizontal();host.add(groups,row);}
     String name=names[i];
     LinearLayout tile=host.vertical();tile.setGravity(Gravity.CENTER_HORIZONTAL);
     tile.setPadding(dp(2),dp(8),dp(2),dp(8));
     TextView icon=host.glyph(icons[i],host.accent,24,()->{});icon.setClickable(false);icon.setFocusable(false);
     tile.addView(icon,dp(40),dp(34));
     TextView label=host.text(name,14,host.fg);label.setGravity(Gravity.CENTER);
     label.setTypeface(FontCatalog.medium(host.fontStyle));host.add(tile,label);
     TextView count=host.text("",11,host.muted);count.setGravity(Gravity.CENTER);count.setTag("collection-count:"+name);
     count.setMinLines(1);host.add(tile,count);
     tile.setOnClickListener(v->host.openCategory(name));host.press(tile);host.weighted(row,tile);
   }
   host.gap(library,22);fresh=host.vertical();host.add(library,fresh);
   LinearLayout stats=host.horizontal();stats.setBackground(host.shape(host.panel,18));
   String[] labels={"История","Частое","Статистика"};
   for(int i=0;i<3;i++){
     int tab=i;TextView link=host.text(labels[i],13,host.fg);link.setGravity(Gravity.CENTER);
     link.setOnClickListener(v->{host.statsTab=tab;host.go("stats");});host.press(link);
     stats.addView(link,new LinearLayout.LayoutParams(0,dp(50),1));
   }
   host.add(library,stats);host.gap(library,14);
   shortcut("Музыкальные папки","folder",host::chooseRoot);
   shortcut("Обновить медиатеку","refresh",host::requestLibrary);
   host.gap(library,12);host.add(library,host.button("↑  Вернуться к ЦУНАМИ",this::openWave));
 }
 void shortcut(String name,String icon,Runnable action){
   LinearLayout line=host.horizontal();line.setGravity(Gravity.CENTER_VERTICAL);
   TextView mark=host.glyph(icon,host.muted,20,()->{});mark.setClickable(false);mark.setFocusable(false);
   line.addView(mark,dp(44),dp(48));host.weighted(line,host.text(name,15,host.fg));
   line.setOnClickListener(v->action.run());host.press(line);host.add(library,line);
 }
}
