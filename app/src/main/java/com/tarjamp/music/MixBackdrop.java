package com.tarjamp.music;
import android.content.Context;import android.graphics.*;import android.view.View;
final class MixBackdrop extends View{
 final Paint p=new Paint(3); final int accent,base; int artColor; long begin=android.os.SystemClock.uptimeMillis();Bitmap art;
 MixBackdrop(Context c,int a,int b){super(c);accent=a;base=b;artColor=a;}
 void setArtwork(Bitmap b){art=b;Bitmap sample=Bitmap.createScaledBitmap(b,1,1,true);artColor=sample.getPixel(0,0);invalidate();}
 int mix(int a,int b,float f){return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),(int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));}
 protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;float t=(android.os.SystemClock.uptimeMillis()-begin)/1000f;int dark=0xff12141e; c.drawColor(dark);p.setShader(new RadialGradient(w*(.43f+.16f*(float)Math.sin(t*.4)),h*.2f,Math.max(w,h)*.8f,new int[]{mix(artColor,accent,.3f),mix(artColor,dark,.65f),dark},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(new RadialGradient(w*(.55f+.18f*(float)Math.cos(t*.35)),h*.68f,w*.9f,new int[]{(accent&0xffffff)|0x44000000,0x00000000},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(new LinearGradient(0,0,0,h,new int[]{0x33000000,0x44000000,0xE812141E},new float[]{0,.55f,1},Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(null);if(isShown()&&getWindowVisibility()==VISIBLE)postInvalidateDelayed(80);}
}