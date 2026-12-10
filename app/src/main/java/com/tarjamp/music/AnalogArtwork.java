package com.tarjamp.music;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

/** Analog artwork face: concentric grooves and a real album label. No per-frame allocations. */
final class AnalogArtwork extends ImageView {
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
 private final Path clip=new Path();
 private float angle=0;private boolean spinning=false;private NativeMotion.Handle turn;
 AnalogArtwork(Context context){super(context);}
 void setSpinning(boolean value){if(spinning==value)return;spinning=value;if(turn!=null){turn.cancel();turn=null;}if(!isAttachedToWindow())return;if(value)cycle();else turn=NativeMotion.tweenFloat(angle,angle+12,350,a->{angle=a;invalidate();},()->turn=null);}
 private void cycle(){if(!spinning||!isAttachedToWindow())return;angle=angle%360;turn=NativeMotion.linearFloat(angle,angle+360,9000,a->{angle=a;invalidate();},()->{turn=null;cycle();});}
 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();if(spinning)cycle();}
 @Override protected void onDetachedFromWindow(){if(turn!=null){turn.cancel();turn=null;}super.onDetachedFromWindow();}
 @Override protected void onDraw(Canvas canvas){
  float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(cx,cy)-1;if(r<=0)return;
  paint.setStyle(Paint.Style.FILL);paint.setColor(0xff141517);canvas.drawCircle(cx,cy,r,paint);
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(.65f,r*.018f));paint.setColor(0xff414449);
  for(int i=0;i<8;i++)canvas.drawCircle(cx,cy,r*(.43f+i*.07f),paint);
  paint.setStyle(Paint.Style.FILL);paint.setColor(0xff596064);canvas.drawCircle(cx,cy,r*.37f,paint);
  Drawable art=getDrawable();if(art!=null){float label=r*.35f;int state=canvas.save();clip.reset();clip.addCircle(cx,cy,label,Path.Direction.CW);canvas.clipPath(clip);Rect bounds=art.getBounds();if(bounds.width()>0&&bounds.height()>0){canvas.rotate(angle,cx,cy);float scale=2*label/Math.min(bounds.width(),bounds.height());canvas.translate(cx,cy);canvas.scale(scale,scale);canvas.translate(-bounds.exactCenterX(),-bounds.exactCenterY());art.draw(canvas);}canvas.restoreToCount(state);}
  paint.setColor(0xff141517);canvas.drawCircle(cx,cy,r*.07f,paint);
 }
}
