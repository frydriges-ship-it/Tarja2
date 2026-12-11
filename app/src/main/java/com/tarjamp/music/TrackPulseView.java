package com.tarjamp.music;
import android.graphics.*;
import android.view.*;
/** Render only the real decoded peak cache; the thin fallback is a time rail. */
final class TrackPulseView extends View{
 final MainActivity host;final Paint paint=new Paint(3);Track track;float progress=-1;float[] peaks;boolean playing;
 TrackPulseView(MainActivity host){super(host);this.host=host;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);setVisibility(GONE);}
 void bind(Track t){if(t==null){track=null;setVisibility(GONE);return;}PlayerService service=host.service;float next=service==null||service.duration()<=0?0:Math.max(0,Math.min(1,service.position()/(float)service.duration()));float[] data=host.waves.get(t.id);boolean live=service!=null&&service.isPlaying();boolean dirty=track!=t||Math.abs(progress-next)>.002f||peaks!=data||playing!=live;track=t;progress=next;peaks=data;playing=live;if(getVisibility()!=VISIBLE)setVisibility(VISIBLE);if(dirty)invalidate();}
 @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight(),y=h*.5f;if(track==null||w<2)return;int tint=host.accent,muted=host.blend(host.panel,host.muted,.4f);if(peaks==null||peaks.length==0){paint.setColor(muted);c.drawRoundRect(0,y-1,w,y+1,1,1,paint);paint.setColor(tint);c.drawRoundRect(0,y-1,w*progress,y+1,1,1,paint);return;}int count=Math.min(48,peaks.length);float step=w/count;for(int i=0;i<count;i++){float value=0;int from=i*peaks.length/count,to=Math.max(from+1,(i+1)*peaks.length/count);for(int k=from;k<to;k++)if(Float.isFinite(peaks[k]))value=Math.max(value,Math.abs(peaks[k]));float size=Math.max(1,Math.min(h*.45f,value*h*.45f));paint.setColor(i/(float)count<=progress?tint:muted);c.drawRoundRect(i*step,y-size,i*step+Math.max(1,step*.56f),y+size,1,1,paint);}}
}
