package com.tarjamp.music;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.view.MotionEvent;
import android.widget.SeekBar;
/** Native seek accessibility/touch with independent, clean visual track. */
final class MuseSettingSlider extends SeekBar{
 final Paint paint=new Paint(3);final int accent,base,foreground;final float density;boolean down;
 MuseSettingSlider(Context c,int a,int b,int f){super(c);accent=a;base=b;foreground=f;density=getResources().getDisplayMetrics().density;setPadding((int)(12*density),0,(int)(12*density),0);setThumb(new ColorDrawable(Color.TRANSPARENT));setProgressDrawable(new ColorDrawable(Color.TRANSPARENT));setSplitTrack(false);setBackground(null);setMinimumHeight((int)(40*density));}
 @Override public boolean onTouchEvent(MotionEvent e){if(e.getActionMasked()==MotionEvent.ACTION_DOWN)down=true;else if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)down=false;boolean result=super.onTouchEvent(e);invalidate();return result;}
 @Override protected synchronized void onDraw(Canvas c){float l=getPaddingLeft(),r=getWidth()-getPaddingRight(),y=getHeight()*.5f,x=l+(r-l)*getProgress()/Math.max(1f,getMax()),h=3.5f*density;paint.setColor(base);c.drawRoundRect(l,y-h,r,y+h,h,h,paint);paint.setColor(accent);if(x>l)c.drawRoundRect(l,y-h,x,y+h,h,h,paint);if(down){paint.setAlpha(45);c.drawCircle(x,y,13*density,paint);paint.setAlpha(255);}paint.setColor(foreground);float tw=down?4*density:3*density;c.drawRoundRect(x-tw,y-8*density,x+tw,y+8*density,tw,tw,paint);}
}
