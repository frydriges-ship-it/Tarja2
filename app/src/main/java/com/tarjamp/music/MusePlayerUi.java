package com.tarjamp.music;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

/** Player presentation kept separate from transport service and screen navigation. */
final class MusePlayerUi{
 static View trackHeader(MainActivity h,MainActivity.PlayerParts v,Track t,boolean demo){
  LinearLayout info=h.horizontal();info.setGravity(Gravity.CENTER_VERTICAL);
  if(h.showArtistPhoto){
   v.avatar=h.artistImage(h.artistPhotoSize);int side=h.dp(Math.min(h.artistPhotoSize,Math.max(28,h.getResources().getConfiguration().screenWidthDp/5)));info.addView(v.avatar,new LinearLayout.LayoutParams(side,side));h.gap(info,10);
   if(demo)h.bindArtistImage(v.avatar,t==null?null:t.artist);else{v.avatar.setContentDescription("Открыть артиста");v.avatar.setOnClickListener(x->{Track a=h.service==null?null:h.service.current();if(a!=null)h.openArtist(a.artist,"player");});v.avatar.setOnLongClickListener(x->{Track a=h.service==null?null:h.service.current();if(a!=null)h.coverMenu("artist:"+a.artist);return true;});}
  }
  LinearLayout words=h.vertical();words.setGravity(Gravity.CENTER_VERTICAL);v.title=h.text(t==null?"Название трека":t.title,h.textSize,h.fg);v.title.setTypeface(FontCatalog.type(h.fontStyle,Typeface.BOLD));v.title.setLetterSpacing(-.024f);v.title.setGravity(h.textAlign==1?Gravity.CENTER:Gravity.START);v.title.setMaxLines(h.marquee?1:2);v.title.setEllipsize(h.marquee?TextUtils.TruncateAt.MARQUEE:TextUtils.TruncateAt.END);if(h.marquee){v.title.setSingleLine(true);v.title.setMarqueeRepeatLimit(-1);v.title.setSelected(!demo);}h.add(words,v.title);
  String sub=(h.artistVisible?(t==null?"Артист":t.artist):"")+(h.showAlbum?(h.artistVisible?"  ·  ":"")+(t==null?"Альбом":t.album):"");
  v.subtitle=h.text(sub,h.subtitleSize,h.muted);v.subtitle.setSingleLine(true);v.subtitle.setEllipsize(TextUtils.TruncateAt.END);v.subtitle.setGravity(h.textAlign==1?Gravity.CENTER:Gravity.START);v.subtitle.setVisibility(sub.isEmpty()?View.GONE:View.VISIBLE);if(!demo){v.subtitle.setOnClickListener(x->h.performTrackAction(h.designInt("subtitleTap",1)));v.subtitle.setOnLongClickListener(x->{int action=h.designInt("subtitleHold",0);if(action==0)return false;h.performTrackAction(action);return true;});}h.gap(words,2);h.add(words,v.subtitle);h.weighted(info,words);
  v.favorite=h.glyph("heart",h.muted,23,demo?()->{}:h::toggleFavorite);v.favorite.setContentDescription("Избранное");if(h.showFavorite)info.addView(v.favorite,new LinearLayout.LayoutParams(h.dp(38),h.dp(48)));
  if(h.designFlag("trackMenuVisible",true)){TextView menu=h.glyph("more",h.fg,22,demo?()->{}:()->h.trackMenu(h.service==null?null:h.service.current()));menu.setContentDescription("Меню трека");if(!demo)menu.setOnLongClickListener(x->{int action=h.designInt("menuHold",0);if(action==0)return false;h.performTrackAction(action);return true;});info.addView(menu,new LinearLayout.LayoutParams(h.dp(34),h.dp(48)));}
  return info;
 }
 static View transport(MainActivity h,MainActivity.PlayerParts v,boolean demo,boolean playing,int sideSize){
  Runnable noop=()->{};
  v.shuffle=h.glyph("shuffle",h.service!=null&&h.service.shuffle?h.accent:h.muted,21,demo?noop:h::shuffleMenu);v.shuffle.setContentDescription("Перемешивание");
  TextView previous=h.playerCircle("prev",h.fg,h.controlIconSize,sideSize,demo?noop:()->h.stepTrack(-1));previous.setContentDescription("Предыдущий трек");
  v.play=h.glyph(playing?"pause":"play",h.mainPlayColor(),h.controlIconSize+7,demo?noop:()->{if(h.service==null||h.service.current()==null)h.go("home");else h.service.toggle();});v.play.setContentDescription("Воспроизведение или пауза");
  if(h.designFlag("mainButtonBackground",true))v.play.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24FFFFFF),h.controlShape(h.accent,h.buttonSize),h.shape(Color.WHITE,h.buttonSize/2)));
  TextView next=h.playerCircle("next",h.fg,h.controlIconSize,sideSize,demo?noop:()->h.stepTrack(1));next.setContentDescription("Следующий трек");
  v.repeat=h.glyph("repeat",h.service!=null&&(h.service.repeat||h.service.repeatAll)?h.accent:h.muted,21,demo?noop:()->{if(h.service!=null){h.service.cycleRepeat();h.refresh();}});v.repeat.setContentDescription("Повтор");
  TransportRow row=new TransportRow(h,h.dp(h.buttonSize),h.dp(sideSize),h.dp(h.designInt("controlSpacing",10)));
  row.addView(h.designFlag("shuffleVisible",true)?v.shuffle:new Space(h));row.addView(previous);row.addView(v.play);row.addView(next);row.addView(h.designFlag("repeatVisible",true)?v.repeat:new Space(h));return row;
 }
 /** Five symmetric slots around the primary control, constrained by real measured width. */
 static final class TransportRow extends ViewGroup{
  final int requestedMain,requestedSide,requestedGap;final int[] centers=new int[5];int actualMain,actualSide;
  TransportRow(MainActivity h,int main,int side,int gap){super(h);requestedMain=main;requestedSide=side;requestedGap=gap;setClipChildren(false);}
  @Override protected void onMeasure(int ws,int hs){int width=MeasureSpec.getSize(ws);if(width<=0)width=1;actualMain=Math.max(1,Math.min(requestedMain,width*30/100));int remain=Math.max(0,width-actualMain);int edge=Math.max(1,Math.min(requestedSide,remain/4));int gap=Math.max(0,Math.min(requestedGap,Math.max(0,(remain-4*edge)/4)));actualSide=Math.max(1,Math.min(requestedSide,Math.max(1,(remain-4*gap)/4)));int mainLeft=(width-actualMain)/2;centers[2]=width/2;centers[1]=Math.max(actualSide/2,mainLeft-gap-actualSide/2);centers[3]=Math.min(width-actualSide/2,mainLeft+actualMain+gap+actualSide/2);centers[0]=Math.max(actualSide/2,centers[1]-actualSide-gap);centers[4]=Math.min(width-actualSide/2,centers[3]+actualSide+gap);
    int height=Math.max(actualMain,actualSide);setMeasuredDimension(resolveSize(width,ws),resolveSize(height,hs));for(int i=0;i<getChildCount();i++){int size=i==2?actualMain:actualSide;getChildAt(i).measure(MeasureSpec.makeMeasureSpec(size,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(size,MeasureSpec.EXACTLY));}}
  @Override protected void onLayout(boolean changed,int l,int t,int r,int b){for(int i=0;i<getChildCount();i++){View v=getChildAt(i);int x=centers[i]-v.getMeasuredWidth()/2,y=(getHeight()-v.getMeasuredHeight())/2;v.layout(x,y,x+v.getMeasuredWidth(),y+v.getMeasuredHeight());}}
 }
}
