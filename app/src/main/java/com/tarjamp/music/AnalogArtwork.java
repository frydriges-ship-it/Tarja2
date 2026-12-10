package com.tarjamp.music;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

/** Analog artwork face: concentric grooves and a real album label. No per-frame allocations. */
final class AnalogArtwork extends ImageView {
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
 private final Path clip=new Path();
 private final Rect saved=new Rect();
 AnalogArtwork(Context context){super(context);}
 @Override protected void onDraw(Canvas canvas){
  float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(cx,cy)-1;if(r<=0)return;
  paint.setStyle(Paint.Style.FILL);paint.setColor(0xff141517);canvas.drawCircle(cx,cy,r,paint);
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(.65f,r*.018f));paint.setColor(0xff414449);
  for(int i=0;i<8;i++)canvas.drawCircle(cx,cy,r*(.43f+i*.07f),paint);
  paint.setStyle(Paint.Style.FILL);paint.setColor(0xff596064);canvas.drawCircle(cx,cy,r*.37f,paint);
  Drawable art=getDrawable();if(art!=null){float label=r*.35f;int state=canvas.save();clip.reset();clip.addCircle(cx,cy,label,Path.Direction.CW);canvas.clipPath(clip);saved.set(art.getBounds());art.setBounds(Math.round(cx-label),Math.round(cy-label),Math.round(cx+label),Math.round(cy+label));art.draw(canvas);art.setBounds(saved);canvas.restoreToCount(state);}
  paint.setColor(0xff141517);canvas.drawCircle(cx,cy,r*.07f,paint);
 }
}
