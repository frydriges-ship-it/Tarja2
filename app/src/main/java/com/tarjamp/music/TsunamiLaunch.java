package com.tarjamp.music;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;

/** One transient background reveal, plus a low-opacity spiral light front.
 * The actual controls never rotate or move and there are no image sprites. */
final class TsunamiLaunch {
 final MixBackdrop backdrop;final View orb,surface;final Bitmap idle;
 final float twist;final int color;final int duration;
 final int[] origin=new int[2],local=new int[2];final Path front=new Path(),arm=new Path();
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
 final PorterDuffXfermode erase=new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);
 final Layer oldLayer,lightLayer;NativeMotion.Handle motion;boolean ended;float progress;
 private TsunamiLaunch(MixBackdrop b,View orb,View surface,Bitmap idle,int duration,int twist,int color){
   this.backdrop=b;this.orb=orb;this.surface=surface;this.idle=idle;
   this.duration=Math.max(500,Math.min(2200,duration));this.twist=Math.max(0,Math.min(100,twist))/100f;this.color=color|0xff000000;
   oldLayer=new Layer(false);lightLayer=new Layer(true);
 }
 static TsunamiLaunch start(MixBackdrop b,View orb,View surface,int duration,int twist,int color){
   if(b==null||orb==null||surface==null||!orb.isShown()||!b.isAttachedToWindow()||b.getWidth()<2||b.getHeight()<2||surface.getWidth()<2||surface.getHeight()<2||orb.getWidth()<2)return null;
   Rect visible=new Rect();if(!orb.getGlobalVisibleRect(visible)||visible.height()<orb.getHeight()/4)return null;
   Bitmap frame=null;
   try{float scale=Math.min(.48f,640f/Math.max(b.getWidth(),b.getHeight()));frame=Bitmap.createBitmap(Math.max(2,Math.round(b.getWidth()*scale)),Math.max(2,Math.round(b.getHeight()*scale)),Bitmap.Config.ARGB_8888);Canvas capture=new Canvas(frame);capture.scale(frame.getWidth()/(float)b.getWidth(),frame.getHeight()/(float)b.getHeight());b.draw(capture);}
   catch(RuntimeException|OutOfMemoryError ex){frame=null;}
   TsunamiLaunch value=new TsunamiLaunch(b,orb,surface,frame,duration,twist,color);
   value.oldLayer.setBounds(0,0,b.getWidth(),b.getHeight());value.lightLayer.setBounds(0,0,surface.getWidth(),surface.getHeight());
   if(frame!=null)b.getOverlay().add(value.oldLayer);surface.getOverlay().add(value.lightLayer);
   value.motion=NativeMotion.tweenFloat(0,1,value.duration,f->{if(value.ended)return;value.progress=Math.max(0,Math.min(1,f));value.oldLayer.invalidateSelf();value.lightLayer.invalidateSelf();},value::cancel);
   return value;
 }
 void cancel(){
   if(ended)return;ended=true;NativeMotion.Handle running=motion;motion=null;if(running!=null)running.cancel();
   backdrop.getOverlay().remove(oldLayer);surface.getOverlay().remove(lightLayer);if(backdrop.launch==this)backdrop.launch=null;backdrop.invalidate();surface.invalidate();
   // Do not recycle a bitmap that may still be referenced by an in-flight GPU frame.
 }
 float smooth(float f){f=Math.max(0,Math.min(1,f));return f*f*(3-2*f);}
 float radius(float angle,float r,float q,float envelope){float phase=angle*3f-q*(2.5f+twist*12f);return Math.max(0,r*(1+twist*.32f*envelope*((float)Math.sin(phase)+.29f*(float)Math.sin(phase*2+1.1f))));}
 void shape(float x,float y,float r,float q,float envelope){
   front.reset();for(int i=0;i<144;i++){float a=(float)(i*Math.PI*2/144),rr=radius(a,r,q,envelope);float px=x+rr*(float)Math.cos(a),py=y+rr*(float)Math.sin(a);if(i==0)front.moveTo(px,py);else front.lineTo(px,py);}front.close();
 }
 final class Layer extends Drawable {
   final boolean light;
   Layer(boolean light){this.light=light;}
   @Override public void draw(Canvas c){
     if(ended)return;Rect bounds=getBounds();if(bounds.isEmpty())return;
     View owner=light?surface:backdrop;
     orb.getLocationInWindow(origin);owner.getLocationInWindow(local);
     float x=origin[0]-local[0]+orb.getWidth()*.5f,y=origin[1]-local[1]+orb.getHeight()*.5f;
     surface.getLocationInWindow(local);float sx=origin[0]-local[0]+orb.getWidth()*.5f,sy=origin[1]-local[1]+orb.getHeight()*.5f;
     float max=(float)Math.hypot(Math.max(Math.abs(sx),Math.abs(surface.getWidth()-sx)),Math.max(Math.abs(sy),Math.abs(surface.getHeight()-sy)));
     float q=progress,r=max*1.17f*smooth(q),envelope=(float)Math.sin(Math.PI*q);
     float soft=Math.max(2,owner.getResources().getDisplayMetrics().density*14);
     shape(x,y,r,q,envelope);p.setShader(null);p.setXfermode(null);p.setStyle(Paint.Style.FILL);p.setAlpha(255);
     if(!light){
       if(idle==null||idle.isRecycled())return;
       int layer=c.saveLayer(bounds.left,bounds.top,bounds.right,bounds.bottom,null);
       c.drawBitmap(idle,null,bounds,p);p.setXfermode(erase);p.setColor(Color.BLACK);
       // Remove the previous scene inside the advancing front. A feathered edge
       // blends the two backgrounds without keeping an old reflection underneath.
       p.setStyle(Paint.Style.STROKE);for(int i=4;i>=1;i--){p.setStrokeWidth(soft*i*.6f);p.setAlpha(42+i*4);c.drawPath(front,p);}
       p.setStyle(Paint.Style.FILL);p.setAlpha(255);c.drawPath(front,p);p.setXfermode(null);c.restoreToCount(layer);return;
     }
     float fade=smooth(q/.12f)*(1-smooth((q-.73f)/.27f));
     if(fade<=0)return;
     // Two continuous spiral arms lead from the button into the expanding front.
     p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
     for(int j=0;j<2;j++){arm.reset();for(int i=0;i<=108;i++){
       float u=i/108f;float angle=(float)(j*Math.PI+q*(2.0+twist*9.0)+(1-u)*twist*5.2);
       float rr=radius(angle,r,q,envelope)*(.22f+.78f*u);
       float px=x+rr*(float)Math.cos(angle),py=y+rr*(float)Math.sin(angle);
       if(i==0)arm.moveTo(px,py);else arm.lineTo(px,py);
     }
     p.setColor(color);for(int k=3;k>=1;k--){p.setStrokeWidth(soft*k*.5f);p.setAlpha(Math.round(fade*(8+(3-k)*8)));c.drawPath(arm,p);}
     p.setStrokeWidth(Math.max(1,soft*.11f));p.setAlpha(Math.round(fade*72));c.drawPath(arm,p);
     }
     p.setColor(color);p.setStrokeWidth(soft*1.2f);p.setAlpha(Math.round(fade*12));c.drawPath(front,p);p.setStrokeWidth(soft*.25f);p.setAlpha(Math.round(fade*35));c.drawPath(front,p);p.setStyle(Paint.Style.FILL);p.setAlpha(255);
   }
   public void setAlpha(int a){} public void setColorFilter(ColorFilter f){} public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
}
