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
 int behavior=-1,animationStrength=65;boolean previewClock=false;int mode=5,detail=120,scale=100,playDuration=0,startProgress=0;final PlaybackClock clock=new PlaybackClock();long playbackId=-2;float[] peaks,previousPeaks;float peakBlend=1;NativeMotion.Handle peakMotion;float playPos,playSpeed=1,touchX;long playAt;float reveal=1;NativeMotion.Handle revealMotion;
 OnSeekBarChangeListener callback;Runnable cancelCallback;float touchWindow=1,touchStart=0,touchBase=0;boolean fullTouch;long seekHoldUntil;int seekTarget;
 WaveSeek(Context c,int a,int b){super(c);active=a;inactive=b;playedColor=a;futureColor=b;setPadding(0,0,0,0);setThumb(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));setProgressDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));setSplitTrack(false);setBackground(null);setContentDescription("Позиция воспроизведения");setMax(100000);}
 @Override public void setOnSeekBarChangeListener(OnSeekBarChangeListener l){callback=l;super.setOnSeekBarChangeListener(l);}
 void configure(int m,int d,int s,boolean anim){mode=Math.max(0,Math.min(12,m));detail=Math.max(40,Math.min(240,d));scale=s;animate=anim;invalidate();}
 void configureDesign(int style,int motionMode){mode=SeekDesign.renderer(style);behavior=SeekDesign.clamp(motionMode,2);waveStyle=true;invalidate();}
 boolean floating(){return behavior>=0?behavior==1:waveStyle&&(mode==4||mode==5||mode==8||mode==10);}
 boolean needsPeaks(){return waveStyle&&mode!=3&&mode!=6&&mode!=9;}
 @Override protected void onDetachedFromWindow(){if(tracking){tracking=false;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);if(cancelCallback!=null)cancelCallback.run();}if(revealMotion!=null){revealMotion.cancel();revealMotion=null;}if(peakMotion!=null){peakMotion.cancel();peakMotion=null;}previousPeaks=null;peakBlend=1;super.onDetachedFromWindow();}
 void setPlayback(int position,int duration,boolean active,float speed){setPlayback(position,duration,active,speed,0);}
 void setPlayback(int position,int duration,boolean active,float speed,long id){
   long now=android.os.SystemClock.uptimeMillis();boolean changed=playbackId!=id||playDuration!=duration;
   if(!changed&&!active&&!playing&&!tracking&&playPos==position&&playSpeed==speed)return;
   boolean cancelled=changed&&tracking;
   if(changed){seekHoldUntil=0;tracking=false;moved=false;}
   if(!changed&&active==playing&&now<seekHoldUntil&&Math.abs(position-seekTarget)>350)return;
   seekHoldUntil=0;playbackId=id;playPos=position;playDuration=duration;playAt=now;playing=active;playSpeed=speed;
   if(!tracking){clock.update(id,position,duration,active,speed,now,changed);int value=duration>0?Math.round(position*(float)getMax()/duration):0;if(getProgress()!=value)setProgress(value);}
   if(cancelled){if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);if(cancelCallback!=null)post(()->{if(!tracking)cancelCallback.run();});}
   invalidate();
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
    long now=android.os.SystemClock.uptimeMillis();touchBase=clock.fraction(now);startProgress=Math.round(touchBase*getMax());setProgress(startProgress);
    fullTouch=!floating()||overview&&e.getY()>=getHeight()-18*getResources().getDisplayMetrics().density;touchWindow=fullTouch?1:SeekDesign.window(windowSeconds,playDuration);touchStart=fullTouch?0:SeekDesign.start(touchBase,touchWindow);relative=!fullTouch&&seekGesture!=1;
    tracking=true;moved=false;lastDetent=(int)(playDuration*(double)startProgress/Math.max(1,getMax())/1000);touchX=x;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);if(callback!=null)callback.onStartTrackingTouch(this);if(!relative)fromTouch(absoluteTouch(x,e.getY()));return true;
   case MotionEvent.ACTION_MOVE:
    if(!tracking)return false;if(Math.abs(x-touchX)>ViewConfiguration.get(getContext()).getScaledTouchSlop())moved=true;
    if(relative){if(moved)fromTouch(SeekDesign.drag(touchBase,(touchX-x)/span,touchWindow,seekSensitivity));}else fromTouch(absoluteTouch(x,e.getY()));if(moved)seekDetent();return true;
   case MotionEvent.ACTION_UP:
    if(!tracking)return false;if(relative&&moved)fromTouch(SeekDesign.drag(touchBase,(touchX-x)/span,touchWindow,seekSensitivity));else if(!relative||!moved)fromTouch(absoluteTouch(x,e.getY()));
    playPos=(float)(playDuration*(double)getProgress()/getMax());playAt=android.os.SystemClock.uptimeMillis();seekTarget=Math.round(playPos);seekHoldUntil=playAt+420;clock.update(playbackId,seekTarget,playDuration,playing,playSpeed,playAt,true);tracking=false;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);if(callback!=null)callback.onStopTrackingTouch(this);if(!moved)performClick();return true;
   case MotionEvent.ACTION_CANCEL:
    if(!tracking)return true;tracking=false;seekHoldUntil=0;clock.update(playbackId,(int)Math.round(playDuration*(double)startProgress/getMax()),playDuration,playing,playSpeed,android.os.SystemClock.uptimeMillis(),true);setProgress(startProgress);if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);if(cancelCallback!=null)cancelCallback.run();return true;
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
 @Override protected synchronized void onDraw(Canvas c){float density=getResources().getDisplayMetrics().density,w=getWidth(),h=getHeight(),f=getProgress()/(float)Math.max(1,getMax());if(w<=0||h<=0)return;long now=android.os.SystemClock.uptimeMillis();float pos=tracking||playDuration<=0?f:clock.fraction(now);if(previewClock&&!tracking&&playDuration>0){float cycle=(now%28000L)/14000f;pos=.18f+(cycle<=1?cycle:2-cycle)*.60f;}paint.setStrokeCap(Paint.Cap.ROUND);paint.setStyle(Paint.Style.FILL);float left=Math.max(9,thumbSize+3)*density,right=w-left,span=Math.max(1,right-left);
 boolean floatMode=floating();float window=SeekDesign.window(windowSeconds,playDuration),windowStart=floatMode?(tracking&&!relative&&!fullTouch?touchStart:SeekDesign.start(pos,window)):0,cursorFraction=floatMode?SeekDesign.local(pos,windowStart,window):pos;float drawH=floatMode&&overview?Math.max(h*.40f,h-21*density):h,center=drawH*.5f;
 if(!waveStyle||mode==3||mode==6){rail(c,left,right,center,cursorFraction,density,mode==6,showThumb);if(floatMode&&behavior>=0){float interval=span/10f,offset=(windowStart/Math.max(.0001f,window)*span)%interval;for(float x=left-offset;x<right;x+=interval){if(x<left)continue;ink(futureColor,125);paint.setStrokeWidth(density);c.drawLine(x,center-9*density,x,center-6*density,paint);}}}
 else if(mode==9){int n=Math.max(10,Math.min(60,(int)(span/(5*density))));for(int i=0;i<n;i++){float local=i/(float)(n-1),at=floatMode?windowStart+local*window:local;float shift=floatMode&&behavior>=0?((windowStart/window*span)%(span/(n-1))):0,x=left+span*local-shift;if(x<left||x>right)continue;ink(at<=pos?playedColor:futureColor,at<=pos?255:105);float radius=(at<=pos?1.8f:1.15f)*density;if(behavior==2&&animate&&(playing||previewClock)&&!tracking)radius*=1f+animationStrength/100f*.60f*(float)Math.sin(now*.006+i*.3);c.drawCircle(x,center,radius,paint);}if(showThumb)cursor(c,left+span*cursorFraction,center,density,drawH,true);}
 else{int n=Math.max(20,Math.min(detail,(int)(span/(2.4f*density))));float step=span/n;float cursor=left+span*cursorFraction;float sampleStep=floatMode?window/n:1f/n;float first=floatMode?(float)Math.floor(windowStart/sampleStep)*sampleStep+sampleStep*.5f:sampleStep*.5f;float revealK=reveal;boolean split=mode==5||mode==7,contour=mode==2||mode==8,filled=mode==11;paint.setStrokeWidth(Math.max(density,step*barWidth/100f));path.reset();boolean begun=false;float lastX=left;
 for(int i=0;i<n+1;i++){float at=first+i*sampleStep,x=floatMode?left+(at-windowStart)/window*span:left+(i+.5f)*step;if(at<0||at>1||x<left||x>right)continue;float amp=amplitude(at),y=Math.max(1.2f*density,Math.min(drawH*.39f,(float)Math.pow(amp,.72)*drawH*.39f*scale/100f))*revealK;if(behavior==2&&animate&&(playing||previewClock)&&!tracking&&peaks!=null)y*=1f+animationStrength/100f*.42f*(float)Math.sin(now*.006+i*.22);y=Math.min(y,drawH*.47f);boolean passed=at<=pos;
 if(contour||filled){float top=center-y;if(!begun){if(filled){path.moveTo(x,center);path.lineTo(x,top);}else path.moveTo(x,top);begun=true;}else path.lineTo(x,top);lastX=x;}
 else{ink(passed?playedColor:futureColor,passed?255:110);if(split){float gap=Math.min(center*.4f,splitGap*density);c.drawLine(x,Math.max(0,center-gap-y),x,center-gap,paint);paint.setAlpha(Math.round((passed?255:110)*reflection/100f));c.drawLine(x,center+gap,x,Math.min(drawH,center+gap+y*.78f),paint);}else if(mode==10){float bar=Math.max(2*density,step*barWidth/100f),height=Math.max(2*density,y*.70f);c.drawRoundRect(x-bar/2,center-height,x+bar/2,center+height,bar/2,bar/2,paint);}else if(mode==1)c.drawLine(x,Math.max(0,drawH*.91f-y*1.8f),x,drawH*.91f,paint);else c.drawLine(x,center-y,x,center+y,paint);}}
 if(contour||filled){if(filled&&begun){path.lineTo(lastX,center);path.close();}paint.setStyle(filled?Paint.Style.FILL:Paint.Style.STROKE);paint.setStrokeWidth(1.8f*density);ink(futureColor,115);c.drawPath(path,paint);c.save();c.clipRect(0,0,cursor,drawH);ink(playedColor,245);c.drawPath(path,paint);c.restore();paint.setStyle(Paint.Style.FILL);}
 if(showThumb)cursor(c,cursor,center,density,drawH,true);}
 if(floatMode&&overview){float y=h-8*density;rail(c,left,right,y,pos,density,false,false);if(showThumb)cursor(c,left+span*pos,y,density,12*density,false);}paint.setAlpha(255);if(!GlassLens.capturing&&isShown()&&getWindowVisibility()==VISIBLE&&(playing||previewClock)&&!tracking){if(animate)postInvalidateOnAnimation();else postInvalidateDelayed(33);}}
    interface Partial{void accept(float[] data);} static float[] decode(Context c,Uri uri,long duration){return decode(c,uri,duration,null);} static float[] decode(Context c,Uri uri,long duration,Partial partial){if(duration<=0||duration>30*60*1000L)return null;MediaExtractor ex=new MediaExtractor();MediaCodec codec=null;boolean started=false;float[] peaks=new float[1200];double[] energy=new double[1200];long[] samples=new long[1200];try{ex.setDataSource(c,uri,null);MediaFormat fmt=null;for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("audio/")){ex.selectTrack(i);fmt=f;break;}}if(fmt==null)return null;codec=MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));fmt.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT);codec.configure(fmt,null,null,0);codec.start();started=true;boolean inputDone=false,outputDone=false;MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long deadline=android.os.SystemClock.elapsedRealtime()+25000;int pcm=AudioFormat.ENCODING_PCM_16BIT;long nextPreview=android.os.SystemClock.elapsedRealtime()+120;
      while(!outputDone&&!Thread.currentThread().isInterrupted()&&android.os.SystemClock.elapsedRealtime()<deadline){if(!inputDone){int in=codec.dequeueInputBuffer(5000);if(in>=0){ByteBuffer b=codec.getInputBuffer(in);if(b==null)return null;b.clear();int n=ex.readSampleData(b,0);if(n<0){codec.queueInputBuffer(in,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true;}else{codec.queueInputBuffer(in,0,n,ex.getSampleTime(),0);ex.advance();}}}int out=codec.dequeueOutputBuffer(info,5000);if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat o=codec.getOutputFormat();if(o.containsKey(MediaFormat.KEY_PCM_ENCODING))pcm=o.getInteger(MediaFormat.KEY_PCM_ENCODING);}else if(out>=0){ByteBuffer b=codec.getOutputBuffer(out);if(b!=null&&info.size>0){b.order(ByteOrder.nativeOrder());int end=Math.min(b.capacity(),info.offset+info.size),bin=(int)Math.max(0,Math.min(1199,info.presentationTimeUs*1200/(duration*1000L)));if(pcm==AudioFormat.ENCODING_PCM_FLOAT){for(int k=info.offset;k+3<end;k+=16){float v=b.getFloat(k);if(Float.isFinite(v)){energy[bin]+=v*v;samples[bin]++;}}}else if(pcm==AudioFormat.ENCODING_PCM_16BIT){for(int k=info.offset;k+1<end;k+=8){float v=b.getShort(k)/32768f;energy[bin]+=v*v;samples[bin]++;}}else return null;}outputDone=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;codec.releaseOutputBuffer(out,false);if(partial!=null&&android.os.SystemClock.elapsedRealtime()>=nextPreview&&!outputDone){nextPreview=android.os.SystemClock.elapsedRealtime()+220;float[] preview=new float[1200];float maxPreview=0;for(int i=0;i<preview.length;i++){preview[i]=samples[i]==0?0:(float)Math.sqrt(energy[i]/samples[i]);maxPreview=Math.max(maxPreview,preview[i]);}if(maxPreview>0){for(int i=0;i<preview.length;i++)preview[i]=Math.min(1,preview[i]/maxPreview);partial.accept(preview);}}}}
      if(!outputDone||Thread.currentThread().isInterrupted())return null;float max=0;for(int i=0;i<peaks.length;i++){peaks[i]=samples[i]==0?0:(float)Math.sqrt(energy[i]/samples[i]);max=Math.max(max,peaks[i]);}if(max<=0)return null;for(int i=0;i<peaks.length;i++)peaks[i]=Math.min(1f,peaks[i]/max);return peaks;
    }catch(Exception e){return null;}finally{if(codec!=null){if(started)try{codec.stop();}catch(Exception ignored){}try{codec.release();}catch(Exception ignored){}}try{ex.release();}catch(Exception ignored){}}}
}