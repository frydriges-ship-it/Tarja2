package com.tarjamp.music;
import java.util.Locale;
final class MusePreset {
 final float zoom,rotation,warp,red,green,blue,alpha,scale;
 MusePreset(float z,float r,float w,float cr,float cg,float cb,float a,float s){zoom=clip(z,.4f,3);rotation=clip(r,-1,1);warp=clip(w,0,3);red=clip(cr,0,1);green=clip(cg,0,1);blue=clip(cb,0,1);alpha=clip(a,0,1);scale=clip(s,.1f,4);}
 static float clip(float x,float low,float high){return Float.isFinite(x)?Math.max(low,Math.min(high,x)):low;}
 static MusePreset defaults(){return new MusePreset(1,.12f,.8f,.55f,.42f,1,.85f,1);}
 static MusePreset parse(String raw){MusePreset p=defaults();float[] x={p.zoom,p.rotation,p.warp,p.red,p.green,p.blue,p.alpha,p.scale};String[] keys={"zoom","rot","warp","wave_r","wave_g","wave_b","wave_a","wave_scale"};for(String line:raw.split("\\r?\\n")){int at=line.indexOf('=');if(at<1)continue;String k=line.substring(0,at).trim().toLowerCase(Locale.ROOT);for(int i=0;i<keys.length;i++)if(k.equals(keys[i]))try{x[i]=Float.parseFloat(line.substring(at+1).trim());}catch(NumberFormatException ignored){}}return new MusePreset(x[0],x[1],x[2],x[3],x[4],x[5],x[6],x[7]);}
}
