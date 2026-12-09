package com.tarjamp.music;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
/** Lightweight abstract sound mark. No artwork fetches, texture allocation or shadow layers. */
final class StudioPulse extends View {
 final Paint p=new Paint(3); final Path path=new Path(); final int color;final boolean animated;long start=SystemClock.uptimeMillis();
 StudioPulse(Context c,int color,boolean animated){super(c);this.color=color;this.animated=animated;setFocusable(true);}
 @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;float t=animated?(SystemClock.uptimeMillis()-start)*.001f:0;
  p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
  for(int j=0;j<3;j++){path.reset();for(int i=0;i<=80;i++){float u=i/80f;float envelope=(float)Math.pow(Math.sin(Math.PI*u),1.6);float y=h*.5f+(float)(Math.sin(u*19+j*.75-t*.75)*Math.cos(u*6-t*.28))*envelope*h*(.27f-j*.045f);float x=w*(.12f+.76f*u);if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
   p.setColor(color);p.setAlpha(j==0?230:j==1?100:60);p.setStrokeWidth(getResources().getDisplayMetrics().density*(j==0?2.5f:1.6f));c.drawPath(path,p);}
  if(animated&&isShown()&&getWindowVisibility()==VISIBLE)postInvalidateDelayed(33);
 }
}