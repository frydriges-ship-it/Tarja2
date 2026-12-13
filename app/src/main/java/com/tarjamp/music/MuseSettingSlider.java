package com.tarjamp.music;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.view.MotionEvent;
import android.widget.SeekBar;
/** Native seek accessibility/touch with independent, clean visual track. */
final class MuseSettingSlider extends SeekBar{
 final Paint paint=new Paint(3);final int accent,base,foreground;final float density;boolean down;float touchMix;NativeMotion.Handle touchAnimation;
 MuseSettingSlider(Context c,int a,int b,int f){super(c);accent=a;base=b;foreground=f;density=getResources().getDisplayMetrics().density;setPadding((int)(12*density),0,(int)(12*density),0);setThumb(new ColorDrawable(Color.TRANSPARENT));setProgressDrawable(new ColorDrawable(Color.TRANSPARENT));setSplitTrack(false);setBackground(null);setMinimumHeight((int)(40*density));}
 @Override public boolean onTouchEvent(MotionEvent e){if(e.getActionMasked()==MotionEvent.ACTION_DOWN){down=true;animateThumb(1,110);}else if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){down=false;animateThumb(0,200); }boolean result=super.onTouchEvent(e);invalidate();return result;}
 void animateThumb(float target,int duration){if(touchAnimation!=null)touchAnimation.cancel();if(!MotionUi.systemEnabled()){touchMix=target;invalidate();return;}touchAnimation=NativeMotion.tweenFloat(touchMix,target,duration,p->{touchMix=p;invalidate();},()->touchAnimation=null);}
 @Override protected void onDetachedFromWindow(){if(touchAnimation!=null){touchAnimation.cancel();touchAnimation=null;}touchMix=0;down=false;super.onDetachedFromWindow();}
 @Override protected synchronized void onDraw(Canvas c){float l=getPaddingLeft(),r=getWidth()-getPaddingRight(),y=getHeight()*.5f,x=l+(r-l)*getProgress()/Math.max(1f,getMax()),h=(4+2*touchMix)*density;paint.setColor(base);c.drawRoundRect(l,y-h,r,y+h,h,h,paint);paint.setColor(accent);if(x>l)c.drawRoundRect(l,y-h,x,y+h,h,h,paint);float radius=(8+2*touchMix)*density;paint.setColor(accent);paint.setAlpha(Math.round(32+22*touchMix));c.drawCircle(x,y,radius+4*density,paint);paint.setAlpha(255);paint.setColor(foreground);c.drawCircle(x,y,radius,paint);paint.setColor(accent);c.drawCircle(x,y,Math.max(2*density,radius-3*density),paint);}
}
