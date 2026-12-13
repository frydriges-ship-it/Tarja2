package com.tarjamp.music;

import android.graphics.*;

/** Shared reflection compositor for player artwork and Tsunami in both playback states. */
final class ReflectionEngine {
 interface Source { void draw(Canvas canvas); }
 private final Paint mask=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final PorterDuffXfermode dstIn=new PorterDuffXfermode(PorterDuff.Mode.DST_IN);
 private float previousEdge=Float.NaN,previousEnd=Float.NaN;
 private int previousStrength=-1,previousDiffusion=-1;
 void draw(Canvas c,float left,float right,float edge,float end,int strength,int opacity,Source source){
   draw(c,left,right,edge,end,strength,opacity,55,source);
 }
 void draw(Canvas c,float left,float right,float edge,float end,int strength,int opacity,int diffusion,Source source){
   if(strength<=0||opacity<=0||right<=left||end<=edge+1)return;
   strength=Math.max(0,Math.min(100,strength));
   diffusion=Math.max(0,Math.min(100,diffusion));
   if(edge!=previousEdge||end!=previousEnd||strength!=previousStrength||diffusion!=previousDiffusion){
     previousEdge=edge;previousEnd=end;previousStrength=strength;previousDiffusion=diffusion;
     int top=Math.round(255*strength/100f);float falloff=diffusion/100f;int middle=Math.round(top*(1-.82f*falloff)),tail=Math.round(top*(1-falloff));
     mask.setShader(new LinearGradient(0,edge,0,end,new int[]{(top<<24)|0xffffff,(middle<<24)|0xffffff,(tail<<24)|0xffffff},new float[]{0,.5f,1},Shader.TileMode.CLAMP));
     mask.setXfermode(dstIn);
   }
   int layer=c.saveLayerAlpha(left,edge,right,end,Math.max(0,Math.min(255,opacity)));
   int clip=c.save();c.clipRect(left,edge,right,end);c.scale(1,-1,0,edge);source.draw(c);c.restoreToCount(clip);
   c.drawRect(left,edge,right,end,mask);c.restoreToCount(layer);
 }
}
