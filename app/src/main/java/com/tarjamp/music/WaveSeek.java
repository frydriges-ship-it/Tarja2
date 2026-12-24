package com.tarjamp.music;
import android.content.Context;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.view.*;
import android.widget.SeekBar;
import java.nio.*;
final class WaveSeek extends SeekBar{
 final Paint paint=new Paint(3);final Path path=new Path();final int active,inactive;
 int playedColor,futureColor,barWidth=60,reflection=47,splitGap=2,windowSeconds=45,seekSensitivity=100,seekGesture=0,thumbSize=4;
 boolean overview=true,showThumb=true,waveStyle=true,pending=false,animate=true,tracking=false,playing=false,relative=false,moved=false;
 int behavior=-1,animationStrength=65;boolean previewClock=false;int mode=5,detail=120,scale=100,playDuration=0,startProgress=0;final SeekEngine timeline=new SeekEngine();long playbackId=-2;float[] peaks,previousPeaks;float peakBlend=1;NativeMotion.Handle peakMotion;float playPos,playSpeed=1,touchX;long playAt;float reveal=1;NativeMotion.Handle revealMotion;
 OnSeekBarChangeListener callback;Runnable cancelCallback;float touchWindow=1,touchStart=0,touchBase=0;boolean fullTouch;long seekHoldUntil;int seekTarget;
 WaveSeek(Context c,int a,int b){super(c);active=a;inactive=b;playedColor=a;futureColor=b;setPadding(0,0,0,0);setThumb(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));setProgressDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));setSplitTrack(false);setBackground(null);setContentDescription("Позиция воспроизведения");setMax(100000);}
 @Override public void setOnSeekBarChangeListener(OnSeekBarChangeListener l){callback=l;super.setOnSeekBarChangeListener(l);}
 void configure(int m,int d,int s,boolean anim){mode=Math.max(0,Math.min(12,m));detail=Math.max(40,Math.min(240,d));scale=s;animate=anim;invalidate();}
 void configureDesign(int style,int motionMode){mode=SeekDesign.renderer(style);behavior=SeekDesign.clamp(motionMode,2);waveStyle=true;invalidate();}
 boolean floating(){return behavior>=0?behavior==1:waveStyle&&(mode==4||mode==5||mode==8||mode==10);}
 boolean needsPeaks(){return waveStyle&&mode!=3&&mode!=6&&mode!=9;}
 @Override protected void onDetachedFromWindow(){if(tracking){tracking=false;timeline.cancel();if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);if(cancelCallback!=null)cancelCallback.run();}if(revealMotion!=null){revealMotion.cancel();revealMotion=null;}if(peakMotion!=null){peakMotion.cancel();peakMotion=null;}previousPeaks=null;peakBlend=1;super.onDetachedFromWindow();}
 void setPlayback(int position,int duration,boolean active,float speed){setPlayback(position,duration,active,speed,0);}
 long accessibilityProgressAt;
 void setPlayback(int position,int duration,boolean active,float speed,long id){
   long now=android.os.SystemClock.uptimeMillis();boolean changed=playbackId!=id||playDuration!=duration;
   if(!changed&&!active&&!playing&&!tracking&&playPos==position&&playSpeed==speed)return;
   boolean cancelled=timeline.update(id,position,duration,active,speed,now);
   playbackId=id;playDuration=duration;playPos=position;playAt=now;playing=active;playSpeed=speed;
   if(cancelled){tracking=false;moved=false;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);if(cancelCallback!=null)cancelCallback.run();}
   if(!tracking&&(changed||!active||now-accessibilityProgressAt>=2000)){accessibilityProgressAt=now;int value=Math.round(timeline.position(now)*getMax());if(getProgress()!=value)setProgress(value);}
   postInvalidateOnAnimation();
 }
 float touchFraction(float x){float inset=Math.max(9,thumbSize+3)*getResources().getDisplayMetrics().density;return (x-inset)/Math.max(1,getWidth()-2*inset);}
 float absoluteTouch(float x,float y){return SeekDesign.touch(touchFraction(x),touchStart,touchWindow);}
 void fromTouch(float f){int n=Math.round(Math.max(0,Math.min(1,f))*getMax());if(n!=getProgress()){setProgress(n);if(callback!=null)callback.onProgressChanged(this,n,true);}invalidate();}
 int lastDetent=-1;long lastDetentAt;
 void seekDetent(){if(!(getContext() instanceof MainActivity))return;MainActivity host=(MainActivity)getContext();if(!host.designFlag("seekHaptic",true))return;int bucket=(int)(playDuration*(double)getProgress()/Math.max(1,getMax())/1000);long now=android.os.SystemClock.uptimeMillis();if(bucket!=lastDetent&&now-lastDetentAt>=45){lastDetent=bucket;lastDetentAt=now;host.haptic(this,"seek");}}
 @Override public boolean onTouchEvent(MotionEvent e){
  if(!isEnabled()||getWidth()<=0||playDuration<=0)return false;int a=e.getActionMasked();float x=e.getX(),span=Math.max(1,getWidth()-2*Math.max(9,thumbSize+3)*getResources().getDisplayMetrics().density);
  switch(a){
   case MotionEvent.ACTION_DOWN:
    long now=android.os.SystemClock.uptimeMillis();touchBase=timeline.position(now);startProgress=Math.round(touchBase*getMax());setProgress(startProgress);
    fullTouch=!floating()||overview&&e.getY()>=getHeight()-18*getResources().getDisplayMetrics().density;touchWindow=fullTouch?1:SeekDesign.window(windowSeconds,playDuration);touchStart=fullTouch?0:SeekEngine.start(touchBase,touchWindow);relative=!fullTouch&&seekGesture!=1;timeline.begin(touchFraction(x),!fullTouch,windowSeconds,now);
    tracking=true;moved=false;lastDetent=(int)(playDuration*(double)startProgress/Math.max(1,getMax())/1000);touchX=x;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);if(callback!=null)callback.onStartTrackingTouch(this);if(!relative)fromTouch(timeline.drag(touchFraction(x),false,seekSensitivity));return true;
   case MotionEvent.ACTION_MOVE:
    if(!tracking)return false;if(Math.abs(x-touchX)>ViewConfiguration.get(getContext()).getScaledTouchSlop())moved=true;
    if(relative){if(moved)fromTouch(timeline.drag(touchFraction(x),true,seekSensitivity));}else fromTouch(timeline.drag(touchFraction(x),false,seekSensitivity));if(moved)seekDetent();return true;
   case MotionEvent.ACTION_UP:
    if(!tracking)return false;if(relative&&moved)fromTouch(timeline.drag(touchFraction(x),true,seekSensitivity));else if(!relative||!moved)fromTouch(timeline.drag(touchFraction(x),false,seekSensitivity));
    playPos=(float)(playDuration*(double)getProgress()/getMax());playAt=android.os.SystemClock.uptimeMillis();seekTarget=Math.round(playPos);seekHoldUntil=playAt+420;timeline.commit(getProgress()/(float)getMax(),playAt);tracking=false;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);if(callback!=null)callback.onStopTrackingTouch(this);if(!moved)performClick();return true;
   case MotionEvent.ACTION_CANCEL:
    if(!tracking)return true;tracking=false;seekHoldUntil=0;timeline.cancel();setProgress(startProgress);if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);if(cancelCallback!=null)cancelCallback.run();return true;
   default:return true;
  }
 }
 @Override public boolean performClick(){super.performClick();return true;}
 void setPending(boolean p){if(p&&pending&&peaks==null)return;pending=p;if(p){if(peakMotion!=null){peakMotion.cancel();peakMotion=null;}peaks=null;previousPeaks=null;peakBlend=1;}if(revealMotion!=null){revealMotion.cancel();revealMotion=null;}reveal=1;invalidate();}
 void setPartial(float[] data){if(data==null)return;installPeaks(data,true);pending=true;}
 void setPeaks(float[] data){setPeaks(data,false);}
 void setPeaks(float[] data,boolean anim){pending=false;if(data==peaks)return;installPeaks(data,anim||peaks!=null||data!=null);}
 void installPeaks(float[] data,boolean transition){
   if(peakMotion!=null){peakMotion.cancel();peakMotion=null;}
   float[] old=peaks;previousPeaks=null;peaks=data;reveal=1;peakBlend=1;
   if(data!=null&&animate&&transition){
     previousPeaks=old;peakBlend=0;
     peakMotion=NativeMotion.tweenFloat(0,1,190,p->{peakBlend=p;postInvalidateOnAnimation();},()->{previousPeaks=null;peakBlend=1;peakMotion=null;});
   }
   postInvalidateOnAnimation();
 }
 float sample(float[] values,float f){if(values==null||values.length==0)return .055f;float idx=Math.max(0,Math.min(1,f))*(values.length-1);int l=(int)idx,r=Math.min(values.length-1,l+1);return values[l]+(values[r]-values[l])*(idx-l);}
 float amplitude(float f){float current=sample(peaks,f);return peakBlend>=1?current:sample(previousPeaks,f)*(1-peakBlend)+current*peakBlend;}
 void ink(int color,int alpha){paint.setColor(color);paint.setAlpha(alpha);}
 boolean glassRail=false;

 // Separate low-profile transport rail and a visible pill-shaped cursor.
 void cursor(Canvas c,float x,float y,float density,float height,boolean waveform){float halfWidth=(waveform?Math.max(1.25f,thumbSize*.40f):Math.max(2.4f,thumbSize*.80f))*density;float halfHeight=Math.max(5*density,Math.min(height*.43f,(waveform?13:8)*density));if(tracking){ink(playedColor,38);c.drawRoundRect(x-halfWidth-3*density,y-halfHeight-3*density,x+halfWidth+3*density,y+halfHeight+3*density,6*density,6*density,paint);}ink(glassRail?Color.WHITE:playedColor,255);c.drawRoundRect(x-halfWidth,y-halfHeight,x+halfWidth,y+halfHeight,halfWidth,halfWidth,paint);}
 void rail(Canvas c,float l,float r,float y,float f,float density,boolean capsule,boolean thumb){paint.setStyle(Paint.Style.FILL);float height=(capsule?6:2.5f)*density;float x=l+(r-l)*Math.max(0,Math.min(1,f));ink(futureColor,80);c.drawRoundRect(l,y-height,r,y+height,height,height,paint);if(x>l){ink(playedColor,230);c.drawRoundRect(l,y-height,x,y+height,height,height,paint);if(glassRail&&x-l>2*density){ink(Color.WHITE,75);c.drawRoundRect(l,y-height,x,y-height+density,height,height,paint);}}if(thumb)cursor(c,x,y,density,height*5,false);}
 private final SeekRenderer renderer=new SeekRenderer();
 @Override protected synchronized void onDraw(Canvas c){
   long now=android.os.SystemClock.uptimeMillis();float position=tracking||playDuration<=0?getProgress()/(float)Math.max(1,getMax()):timeline.position(now);
   if(previewClock&&!tracking&&playDuration>0){float cycle=(now%28000L)/14000f;position=.18f+(cycle<=1?cycle:2-cycle)*.60f;}
   renderer.draw(c,this,position,now);
   if(!GlassLens.capturing&&isShown()&&getWindowVisibility()==VISIBLE&&(playing||previewClock)&&!tracking)postInvalidateOnAnimation();
 }
    interface Partial{void accept(float[] data);} static float[] decode(Context c,Uri uri,long duration){return decode(c,uri,duration,null);} static float[] decode(Context c,Uri uri,long duration,Partial partial){if(duration<=0||duration>30*60*1000L)return null;MediaExtractor ex=new MediaExtractor();MediaCodec codec=null;boolean started=false;float[] peaks=new float[1200];double[] energy=new double[1200];long[] samples=new long[1200];try{ex.setDataSource(c,uri,null);MediaFormat fmt=null;for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("audio/")){ex.selectTrack(i);fmt=f;break;}}if(fmt==null)return null;codec=MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));fmt.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT);codec.configure(fmt,null,null,0);codec.start();started=true;boolean inputDone=false,outputDone=false;MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long deadline=android.os.SystemClock.elapsedRealtime()+25000;int pcm=AudioFormat.ENCODING_PCM_16BIT;long nextPreview=android.os.SystemClock.elapsedRealtime()+120;
      while(!outputDone&&!Thread.currentThread().isInterrupted()&&android.os.SystemClock.elapsedRealtime()<deadline){if(!inputDone){int in=codec.dequeueInputBuffer(5000);if(in>=0){ByteBuffer b=codec.getInputBuffer(in);if(b==null)return null;b.clear();int n=ex.readSampleData(b,0);if(n<0){codec.queueInputBuffer(in,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true;}else{codec.queueInputBuffer(in,0,n,ex.getSampleTime(),0);ex.advance();}}}int out=codec.dequeueOutputBuffer(info,5000);if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat o=codec.getOutputFormat();if(o.containsKey(MediaFormat.KEY_PCM_ENCODING))pcm=o.getInteger(MediaFormat.KEY_PCM_ENCODING);}else if(out>=0){ByteBuffer b=codec.getOutputBuffer(out);if(b!=null&&info.size>0){b.order(ByteOrder.nativeOrder());int end=Math.min(b.capacity(),info.offset+info.size),bin=(int)Math.max(0,Math.min(1199,info.presentationTimeUs*1200/(duration*1000L)));if(pcm==AudioFormat.ENCODING_PCM_FLOAT){for(int k=info.offset;k+3<end;k+=16){float v=b.getFloat(k);if(Float.isFinite(v)){energy[bin]+=v*v;samples[bin]++;}}}else if(pcm==AudioFormat.ENCODING_PCM_16BIT){for(int k=info.offset;k+1<end;k+=8){float v=b.getShort(k)/32768f;energy[bin]+=v*v;samples[bin]++;}}else return null;}outputDone=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;codec.releaseOutputBuffer(out,false);if(partial!=null&&android.os.SystemClock.elapsedRealtime()>=nextPreview&&!outputDone){nextPreview=android.os.SystemClock.elapsedRealtime()+220;float[] preview=new float[1200];float maxPreview=0;for(int i=0;i<preview.length;i++){preview[i]=samples[i]==0?0:(float)Math.sqrt(energy[i]/samples[i]);maxPreview=Math.max(maxPreview,preview[i]);}if(maxPreview>0){for(int i=0;i<preview.length;i++)preview[i]=Math.min(1,preview[i]/maxPreview);partial.accept(preview);}}}}
      if(!outputDone||Thread.currentThread().isInterrupted())return null;float max=0;for(int i=0;i<peaks.length;i++){peaks[i]=samples[i]==0?0:(float)Math.sqrt(energy[i]/samples[i]);max=Math.max(max,peaks[i]);}if(max<=0)return null;for(int i=0;i<peaks.length;i++)peaks[i]=Math.min(1f,peaks[i]/max);return peaks;
    }catch(Exception e){return null;}finally{if(codec!=null){if(started)try{codec.stop();}catch(Exception ignored){}try{codec.release();}catch(Exception ignored){}}try{ex.release();}catch(Exception ignored){}}}
}