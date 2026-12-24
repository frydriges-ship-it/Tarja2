package com.tarjamp.music;
import android.content.Context;
import android.graphics.*;
import android.view.*;
/** Direct gain controls; existing fine sliders remain available for accessibility. */
final class EqFaders extends View{
 interface Listener{void changed(int band,boolean finished);}
 static final int[] HUES={0xff92b6ff,0xffa5a1ff,0xffdba8ef,0xffefb5c9,0xffefc28b,0xffd0db90,0xffa4dfbd,0xff88d8de,0xff98c3f1,0xffc7b5ee};final AudioTuning t;final int accent,fg,muted,panel;final Paint p=new Paint(3);final float density;boolean glass=false;int selected,active=-1;Listener listener;long lastUpdate;
 EqFaders(Context c,AudioTuning t,int a,int f,int m,int b,int band){super(c);this.t=t;accent=a;fg=f;muted=m;panel=b;selected=band;density=getResources().getDisplayMetrics().density;setContentDescription("Десять полос усиления. Точные значения доступны ниже.");setClickable(true);}
 float top(){return 23*density;}float bottom(){return Math.max(top()+1,getHeight()-26*density);}float center(){return (top()+bottom())/2;}
 String freq(int hz){return hz>=1000?(hz%1000==0?""+(hz/1000):String.format(java.util.Locale.ROOT,"%.1f",hz/1000f))+"k":""+hz;}
 private final String[] gains=new String[10],labels=new String[10];
 private final int[] oldGain=new int[10],oldHz=new int[10];
 @Override protected void onDraw(Canvas c){
   super.onDraw(c);
   float step=getWidth()/10f,zero=center(),d=density;
   p.setTextAlign(Paint.Align.CENTER);
   p.setStrokeCap(Paint.Cap.ROUND);
   for(int tick=-3;tick<=3;tick++){
      float y=zero+tick*(bottom()-top())/6;
      p.setColor(SkinUi.mix(panel,muted,tick==0?.32f:.10f));
      p.setStrokeWidth(d*.65f);
      c.drawLine(step*.4f,y,getWidth()-step*.4f,y,p);
   }
   for(int i=0;i<10;i++){
      boolean adjustable=t.bandOn[i]&&t.type[i]<3;float x=(i+.5f)*step,y=adjustable?zero-t.gain[i]/150f*(bottom()-top())*.5f:zero;
      boolean focus=selected==i||active==i;
      if(focus){
         p.setColor(SkinUi.mix(panel,accent,.11f));
         c.drawRoundRect(i*step+d,0,(i+1)*step-d,getHeight(),9*d,9*d,p);
      }
      p.setStrokeWidth(5*d);
      p.setColor(SkinUi.mix(panel,muted,.2f));
      c.drawLine(x,top(),x,bottom(),p);
      p.setColor(focus?accent:SkinUi.mix(fg,accent,.45f));
      if(Math.abs(y-zero)>d)c.drawLine(x,zero,x,y,p);
      float r=Math.min(step*.36f,10*d);
      p.setColor(0x48000000);
      c.drawRoundRect(x-r,y-4*d,x+r,y+7*d,5*d,5*d,p);
      p.setColor(focus?accent:fg);
      c.drawRoundRect(x-r,y-5*d,x+r,y+5*d,5*d,5*d,p);
      p.setColor(panel);p.setStrokeWidth(d);
      c.drawLine(x-r*.5f,y,x+r*.5f,y,p);
      if(gains[i]==null||oldGain[i]!=t.gain[i]){
          oldGain[i]=t.gain[i];gains[i]=String.format(java.util.Locale.ROOT,"%+.1f",t.gain[i]/10f);
      }
      if(labels[i]==null||oldHz[i]!=t.hz[i]){oldHz[i]=t.hz[i];labels[i]=freq(t.hz[i]);}
      p.setColor(focus?accent:fg);
      p.setTextSize(Math.min(11*d,step*.31f));
      c.drawText(adjustable?gains[i]:"—",x,14*d,p);
      p.setColor(focus?fg:muted);p.setTextSize(Math.min(12*d,step*.37f));
      c.drawText(labels[i],x,getHeight()-7*d,p);
   }
 }
 void update(float y,boolean done){if(active<0)return;if(!t.bandOn[active]||t.type[active]>=3){if(done&&listener!=null)listener.changed(active,true);return;}int n=Math.max(-150,Math.min(150,Math.round((center()-y)*300/(bottom()-top()))));if(Math.abs(n)<=2)n=0;int before=t.gain[active];boolean changed=before!=n;t.gain[active]=n;if(changed&&(n==0||before/10!=n/10)&&getContext() instanceof MainActivity)((MainActivity)getContext()).haptic(this);invalidate();long now=android.os.SystemClock.uptimeMillis();if(listener!=null&&(done||changed&&now-lastUpdate>=32)){lastUpdate=now;listener.changed(active,done);}}
 @Override public boolean onTouchEvent(MotionEvent e){switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:active=Math.max(0,Math.min(9,(int)(e.getX()*10/Math.max(1,getWidth()))));selected=active;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);update(e.getY(),false);return true;case MotionEvent.ACTION_MOVE:update(e.getY(),false);return true;case MotionEvent.ACTION_UP:update(e.getY(),true);active=-1;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);performClick();return true;case MotionEvent.ACTION_CANCEL:if(active>=0&&listener!=null)listener.changed(active,true);active=-1;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);return true;default:return true;}}
 @Override public boolean performClick(){super.performClick();return true;}
}
