package com.tarjamp.music;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.regex.*;

/** The overlay is local-only, sharing the same playback clock as the primary player. */
final class InlineLyrics extends FrameLayout {
    final MainActivity host;final RevealScrollView scroll;final LinearLayout rows;final ArrayList<Long> stamps=new ArrayList<>();
    Track bound;int selected=-1;long generation;NativeMotion.Handle move;boolean blurred;
    InlineLyrics(MainActivity h){super(h);host=h;setBackgroundColor(0xB80B0C10);scroll=new RevealScrollView(h,true);scroll.setFillViewport(true);setClipChildren(true);rows=h.vertical();rows.setPadding(h.dp(22),h.dp(36),h.dp(22),h.dp(40));scroll.addView(rows);addView(scroll,new FrameLayout.LayoutParams(-1,-1));TextView close=h.glyph("close",Color.WHITE,18,()->{h.prefs.edit().putBoolean("inlineLyrics",false).apply();h.build();});FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(h.dp(40),h.dp(40),Gravity.TOP|Gravity.RIGHT);pos.topMargin=h.dp(12);pos.rightMargin=h.dp(10);addView(close,pos);close.setContentDescription("Вернуть обложку");}
    void update(Track t,int position){if(t!=bound){bound=t;selected=-1;stamps.clear();rows.removeAllViews();long token=++generation;host.add(rows,host.text(t==null?"Выберите музыку":"Загрузка текста…",18,Color.WHITE));if(t!=null)host.coverWorker.execute(()->{String raw=LyricsPanel.local(host,t);host.runOnUiThread(()->{if(!isAttachedToWindow()||generation!=token)return;populate(raw);});});}
        if(stamps.isEmpty())return;int i=Collections.binarySearch(stamps,(long)position);if(i<0)i=-i-2;if(i==selected)return;int prev=selected;selected=i;if(prev>=0&&prev<rows.getChildCount())((TextView)rows.getChildAt(prev)).setTextColor(0xBFFFFFFF);if(i>=0&&i<rows.getChildCount()){TextView v=(TextView)rows.getChildAt(i);v.setTextColor(Color.WHITE);int target=Math.max(0,v.getTop()-scroll.getHeight()/3);if(move!=null)move.cancel();int start=scroll.getScrollY();move=NativeMotion.tweenFloat(start,target,550,p->scroll.scrollTo(0,Math.round(p)),null);}}
    void populate(String raw){rows.removeAllViews();stamps.clear();selected=-1;if(raw==null||raw.trim().isEmpty()){host.add(rows,host.text("Нет сохранённого текста",18,Color.WHITE));host.add(rows,host.button("Открыть тексты",host::openLyrics));return;}Pattern pattern=Pattern.compile("^\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]\\s*(.*)$");TreeMap<Long,String> timed=new TreeMap<>();for(String line:raw.split("\\r?\\n")){Matcher m=pattern.matcher(line);if(m.matches()){String frac=m.group(3);long ms=frac==null?0:Long.parseLong((frac+"000").substring(0,3));timed.put(Long.parseLong(m.group(1))*60000+Long.parseLong(m.group(2))*1000+ms,m.group(4));}}if(timed.isEmpty()){TextView words=host.text(raw,20,Color.WHITE);host.add(rows,words);return;}for(Map.Entry<Long,String> entry:timed.entrySet()){stamps.add(entry.getKey());TextView line=host.text(entry.getValue().isEmpty()?"· · ·":entry.getValue(),21,0xBFFFFFFF);line.setPadding(0,host.dp(11),0,host.dp(11));line.setOnClickListener(v->{if(host.service!=null)host.service.seek((int)(long)entry.getKey());});host.add(rows,line);}}
    @Override protected void onDetachedFromWindow(){generation++;bound=null;if(move!=null)move.cancel();super.onDetachedFromWindow();}
}
