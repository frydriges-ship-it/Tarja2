package com.tarjamp.music;

import android.graphics.*;
import android.os.Build;

/** Reflection geometry, opacity, falloff and blur are independent.
 * A single mirrored source is composited below the artwork, never on it. */
final class ReflectionEngine {
 interface Source { void draw(Canvas canvas); }
 private final Paint mask=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final PorterDuffXfermode dstIn=new PorterDuffXfermode(PorterDuff.Mode.DST_IN);
 private float previousEdge=Float.NaN,previousEnd=Float.NaN;
 private int previousStrength=-1,previousDiffusion=-1;
 private GpuBlur gpu;
 void draw(Canvas c,float left,float right,float edge,float end,int strength,int opacity,Source source){
   draw(c,left,right,edge,end,strength,opacity,55,0,source);
 }
 void draw(Canvas c,float left,float right,float edge,float end,int strength,int opacity,int diffusion,Source source){
   draw(c,left,right,edge,end,strength,opacity,diffusion,0,source);
 }
 void draw(Canvas c,float left,float right,float edge,float end,int strength,int opacity,int diffusion,int blurPx,Source source){
   if(strength<=0||opacity<=0||right<=left||end<=edge+1)return;
   strength=Math.max(0,Math.min(100,strength));
   diffusion=Math.max(0,Math.min(100,diffusion));
   if(edge!=previousEdge||end!=previousEnd||strength!=previousStrength||diffusion!=previousDiffusion){
     previousEdge=edge;previousEnd=end;previousStrength=strength;previousDiffusion=diffusion;
     // At zero falloff the mirror is nearly uniform. Increasing falloff
     // moves the soft fade towards the edge without changing geometry.
     int top=Math.round(255*strength/100f);
     float amount=diffusion/100f, exponent=.12f+4.88f*amount*amount;
     int[] colors=new int[17];float[] stops=new float[17];
     for(int i=0;i<17;i++){
       float t=i/16f;stops[i]=t;
       float a=(float)Math.pow(1-t,exponent);
       int alpha=i==16?0:Math.round(top*a);
       colors[i]=(alpha<<24)|0xffffff;
     }
     mask.setShader(new LinearGradient(0,edge,0,end,colors,stops,Shader.TileMode.CLAMP));
     mask.setXfermode(dstIn);
   }
   int clip=c.save();c.clipRect(left,edge,right,end);
   int layer=c.saveLayerAlpha(left,edge,right,end,Math.max(0,Math.min(255,opacity)));
   if(blurPx>0&&Build.VERSION.SDK_INT>=31&&c.isHardwareAccelerated()){
     if(gpu==null)gpu=new GpuBlur();
     gpu.draw(c,left,right,edge,end,blurPx,source);
   }else{
     int mirror=c.save();c.scale(1,-1,0,edge);source.draw(c);c.restoreToCount(mirror);
   }
   c.drawRect(left,edge,right,end,mask);
   c.restoreToCount(layer);c.restoreToCount(clip);
 }
 /** RenderEffect performs the Gaussian blur on the reflection alone;
  * the opacity gradient is applied afterwards to keep its tail clean. */
 @android.annotation.TargetApi(31)
 private static final class GpuBlur {
   final RenderNode node=new RenderNode("reflection-gaussian");
   int lastRadius=-1;
   void draw(Canvas c,float left,float right,float edge,float end,int radius,Source source){
     int w=Math.max(1,(int)Math.ceil(right-left)),h=Math.max(1,(int)Math.ceil(end-edge));
     node.setPosition(0,0,w,h);
     if(lastRadius!=radius){lastRadius=radius;node.setRenderEffect(RenderEffect.createBlurEffect(radius,radius,Shader.TileMode.CLAMP));}
     RecordingCanvas recording=node.beginRecording(w,h);
     try{recording.translate(-left,-edge);recording.scale(1,-1,0,edge);source.draw(recording);}
     finally{node.endRecording();}
     int saved=c.save();c.translate(left,edge);c.drawRenderNode(node);c.restoreToCount(saved);
   }
 }
}
