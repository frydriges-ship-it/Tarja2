package com.tarjamp.music;

/** The transport timeline owns playback prediction, seek transaction and viewport.
 * No Android widgets, layout passes or audio reads are involved. */
final class SeekEngine {
 private long track=Long.MIN_VALUE,anchorAt,holdUntil,startUntil;
 private int duration,seekTarget;
 private double anchor;
 private float speed=1f,dragPosition,dragBase,dragOrigin,dragStart,dragWindow;
 private boolean playing,dragging;
 static float clamp(float p){return Math.max(0,Math.min(1,p));}
 int duration(){return duration;}
 boolean dragging(){return dragging;}
 float position(long now){return dragging?dragPosition:duration<=0?0:clamp((float)(milliseconds(now)/duration));}
 private double milliseconds(long now){return Math.max(0,Math.min(duration,anchor+(playing?Math.max(0,now-anchorAt)*speed:0)));}
 boolean update(long id,int ms,int length,boolean active,float rate,long now){
   length=Math.max(0,length);ms=Math.max(0,Math.min(length,ms));
   boolean newTrack=id!=track;boolean changed=newTrack||length!=duration;boolean cancelled=changed&&dragging;if(newTrack)startUntil=now+1800;
   if(changed){dragging=false;holdUntil=0;}
   if(!changed&&now<holdUntil&&Math.abs(ms-seekTarget)>350&&active==playing)return false;
   holdUntil=0;double predicted=milliseconds(now);
   boolean starting=!newTrack&&now<startUntil;boolean snap=newTrack||(!starting&&(changed||active!=playing||Math.abs(rate-speed)>.001f||Math.abs(predicted-ms)>400));
   track=id;duration=length;playing=active&&(now>=startUntil||ms>0||(!newTrack&&predicted>0));speed=Math.max(.1f,rate);anchorAt=now;
   // Correct small audio-clock errors without backwards steps during playback.
   anchor=snap||(!active&&!starting)?ms:Math.min(length,Math.max(predicted,ms>predicted+400?ms:predicted+(ms-predicted)*.18));
   return cancelled;
 }
 void begin(float x,boolean moving,int seconds,long now){dragPosition=position(now);dragBase=dragPosition;dragOrigin=x;dragWindow=moving?window(seconds,duration):1;dragStart=moving?start(dragPosition,dragWindow):0f;dragging=true;}
 float drag(float x,boolean relative,int sensitivity){if(!dragging)return dragPosition;
   dragPosition=relative?clamp(dragBase+(dragOrigin-x)*dragWindow*Math.max(.25f,Math.min(2,sensitivity/100f))):clamp(dragStart+clamp(x)*dragWindow);
   return dragPosition;
 }
 int commit(float fraction,long now){dragging=false;seekTarget=Math.round(clamp(fraction)*duration);anchor=seekTarget;anchorAt=now;holdUntil=now+650;return seekTarget;}
 void cancel(){dragging=false;}
 static float window(int seconds,int duration){return Math.max(.025f,Math.min(1,seconds*1000f/Math.max(1,duration)));}
 static float start(float p,float w){return clamp(p)-w*.5f;}
 static float local(float p,float start,float window){return clamp((p-start)/Math.max(.0001f,window));}
}
