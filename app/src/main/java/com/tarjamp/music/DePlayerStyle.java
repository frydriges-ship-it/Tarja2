package com.tarjamp.music;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import java.nio.*;

/** The original two layouts are untouched; new families use the same live transport and real signal. */
final class DePlayerStyle {
    static void apply(MainActivity h,MainActivity.PlayerColumn content,LinearLayout info,
                      LinearLayout seek,LinearLayout controls,LinearLayout tools,boolean demo){
        int family=DeThemeModel.family(h.deProfiles.active());
        if(family<2)return;
        if(family==2){
            int strength=Math.max(0,Math.min(100,h.designInt("deGlassIntensity",72)));
            for(LinearLayout row:new LinearLayout[]{info,controls,seek}){
                if(strength>0){h.installGlass(row,20,false,false);row.getBackground().setAlpha(80+strength*175/100);}
                else row.setBackground(h.shape(h.panel,20));
                row.setPadding(h.dp(8),h.dp(3),h.dp(8),h.dp(3));
            }
        }else if(family==3){
            for(LinearLayout row:new LinearLayout[]{controls,seek}){
                GradientDrawable plate=h.shape(h.panel,6);plate.setStroke(h.dp(1),h.blend(h.panel,h.accent,.3f));row.setBackground(plate);
                row.setPadding(h.dp(6),0,h.dp(6),0);
            }
        }else if(family==4){
            info.setPadding(h.dp(4),h.dp(8),h.dp(4),0);
            tools.setBackground(h.shape(h.blend(h.panel,h.bg,.4f),18));
        }else if(family==5){
            controls.setBackgroundColor(Color.TRANSPARENT);tools.setBackgroundColor(Color.TRANSPARENT);
        }else if(family==6){
            controls.setBackground(h.shape(h.panel,8));
        }
        if((family==3||family==6)&&h.designFlag("deSignalEnabled",true)){
            SignalView meter=new SignalView(h,family==6,demo);
            seek.addView(meter,0,new LinearLayout.LayoutParams(-1,h.dp(Math.max(30,Math.min(86,h.designInt("deSignalHeight",48))))));
        }
    }
    /** Reads BASS's audible mixer FFT or post-DSP channel peaks; no invented signal. */
    static final class SignalView extends View {
        final MainActivity h;final boolean spectrum,preview;final Paint paint=new Paint(3);
        final ByteBuffer fft=ByteBuffer.allocateDirect(4096).order(ByteOrder.nativeOrder());
        SignalView(MainActivity h,boolean spectrum,boolean preview){super(h);this.h=h;this.spectrum=spectrum;this.preview=preview;setContentDescription(spectrum?"Спектр аудиосигнала":"Измеритель пиков L/R");setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float w=getWidth(),height=getHeight();if(w<=0||height<=0)return;
            paint.setColor(h.panel);c.drawRoundRect(0,0,w,height,h.dp(6),h.dp(6),paint);
            PlayerService s=h.service;BassEngine e=s==null?null:s.bassEngine;
            boolean live=!preview&&isShown()&&hasWindowFocus()&&s!=null&&s.isPlaying()&&e!=null;
            float left=0,right=0;boolean available=false;
            if(live&&spectrum){available=e.visualData(fft,true);}
            else if(live&&e.processor!=null&&e.processor.running&&!e.processor.failed){
                left=level(e.processor.peakLeft);right=level(e.processor.peakRight);available=true;
            }
            paint.setColor(h.muted);paint.setTextSize(h.dp(10));
            if(!available){c.drawText(preview?"Предпросмотр · без сигнала":"Сигнал недоступен",h.dp(8),height*.62f,paint);}
            else if(spectrum){
                float dx=w/36f;
                for(int i=0;i<36;i++){int start=Math.max(1,(int)Math.pow(1023,i/36.0)),end=Math.min(1024,Math.max(start+1,(int)Math.pow(1023,(i+1)/36.0)));float max=0;
                    for(int j=start;j<end;j++){float x=fft.getFloat(j*4);if(Float.isFinite(x))max=Math.max(max,x);}
                    float bar=level(max)*height;paint.setColor(h.accent);c.drawRect(i*dx+1,height-bar,(i+1)*dx-1,height,paint);}
            }else{
                float x=h.dp(20),span=w-x-h.dp(8),mid=height/2f;
                c.drawText("L",h.dp(5),mid*.65f,paint);c.drawText("R",h.dp(5),mid*1.65f,paint);
                paint.setColor(h.accent);c.drawRect(x,mid*.2f,x+Math.max(0,span)*left,mid*.8f,paint);c.drawRect(x,mid*1.2f,x+Math.max(0,span)*right,mid*1.8f,paint);
            }
            if(!preview&&isShown()&&hasWindowFocus())postInvalidateDelayed(live?90:400);
        }
        float level(float peak){return Math.max(0,Math.min(1,(float)((20*Math.log10(Math.max(.001,peak))+60)/60)));}
        @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)invalidate();}
    }
}
