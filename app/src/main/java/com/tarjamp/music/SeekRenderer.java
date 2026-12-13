package com.tarjamp.music;
import android.graphics.*;

/** One canvas, one progress value. No child views or layout changes during a seek. */
final class SeekRenderer {
 private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path main=new Path(),mirror=new Path();
 private float[] cachedPeaks,cachedPrevious;private int cachedGeometry;private boolean validGeometry;
 private int geometry(WaveSeek v,float w,float h){int key=Float.floatToIntBits(w)*31+Float.floatToIntBits(h);key=key*31+v.mode;key=key*31+v.detail;key=key*31+v.scale;key=key*31+v.barWidth;key=key*31+v.splitGap;return key*31+v.thumbSize;}
 private final RectF rect=new RectF();
 private void ink(int color,int alpha){p.setColor(color);p.setAlpha(alpha);}
 private void drawLayer(Canvas c,Path path,int color,int alpha){ink(color,alpha);c.drawPath(path,p);}
 void draw(Canvas c,WaveSeek v,float position,long now){
   float d=v.getResources().getDisplayMetrics().density,w=v.getWidth(),h=v.getHeight();
   if(w<=0||h<=0)return;
   float left=Math.max(9,v.thumbSize+3)*d,right=w-left,span=right-left;
   if(span<=0)return;
   boolean moving=v.floating();
   float window=moving?SeekEngine.window(v.windowSeconds,v.playDuration):1f;
   float start=moving?SeekEngine.start(position,window):0f;
   float cursor=moving?(left+right)*.5f:left+span*position;
   float center=h*.5f;
   p.setStyle(Paint.Style.FILL);p.setStrokeCap(Paint.Cap.ROUND);
   if(!v.waveStyle||v.mode==3||v.mode==6){
     float height=(v.mode==6?5.5f:2.2f)*d;
     float railLeft=moving?left+span*SeekEngine.local(0,start,window):left,railRight=moving?left+span*SeekEngine.local(1,start,window):right;
     ink(v.futureColor,100);c.drawRoundRect(railLeft,center-height,railRight,center+height,height,height,p);
     if(cursor>railLeft){ink(v.playedColor,255);c.drawRoundRect(railLeft,center-height,cursor,center+height,height,height,p);}
   }else{
     boolean split=v.mode==5||v.mode==7,contour=v.mode==2||v.mode==8,filled=v.mode==11,points=v.mode==9,blocks=v.mode==10;
     int count=Math.max(16,Math.min(v.detail,(int)(span/(points?5*d:2.7f*d))));
     float step=span/count,sampleStep=window/count;
     float first=moving?(float)Math.floor(start/sampleStep)*sampleStep+sampleStep*.5f:sampleStep*.5f;
     float gap=split?Math.min(center*.35f,v.splitGap*d):0;
     float thickness=Math.max(d,step*v.barWidth/100f);
     int key=geometry(v,w,h);boolean animated=v.behavior==2&&v.animate&&(v.playing||v.previewClock);boolean rebuild=moving||animated||v.peakBlend<1||!validGeometry||key!=cachedGeometry||cachedPeaks!=v.peaks||cachedPrevious!=v.previousPeaks;
     if(rebuild){main.reset();mirror.reset();boolean begun=false;float last=left;
     for(int i=0;i<=count;i++){
       float at=first+i*sampleStep,x=left+(at-start)/window*span;
       if(at<0||at>1||x<left||x>right)continue;
       float amplitude=v.amplitude(at);
       float y=Math.max(1.2f*d,Math.min(h*.43f,(float)Math.pow(Math.max(0,amplitude),.72)*h*.43f*v.scale/100f));
       if(v.behavior==2&&v.animate&&(v.playing||v.previewClock)&&!v.tracking&&v.peaks!=null)y*=1f+v.animationStrength*.003f*(float)Math.sin(now*.004+i*.18);
       y=Math.min(y,center-gap-d);
       if(contour||filled){float top=center-y;if(!begun){if(filled){main.moveTo(x,center);main.lineTo(x,top);}else main.moveTo(x,top);begun=true;}else main.lineTo(x,top);last=x;}
       else if(points){float radius=Math.max(d,Math.min(2.2f*d,y*.15f));main.addCircle(x,center,radius,Path.Direction.CW);}
       else if(blocks){float r=Math.min(thickness*.5f,2*d);rect.set(x-thickness*.5f,center-y,x+thickness*.5f,center+y);main.addRoundRect(rect,r,r,Path.Direction.CW);}
       else if(split){main.moveTo(x,center-gap-y);main.lineTo(x,center-gap);mirror.moveTo(x,center+gap);mirror.lineTo(x,center+gap+y*.78f);}
       else if(v.mode==1){main.moveTo(x,h*.90f-y*1.7f);main.lineTo(x,h*.90f);}
       else{main.moveTo(x,center-y);main.lineTo(x,center+y);}
     }
     if(filled&&begun){main.lineTo(last,center);main.close();}cachedGeometry=key;cachedPeaks=v.peaks;cachedPrevious=v.previousPeaks;validGeometry=!moving&&!animated&&v.peakBlend>=1;}
     p.setStyle(points||blocks||filled?Paint.Style.FILL:Paint.Style.STROKE);
     p.setStrokeWidth(contour?1.7f*d:thickness);
     drawLayer(c,main,v.futureColor,165);
     if(split)drawLayer(c,mirror,v.futureColor,Math.round(165*v.reflection/100f));
     int save=c.save();c.clipRect(left,0,cursor,h);drawLayer(c,main,v.playedColor,255);
     if(split)drawLayer(c,mirror,v.playedColor,Math.round(255*v.reflection/100f));
     c.restoreToCount(save);
   }
   if(v.showThumb){
     p.setStyle(Paint.Style.FILL);
     float half=Math.max(1.4f,v.thumbSize*.42f)*d,hh=Math.min(h*.46f,17*d);
     if(v.tracking){ink(v.playedColor,40);c.drawRoundRect(cursor-half-4*d,center-hh-2*d,cursor+half+4*d,center+hh+2*d,4*d,4*d,p);}
     ink(v.playedColor,255);c.drawRoundRect(cursor-half,center-hh,cursor+half,center+hh,half,half,p);if(moving){ink(v.playedColor,215);float cap=3.5f*d;c.drawCircle(cursor,center-hh,cap,p);}
   }
   p.setAlpha(255);
 }
}
