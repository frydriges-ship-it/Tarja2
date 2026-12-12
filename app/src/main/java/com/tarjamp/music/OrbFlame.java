package com.tarjamp.music;
import android.graphics.*;
/** Bounded radial flames and ballistic embers, driven by measured bass onsets. */
final class OrbFlame {
 final Paint p=new Paint(3); final Path tongue=new Path();
 final float[] angles=new float[10], lengths=new float[10], seeds=new float[10];
 final float[] sparkAngle=new float[32],sparkSpeed=new float[32],sparkLife=new float[32];
 final java.util.Random random=new java.util.Random(37);long lastBeat;
 void spawn(long beat){lastBeat=beat;random.setSeed(beat);for(int i=0;i<angles.length;i++){angles[i]=(float)(random.nextDouble()*Math.PI*2);lengths[i]=.18f+random.nextFloat()*.48f;seeds[i]=random.nextFloat()*6.28f;}for(int i=0;i<sparkAngle.length;i++){sparkAngle[i]=(float)(random.nextDouble()*Math.PI*2);sparkSpeed[i]=.25f+random.nextFloat()*.75f;sparkLife[i]=.28f+random.nextFloat()*.48f;}}
 void draw(Canvas c,float x,float y,float radius,float opacity,long now,long beat,int strength,int sparks){
   if(beat<=0||strength<=0||opacity<=0)return;if(beat!=lastBeat)spawn(beat);
   float age=(now-beat)/1000f;if(age<0||age>.8f)return;float power=strength/100f;
   float envelope=OrbBeat.smooth(age/.10f)*(1-OrbBeat.smooth((age-.12f)/.38f))*opacity*power;
   for(int i=0;i<angles.length;i++){float a=angles[i]+.13f*(float)Math.sin(age*7+seeds[i]);float len=radius*lengths[i]*envelope;float spread=radius*(.075f+.06f*envelope);
     int save=c.save();c.translate(x,y);c.rotate((float)Math.toDegrees(a));c.translate(radius*.88f,0);tongue.reset();tongue.moveTo(0,-spread);tongue.cubicTo(len*.22f,-spread*1.35f,len*.62f,spread*.3f,len,spread*.18f*(float)Math.sin(seeds[i]+age*9));tongue.cubicTo(len*.75f,spread*.35f,len*.30f,spread*1.2f,0,spread);tongue.close();
     p.setColor(0xffff6b22);p.setAlpha(Math.round(190*envelope));c.drawPath(tongue,p);c.scale(.65f,.55f);p.setColor(0xffffc45c);p.setAlpha(Math.round(175*envelope));c.drawPath(tongue,p);c.restoreToCount(save);
   }
   int count=Math.round(sparkAngle.length*Math.max(0,Math.min(100,sparks))/100f);
   for(int i=0;i<count;i++){float t=age/sparkLife[i];if(t<0||t>=1)continue;float a=sparkAngle[i],r=radius*(.97f+sparkSpeed[i]*age*1.05f*power);float px=x+(float)Math.cos(a)*r,py=y+(float)Math.sin(a)*r-radius*.12f*t*t;float alpha=(1-t)*opacity*power;
     p.setColor(i%3==0?0xffffe2a0:0xffff8c37);p.setAlpha(Math.round(200*alpha));c.drawCircle(px,py,Math.max(1,radius*(.009f+.012f*(1-t))),p);
   }p.setAlpha(255);
 }
}
