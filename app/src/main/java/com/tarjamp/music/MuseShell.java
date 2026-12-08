package com.tarjamp.music;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;

/** One app shell for the lifetime of the Activity. Pages move behind persistent transport chrome. */
final class MuseShell extends FrameLayout {
 final MainActivity h;
 final FrameLayout pages;
 final LinearLayout chrome;
 final ArrayList<TextView> navIcons=new ArrayList<>(),navLabels=new ArrayList<>();
 final String[] keys={"mix","home","search","menu"},labels={"Волна","Коллекция","Поиск","Настройки"};
 int signature=Integer.MIN_VALUE,occupied; boolean bound=false;TextView like;
 MuseShell(MainActivity host){
  super(host);h=host;setClipChildren(true);
  pages=new FrameLayout(host);pages.setClipChildren(true);addView(pages,new FrameLayout.LayoutParams(-1,-1));
  chrome=new LinearLayout(host);chrome.setOrientation(LinearLayout.VERTICAL);chrome.setGravity(Gravity.CENTER_VERTICAL);chrome.setClipChildren(true);
  FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);addView(chrome,lp);chrome.setVisibility(GONE);
 }
 int reservedBottom(){return chrome.getVisibility()==GONE?0:occupied;}
 void updateInsets(){chrome.setPadding(h.safeLeft+h.dp(12),h.dp(3),h.safeRight+h.dp(12),h.safeBottom+h.dp(3));requestLayout();}
 @Override protected void onMeasure(int ws,int hs){
  int w=MeasureSpec.getSize(ws),height=MeasureSpec.getSize(hs);
  if(chrome.getVisibility()!=GONE)chrome.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(height,MeasureSpec.AT_MOST));
  int next=chrome.getVisibility()==GONE?0:chrome.getMeasuredHeight();
  if(next!=occupied){occupied=next;h.applySafeInsets();}
  super.onMeasure(ws,hs);
 }
 void bind(){
  int next=Objects.hash(h.bg,h.panel,h.fg,h.muted,h.accent,h.fontStyle,h.uiDensity,h.miniSize,h.navHeight,h.dockRadius,h.dockStyle,h.navIconsOnly,h.skin.navIcon,h.skin.miniText,h.skin.listSub,h.skin.dockOpacity,h.designInt("iconPack",0),h.designInt("controlPack",7),h.designFlag("separateControlPack",true));
  if(!bound||next!=signature){signature=next;bound=true;create();}
  boolean player=h.page.equals("player"),editor=h.page.equals("editor")||h.page.equals("lyrics"),mix=h.page.equals("mix");
  boolean showNav=!editor&&(!player||h.designFlag("playerNav",false));
  boolean mini=!editor&&!player&&h.designFlag("miniVisible",true)&&(!mix||h.service!=null&&h.service.current()!=null);
  boolean seek=mini&&h.designFlag("miniSeekVisible",true);
  h.mini.setVisibility(mini?VISIBLE:GONE);h.miniProgress.setVisibility(seek?VISIBLE:GONE);h.navigation.setVisibility(showNav?VISIBLE:GONE);
  if(showNav||mini||seek){chrome.setVisibility(VISIBLE);}else{chrome.setVisibility(GONE);occupied=0;}
  chrome.setBackground(h.dockStyle==2?new ColorDrawable(Color.TRANSPARENT):h.dockStyle==1?h.skin.dock(mix,h.dockStyle,h.dockRadius):h.usesArtBackdrop()||mix?new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{(h.bg&0xFFFFFF)|0x18000000,(h.bg&0xFFFFFF)|((int)(h.skin.dockOpacity*2.15f)<<24)}):new ColorDrawable(h.bg));
  updateInsets();
  for(int i=0;i<keys.length;i++){String key=keys[i];boolean active=h.page.equals(key)||key.equals("home")&&(h.page.equals("library")||h.page.equals("stats"));int col=active?h.accent:mix?0xFFB4B5C4:h.muted;h.symbol(navIcons.get(i),key.equals("menu")?"editor":key.equals("home")?"player":key,col,h.skin.navIcon);navLabels.get(i).setTextColor(col);navIcons.get(i).setAlpha(active?1:.86f);navIcons.get(i).setSelected(active);}
  h.applySafeInsets();
 }
 void refreshTrack(Track t){if(like!=null)h.symbol(like,t!=null&&h.favorites.contains(Long.toString(t.id))?"heartFill":"heart",t!=null&&h.favorites.contains(Long.toString(t.id))?h.accent:h.fg,21);if(h.page.equals("mix")){boolean visible=t!=null&&h.designFlag("miniVisible",true);int state=visible?VISIBLE:GONE;if(h.mini.getVisibility()!=state){h.mini.setVisibility(state);h.miniProgress.setVisibility(visible&&h.designFlag("miniSeekVisible",true)?VISIBLE:GONE);requestLayout();}}}
 void create(){
  chrome.removeAllViews();navIcons.clear();navLabels.clear();
  h.mini=h.horizontal();h.mini.setGravity(Gravity.CENTER_VERTICAL);h.mini.setPadding(h.dp(8),h.dp(6),h.dp(4),h.dp(6));h.mini.setBackground(h.shape(h.panel,Math.max(10,h.dockRadius)));
  h.miniArt=new ImageView(h);h.miniArt.setScaleType(ImageView.ScaleType.CENTER_CROP);h.miniArt.setBackground(h.shape(h.panel,Math.max(4,h.dockRadius/2)));h.miniArt.setClipToOutline(true);h.miniArt.setContentDescription("Открыть плеер");h.miniArt.setOnClickListener(v->h.go("player"));h.mini.addView(h.miniArt,new LinearLayout.LayoutParams(h.dp(h.miniSize),h.dp(h.miniSize)));h.gap(h.mini,12);
  LinearLayout names=h.vertical();h.miniTitle=h.text("Нет трека",h.skin.miniText,h.fg);h.miniTitle.setTypeface(FontCatalog.medium(h.fontStyle));h.miniTitle.setSingleLine(true);h.miniTitle.setEllipsize(TextUtils.TruncateAt.END);h.add(names,h.miniTitle);h.gap(names,3);h.miniSubtitle=h.text("Выбрать музыку",h.skin.listSub,h.muted);h.miniSubtitle.setSingleLine(true);h.miniSubtitle.setEllipsize(TextUtils.TruncateAt.END);h.add(names,h.miniSubtitle);names.setOnClickListener(v->h.go("player"));h.miniGestureNames=names;h.attachMiniGesture(names);h.weighted(h.mini,names);
  like=h.glyph("heart",h.fg,21,h::toggleFavorite);like.setContentDescription("Избранное");h.mini.addView(like,new LinearLayout.LayoutParams(h.dp(38),h.dp(46)));h.miniPlay=h.glyph("play",h.fg,25,()->{if(h.service!=null&&h.service.current()!=null)h.service.toggle();else h.go("home");});h.mini.addView(h.miniPlay,new LinearLayout.LayoutParams(h.dp(44),h.dp(48)));h.add(chrome,h.mini);
  WaveSeek bar=new WaveSeek(h,h.accent,h.muted);h.miniProgress=bar;bar.waveStyle=false;bar.thumbSize=3;bar.showThumb=true;bar.setMax(100000);bar.setContentDescription("Перемотка мини-плеера");bar.cancelCallback=()->{h.dragging=false;h.updateProgress();};bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){h.dragging=true;}public void onStopTrackingTouch(SeekBar s){h.dragging=false;if(h.service!=null)h.service.seek((int)(h.service.duration()*(long)s.getProgress()/Math.max(1,s.getMax())));h.updateProgress();}public void onProgressChanged(SeekBar s,int n,boolean user){}});chrome.addView(bar,new LinearLayout.LayoutParams(-1,h.dp(20)));
  h.navigation=h.horizontal();h.navigation.setGravity(Gravity.CENTER_VERTICAL);
  for(int i=0;i<keys.length;i++){final String key=keys[i];LinearLayout cell=h.vertical();cell.setGravity(Gravity.CENTER);cell.setMinimumHeight(h.dp(Math.max(h.navHeight,48)));TextView icon=h.glyph(key.equals("menu")?"editor":key,h.muted,h.skin.navIcon,()->{});icon.setClickable(false);icon.setFocusable(false);cell.addView(icon,new LinearLayout.LayoutParams(h.dp(44),h.dp(29)));navIcons.add(icon);TextView label=h.text(labels[i],10,h.muted);label.setGravity(Gravity.CENTER);label.setSingleLine(true);label.setEllipsize(TextUtils.TruncateAt.END);label.setVisibility(h.navIconsOnly?GONE:VISIBLE);h.add(cell,label);navLabels.add(label);cell.setContentDescription(labels[i]);cell.setOnClickListener(v->h.navAction(key));if(key.equals("menu"))cell.setOnLongClickListener(v->{h.mainMenu();return true;});h.press(cell);h.weighted(h.navigation,cell);}
  h.add(chrome,h.navigation);h.miniId=-2;
 }
}
