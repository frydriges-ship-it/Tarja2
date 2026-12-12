package com.tarjamp.music;
import android.graphics.*;
import android.view.View;
/** Scalable, single-color Tsunami wordmark and custom wave emblem. */
final class TsunamiMark extends View {
 final MainActivity host;final boolean symbolOnly;final int symbolColor;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final Path wave=new Path();
 final Typeface wordmark=Typeface.create("sans-serif-black",Typeface.BOLD_ITALIC);
 TsunamiMark(MainActivity host){this(host,false,Color.WHITE);}
 TsunamiMark(MainActivity host,boolean symbolOnly,int color){super(host);this.host=host;this.symbolOnly=symbolOnly;symbolColor=color;if(!symbolOnly){setContentDescription("Логотип ЦУНАМИ");setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}else setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
 @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float h=getHeight(),w=getWidth();if(h<=0||w<=0)return;float size=symbolOnly?Math.min(h*.92f,w*.76f):Math.min(h*.68f,host.dp(host.designInt("tsunamiHeaderSize",23)));paint.setTypeface(wordmark);paint.setTextSize(size);float emblem=size*1.15f;float width=symbolOnly?emblem:emblem+size*.22f+paint.measureText("ЦУНАМИ");float scale=Math.min(1f,(w-host.dp(2))/Math.max(1,width));canvas.save();canvas.translate(symbolOnly?(w-width*scale)*.5f:0,h*.5f);canvas.scale(scale,scale);paint.setColor(symbolOnly?symbolColor:host.designInt("tsunamiLogoColor",Color.WHITE));paint.setStyle(Paint.Style.FILL);wave.reset();wave.moveTo(0,size*.38f);wave.cubicTo(size*.17f,-size*.12f,size*.34f,-size*.49f,size*.66f,-size*.46f);wave.cubicTo(size*.94f,-size*.43f,size*1.13f,-size*.22f,size*1.12f,size*.03f);wave.cubicTo(size*.95f,-size*.18f,size*.71f,-size*.19f,size*.62f,size*.04f);wave.cubicTo(size*.55f,size*.28f,size*.88f,size*.42f,emblem,size*.24f);wave.cubicTo(size*.85f,size*.63f,size*.41f,size*.54f,size*.36f,size*.22f);wave.cubicTo(size*.18f,size*.28f,size*.13f,size*.35f,0,size*.38f);wave.close();canvas.drawPath(wave,paint);Paint.FontMetrics fm=paint.getFontMetrics();if(!symbolOnly)canvas.drawText("ЦУНАМИ",emblem+size*.22f,-(fm.ascent+fm.descent)*.5f,paint);canvas.restore();}
}
