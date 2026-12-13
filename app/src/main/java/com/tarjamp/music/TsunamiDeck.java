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
   scroll=new ScrollView(host){@Override protected void onMeasure(int ws,int hs){int height=View.MeasureSpec.getSize(hs);if(height>0&&first.getLayoutParams()!=null)first.getLayoutParams().height=Math.max(dp(180),height);super.onMeasure(ws,hs);}};
   scroll.setOnTouchListener((v,e)->{if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&scrollMotion!=null){scrollMotion.cancel();scrollMotion=null;revealPending=false;}return false;});scroll.setOnScrollChangeListener((v,x,y,ox,oy)->{float f=Math.max(0,Math.min(1,y/(float)Math.max(1,first.getHeight())));hero.back.setAlpha(1-f*f*(3-2*f));});scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(true);scroll.setBackgroundColor(Color.TRANSPARENT);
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
 void scrollSection(boolean showLibrary){if(scroll==null)return;if(scrollMotion!=null){scrollMotion.cancel();scrollMotion=null;}revealPending=showLibrary;scroll.post(()->{if(!scroll.isAttachedToWindow()){revealPending=false;return;}int from=scroll.getScrollY(),to=showLibrary?library.getTop():0;if(!host.motionFor("screenMotion")||Math.abs(to-from)<2){scroll.scrollTo(0,to);revealPending=false;return;}scrollMotion=NativeMotion.tweenFloat(from,to,host.motionTime(1.15f,340,600),p->scroll.scrollTo(0,Math.round(p)),()->{scrollMotion=null;revealPending=false;});});}
 void scaleWheel(){if(wheel==null||wheel.getWidth()<=0)return;float center=wheel.getScrollX()+wheel.getWidth()*.5f;float range=Math.max(1,dp(recentSize+12)*2);for(int i=0;i<wheelRow.getChildCount();i++){View v=wheelRow.getChildAt(i);float f=Math.max(0,1-Math.abs(center-(v.getLeft()+v.getRight())*.5f)/range);float scale=.78f+.22f*f;v.setScaleX(scale);v.setScaleY(scale);v.setAlpha(.60f+.40f*f);}}
 void refresh(){if(wheelRow==null)return;Track current=host.service==null?null:host.service.current();long id=current==null?-1:current.id;long next=host.tracks.size()*31L+(host.tracks.isEmpty()?0:host.tracks.get(host.tracks.size()-1).id);if(id==lastTrack&&next==stamp)return;lastTrack=id;stamp=next;
   SharedPreferences history=host.historyPrefs();ArrayList<Track> recent=new ArrayList<>();for(Track t:host.tracks)if(history.getLong("last:"+t.id,0)>0)recent.add(t);recent.sort((a,b)->Long.compare(history.getLong("last:"+b.id,0),history.getLong("last:"+a.id,0)));boolean fallback=recent.isEmpty();if(fallback){recent.addAll(host.tracks);recent.sort((a,b)->Long.compare(b.addedAt,a.addedAt));}if(current!=null){recent.removeIf(t->t.id==id);recent.add(0,current);}
   ArrayList<Track> picks=new ArrayList<>();HashSet<Long> seen=new HashSet<>();for(Track t:recent){if(seen.add(t.id))picks.add(t);if(picks.size()>=24)break;}recentHeading.setText(fallback?"Последние добавленные":"Недавние треки");wheelRow.removeAllViews();if(picks.isEmpty()){TextView empty=host.text("Здесь появятся обложки треков",12,0xffa5a4b4);wheelRow.addView(empty,new LinearLayout.LayoutParams(-2,-1));return;}
   int side=dp(recentSize),margin=dp(5);for(int i=0;i<picks.size();i++){Track t=picks.get(i);final int index=i;ImageView image=new ImageView(host);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setBackground(host.shape(0xff292936,12));image.setClipToOutline(true);image.setContentDescription(t.title+" · "+t.artist);host.loadThumb(image,t);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(side,side);lp.leftMargin=margin;lp.rightMargin=margin;wheelRow.addView(image,lp);image.setOnClickListener(v->{if(host.service==null)return;host.startService(new Intent(host,PlayerService.class));host.service.setQueue(new ArrayList<>(picks),index,false);host.refresh();});image.setOnLongClickListener(v->{host.trackMenu(t);return true;});}
   wheel.post(()->{if(wheel.getWidth()<=0)return;int pad=Math.max(0,(wheel.getWidth()-side)/2-margin);wheelRow.setPadding(pad,0,pad,0);wheel.post(()->{wheel.scrollTo(0,0);scaleWheel();});});
 }
 void header(String s){TextView t=host.text(s,25,host.fg);t.setTypeface(FontCatalog.medium(host.fontStyle));host.add(library,t);host.gap(library,12);}
 void row(String name,String icon,Runnable run){LinearLayout item=host.horizontal();item.setGravity(Gravity.CENTER_VERTICAL);item.setPadding(dp(4),dp(5),dp(4),dp(5));TextView ico=host.glyph(icon,host.accent,23,()->{});ico.setClickable(false);ico.setFocusable(false);item.addView(ico,new LinearLayout.LayoutParams(dp(40),dp(42)));host.gap(item,10);TextView label=host.text(name,17,host.fg);host.weighted(item,label);TextView count=host.text("",11,host.muted);count.setTag("collection-count:"+name);item.addView(count);TextView arrow=host.glyph("forward",host.muted,17,()->{});arrow.setClickable(false);arrow.setFocusable(false);item.addView(arrow,new LinearLayout.LayoutParams(dp(32),dp(42)));item.setOnClickListener(v->run.run());host.press(item);host.add(library,item);}
 void buildLibrary(){header("Медиатека");String[] names={"Треки","Папки","Артисты","Альбомы","Плейлисты","Избранное"},icons={"music","folder","artist","album","queue","heart"};for(int i=0;i<names.length;i++){String name=names[i];row(name,icons[i],()->host.openCategory(name));}host.gap(library,18);header("Прослушивания");row("Частое","repeat",()->{host.statsTab=1;host.go("stats");});row("История","player",()->{host.statsTab=0;host.go("stats");});row("Статистика","info",()->{host.statsTab=2;host.go("stats");});host.gap(library,18);header("Музыкальная коллекция");row("Музыкальные папки","folder",host::chooseRoot);row("Обновить медиатеку","refresh",host::requestLibrary);host.gap(library,12);host.add(library,host.button("↑  Вернуться к ЦУНАМИ",this::openWave));host.updateCollectionCounts();}
}
