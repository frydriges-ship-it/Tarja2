package com.tarjamp.music;
/** Adaptive bass onset envelope. The glow has a bounded rate and smooth attack/release. */
final class OrbBeat {
 float level,baseline,previous,pulse,glow;long last,beatAt;boolean primed;
 void reset(){level=baseline=previous=pulse=glow=0;last=beatAt=0;primed=false;}
 void update(long now,float bass,int sensitivity){
   float dt=last==0?.05f:Math.max(.001f,Math.min(.2f,(now-last)/1000f));last=now;
   bass=Float.isFinite(bass)?Math.max(0,Math.min(1,bass)):0;
   if(!primed){baseline=bass;previous=bass;primed=true;}
   float s=Math.max(0,Math.min(1,sensitivity/100f));float threshold=.13f-.085f*s;
   boolean onset=bass>.045f&&bass>baseline*(1.34f-.19f*s)+threshold*.18f&&bass-previous>threshold;
   if(onset&&(beatAt==0||now-beatAt>=420)){beatAt=now;}
   baseline+=(bass-baseline)*(1-(float)Math.exp(-dt/1.1f));
   level+=(bass-level)*(1-(float)Math.exp(-dt/(bass>level?.055f:.22f)));
   previous=bass;
   float age=beatAt==0?100:(now-beatAt)/1000f;
   pulse=age<.09f?smooth(age/.09f):1-smooth((age-.09f)/.32f);
   glow=age<.11f?smooth(age/.11f):1-smooth((age-.11f)/.34f);
 }
 static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
}
