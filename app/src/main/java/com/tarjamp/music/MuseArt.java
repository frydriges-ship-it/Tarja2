package com.tarjamp.music;
import android.content.Context;import android.graphics.*;import android.view.View;
/** Lightweight illustrated cards. Drawn once to a small cached texture; no external assets. */
final class MuseArt extends View{
 final int variant,tint,base;final Paint p=new Paint(3);final Path path=new Path();Bitmap image;
 MuseArt(Context c,int variant,int tint,int base){super(c);this.variant=variant;this.tint=tint;this.base=base;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
 int mix(int a,int b,float f){return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));}
 @Override protected void onSizeChanged(int w,int h,int ow,int oh){if(w<=0||h<=0)return;int W=Math.min(480,w),H=Math.max(1,Math.round(h*(W/(float)w)));image=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(image);c.scale(W/320f,H/180f);
  int[] hues={0xFF676BE7,0xFFD05BE1,0xFF9863E8,0xFF6D96DC,0xFFDD5C9B,0xFF8C68C9,0xFFCB58E8,0xFF8559D9};int color=mix(hues[Math.floorMod(variant,hues.length)],tint,.27f);
  p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(0,180,320,0,new int[]{0xFF100D19,mix(0xFF20112E,color,.28f),mix(0xFF1C1530,color,.58f)},null,Shader.TileMode.CLAMP));c.drawRect(0,0,320,180,p);
  p.setShader(new RadialGradient(232,55,142,new int[]{(color&0xffffff)|0xA0000000,(color&0xffffff)|0x00000000},null,Shader.TileMode.CLAMP));c.drawCircle(232,55,142,p);p.setShader(null);
  c.save();c.translate(207,66);c.rotate(-14);
  p.setColor(mix(color,Color.WHITE,.42f));p.setStrokeWidth(3);p.setStrokeCap(Paint.Cap.ROUND);
  if(variant==0){p.setStyle(Paint.Style.FILL);p.setColor(mix(color,0xFF171323,.32f));c.drawRoundRect(-63,-29,52,48,9,9,p);p.setShader(new LinearGradient(-57,-35,63,45,new int[]{mix(color,Color.WHITE,.40f),color,0xFF1A2249},null,Shader.TileMode.CLAMP));path.reset();path.moveTo(-63,-18);path.lineTo(-63,-43);path.lineTo(-11,-43);path.lineTo(1,-30);path.lineTo(63,-30);path.lineTo(63,47);path.lineTo(-63,47);path.close();c.drawPath(path,p);}
  else if(variant==1||variant==6||variant==7){p.setStyle(Paint.Style.STROKE);for(int j=0;j<5;j++){p.setColor((color&0xffffff)|(Math.min(240,75+j*33)<<24));p.setStrokeWidth(2+j*.4f);path.reset();for(int k=0;k<=60;k++){double a=k*Math.PI/30;float rx=(52+j*9)*(1+.12f*(float)Math.sin(a*3+j));float ry=(28+j*8);float px=(float)Math.cos(a)*rx,py=(float)Math.sin(a)*ry;if(k==0)path.moveTo(px,py);else path.lineTo(px,py);}path.close();c.save();c.rotate(j*23);c.drawPath(path,p);c.restore();}p.setStyle(Paint.Style.FILL);if(variant==1){for(int j=0;j<15;j++){float xx=-70+j*10,yy=8+27*(float)Math.abs(Math.sin(j*.83));p.setColor(mix(color,Color.WHITE,.28f));c.drawRoundRect(xx,-yy,xx+4,yy,2,2,p);}}}
  else if(variant==2){p.setShader(new LinearGradient(-60,-60,60,60,new int[]{color,0xFF19152A,0xFFE6A5F9},null,Shader.TileMode.CLAMP));c.drawCircle(0,0,58,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setColor(0x52FFFFFF);for(int rr=25;rr<58;rr+=6)c.drawCircle(0,0,rr,p);p.setStyle(Paint.Style.FILL);p.setColor(0xFFE1B4F1);c.drawCircle(0,0,17,p);p.setColor(0xFF181225);c.drawCircle(0,0,5,p);}
  else if(variant==3){p.setShader(new LinearGradient(-50,-45,60,70,new int[]{mix(color,Color.WHITE,.38f),0xFF21182E},null,Shader.TileMode.CLAMP));c.drawCircle(0,-20,32,p);c.drawRoundRect(-59,14,59,80,40,40,p);}
  else if(variant==4){p.setShader(new LinearGradient(-45,-35,55,58,new int[]{mix(color,Color.WHITE,.45f),color,0xFF4A174A},null,Shader.TileMode.CLAMP));path.reset();path.moveTo(0,49);path.cubicTo(-95,-12,-45,-70,0,-28);path.cubicTo(45,-70,95,-12,0,49);path.close();c.drawPath(path,p);}
  else {for(int j=2;j>=0;j--){p.setColor(mix(color,0xFF171323,.3f+j*.17f));c.drawRoundRect(-55+j*9,-37-j*10,58+j*9,39-j*10,9,9,p);}p.setColor(mix(color,Color.WHITE,.3f));for(int j=0;j<3;j++)c.drawRoundRect(-36,-17+j*16,29, -12+j*16,2,2,p);}
  p.setShader(null);p.setStyle(Paint.Style.FILL);c.restore();
  p.setShader(new LinearGradient(0,20,0,180,new int[]{0x00100B16,0x00100B16,0xED100B16},new float[]{0,.30f,1},Shader.TileMode.CLAMP));c.drawRect(0,0,320,180,p);p.setShader(null);
 }
 @Override protected void onDraw(Canvas c){if(image!=null){p.setShader(null);p.setAlpha(255);p.setStyle(Paint.Style.FILL);c.drawBitmap(image,null,new Rect(0,0,getWidth(),getHeight()),p);}}
}