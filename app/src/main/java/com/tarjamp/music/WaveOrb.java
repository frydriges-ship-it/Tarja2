package com.tarjamp.music;
import android.content.Context;import android.graphics.*;import android.os.SystemClock;import android.view.View;
/** Shared shape for the idle Play and the playing artist portrait. */
final class WaveOrb extends View{
 final Paint paint=new Paint(3);final Path contour=new Path(),triangle=new Path();final RectF dst=new RectF();final int tint;final boolean animated;long start=SystemClock.uptimeMillis();boolean loading,showPortrait;float morph=0,photoMix=1;Bitmap portrait,oldPortrait;String artistKey="";NativeMotion.Handle transition,photoTransition;final CornerPathEffect rounding=new CornerPathEffect(4);int morphDuration=600,portraitDuration=1200,deformation=100,deformSpeed=55;
 int form;boolean glass;final Paint rimPaint=new Paint(3);LinearGradient glassRim;float rimRadius=-1;
 boolean musicReactive=true,glowEnabled=true,pulseGlow=false,demo=false,audioPlaying;int musicStrength=50,sensitivity=55,glowStrength=40,glowColor=tintFallback(),glowExtent=55;int artistMotion=75,fireStrength=60,sparkStrength=60;boolean fireEnabled=false,sparkEnabled=true;final OrbFlame fire=new OrbFlame();float contentScale=1;long lastSample;final OrbBeat beat=new OrbBeat();java.nio.ByteBuffer fft;RadialGradient halo;int haloColor;final Paint light=new Paint(3);final RectF glowRect=new RectF();final RectF photoBounds=new RectF();int photoGeneration,morphGeneration;
 // The orb shares the original organic contour and photo morph. Its
 // material is a reusable unit-radius shader stack, not a flat painted disc.
 final Paint material=new Paint(3),specular=new Paint(3),shade=new Paint(3);
 final Matrix orbMatrix=new Matrix(),rimMatrix=new Matrix();
 RadialGradient volume,innerShade;SweepGradient bevel;int materialColor;
 void materialFor(int color,float x,float y,float radius,float phase){
    if(volume==null||materialColor!=color){
      materialColor=color;
      int bright=blend(color,Color.WHITE,.64f),deep=blend(color,0xff121320,.68f);
      volume=new RadialGradient(-.33f,-.41f,1.58f,new int[]{bright,color,blend(color,deep,.45f),deep},new float[]{0,.35f,.72f,1},Shader.TileMode.CLAMP);
      innerShade=new RadialGradient(-.16f,-.18f,1.25f,new int[]{0x00ffffff,0x00ffffff,0x16101422,0xbb080b14},new float[]{0,.46f,.78f,1},Shader.TileMode.CLAMP);
      bevel=new SweepGradient(0,0,new int[]{0x20ffffff,0xa0ffffff,0x23ffffff,0xb030344e,0x35ffffff,0xd4ffffff,0x20ffffff},new float[]{0,.14f,.29f,.48f,.64f,.83f,1});
    }
    orbMatrix.reset();orbMatrix.setScale(radius,radius);orbMatrix.postTranslate(x,y);
    volume.setLocalMatrix(orbMatrix);innerShade.setLocalMatrix(orbMatrix);
    rimMatrix.reset();rimMatrix.setRotate(-28f+phase);rimMatrix.postTranslate(x,y);bevel.setLocalMatrix(rimMatrix);
 }
 static int blend(int a,int b,float f){return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));}
 static int tintFallback(){return 0xffc7baff;}
 float activity=0;NativeMotion.Handle activityMotion;
 void setAudioPlaying(boolean p){
    if(audioPlaying==p)return;
    audioPlaying=p;setContentDescription(p&&showPortrait?"Пауза":"Воспроизвести ЦУНАМИ");
    if(activityMotion!=null)activityMotion.cancel();
    float target=p?1f:0f;
    if(animated)activityMotion=NativeMotion.tweenFloat(activity,target,p?420:1100,v->{activity=v;invalidate();},()->{activity=target;activityMotion=null;invalidate();});
    else activity=target;
    lastSample=0;invalidate();
 }
 boolean needsMargin(){return glowEnabled||fireEnabled;}
 void readBeat(long now){if(!animated||(!musicReactive&&!glowEnabled&&!fireEnabled)){beat.reset();return;}if(!audioPlaying){beat.update(now,0,sensitivity);return;}if(lastSample!=0&&now-lastSample<45)return;lastSample=now;float bass=0;if(demo){float cycle=(now%600)/600f;bass=.08f+.65f*(float)Math.exp(-cycle*13f);}else if(getContext() instanceof MainActivity){MainActivity h=(MainActivity)getContext();BassEngine e=h.service==null?null:h.service.bassEngine;if(e!=null){if(fft==null)fft=java.nio.ByteBuffer.allocateDirect(4096).order(java.nio.ByteOrder.nativeOrder());if(e.visualData(fft,true)){float sum=0;for(int i=2;i<=10;i++){float value=fft.getFloat(i*4);if(Float.isFinite(value))sum+=Math.max(0,value)*Math.max(0,value);}bass=Math.min(1,(float)Math.sqrt(Math.sqrt(sum))*1.65f);}}}beat.update(now,bass,sensitivity);}
 void glow(Canvas c,float x,float y,float rad,float f,long now){
   if(!glowEnabled||f<=0||glowStrength<=0)return;
   float reaction=animated&&musicReactive?activity*musicStrength/100f:0;
   float energy=reaction*beat.level,impulse=reaction*beat.pulse;
   float power=glowStrength/100f;
   float alpha=f*power*(.66f+.48f*energy+(pulseGlow?.46f:.20f)*impulse);
   float outer=rad*(1.16f+.28f*glowExtent/100f+.60f*energy+.40f*impulse);
   float flames=animated&&fireEnabled?activity*fireStrength/100f*beat.glow:0;
   float limit=Math.max(rad,Math.min(x,y)-2);
   fire.drawField(c,x,y,rad,outer,limit,Math.min(.92f,alpha),glowColor,flames,now,beat.beatAt,fireEnabled&&sparkEnabled?Math.round(activity*sparkStrength):0);
 }
 WaveOrb(Context c,int tint,boolean motion){super(c);this.tint=tint;animated=motion;setClickable(true);setFocusable(true);setContentDescription("Воспроизвести ЦУНАМИ");}
 void setLoading(boolean l){if(loading!=l){loading=l;invalidate();}}
 void setPortrait(Bitmap b){if(b==portrait)return;final int generation=++photoGeneration;if(photoTransition!=null){photoTransition.cancel();photoTransition=null;}oldPortrait=b==null?null:portrait;portrait=b;photoMix=animated&&oldPortrait!=null?0:1;if(photoMix<1)photoTransition=NativeMotion.tweenFloat(0,1,Math.min(650,portraitDuration),f->{if(generation!=photoGeneration)return;photoMix=f;invalidate();},()->{if(generation!=photoGeneration)return;photoMix=1;oldPortrait=null;photoTransition=null;invalidate();});else oldPortrait=null;invalidate();}
 void showArtist(boolean yes){if(showPortrait==yes)return;showPortrait=yes;final int generation=++morphGeneration;if(transition!=null){transition.cancel();transition=null;}float target=yes?1:0;setContentDescription(yes&&audioPlaying?"Пауза":"Воспроизвести ЦУНАМИ");if(animated){transition=NativeMotion.tweenFloat(morph,target,morphDuration,f->{if(generation!=morphGeneration)return;morph=Math.max(0,Math.min(1,f));invalidate();},()->{if(generation!=morphGeneration)return;morph=target;transition=null;invalidate();});}else{morph=target;invalidate();}}
 void image(Canvas c,Bitmap b,float alpha,float x,float y,float r){if(b==null||b.isRecycled()||alpha<=0)return;float scale=Math.max(2*r/b.getWidth(),2*r/b.getHeight()),w=b.getWidth()*scale,h=b.getHeight()*scale;dst.set(x-w/2,y-h/2,x+w/2,y+h/2);paint.setAlpha(Math.round(alpha*255));c.drawBitmap(b,null,dst,paint);paint.setAlpha(255);}
 @Override protected void onDraw(Canvas c){long now=SystemClock.uptimeMillis();boolean capture=GlassLens.capturing;if(!capture)readBeat(now);float x=getWidth()*.5f,y=getHeight()*.5f,r=Math.min(x,y)*contentScale,t=animated?(now-start)/1000f*deformSpeed/55f:0;if(r<=0)return;float f=OrbBeat.smooth(morph),musicScale=animated&&musicReactive?activity*beat.level*musicStrength/100f*.055f:0,rad=r*(.91f+.09f*f)*(1+f*musicScale);if(!capture)glow(c,x,y,rad,.48f+.52f*f,now);contour.reset();for(int i=0;i<=72;i++){double a=i*Math.PI*2/72;float organic=.085f*(float)Math.sin(a*3+t*1.1)+.055f*(float)Math.cos(a*2-t*.83)+.025f*(float)Math.sin(a*4+t*.6);float drift=animated?f*artistMotion/100f*(.48f+.64f*activity):0;float mod=1+((1-f)*(1-f)*deformation/100f+drift)*organic;if(form==1)mod=1;
 if(form==2)mod=.91f+.08f*(float)Math.cos(6*a+t*1.35);
 if(form==3)mod=.86f/(float)Math.pow(Math.pow(Math.cos(a),4)+Math.pow(Math.sin(a),4),.25);
 float px=x+(float)Math.cos(a)*rad*mod,py=y+(float)Math.sin(a)*rad*mod;if(i==0)contour.moveTo(px,py);else contour.lineTo(px,py);}contour.close();
 materialFor(blend(0xff171c27,glowColor,.24f),x,y,rad,animated?4f*(float)Math.sin(t*.19):0);
 material.setShader(volume);material.setAlpha(glass?180:255);c.drawPath(contour,material);material.setShader(null);material.setAlpha(255);
 if(f>0||portrait!=null){int saved=c.save();c.clipPath(contour);float imageRadius=rad*(1+.12f*(1-f)*deformation/100f+.10f*f*artistMotion/100f);float artOpacity=.94f+.06f*f;image(c,oldPortrait,artOpacity*(1-photoMix),x,y,imageRadius);image(c,portrait,artOpacity*(oldPortrait==null?1:photoMix),x,y,imageRadius);if(f<1){paint.setColor(Color.BLACK);paint.setAlpha(Math.round(40*(1-f)));c.drawPath(contour,paint);paint.setAlpha(255);}shade.setShader(innerShade);shade.setAlpha(Math.round(180*f));c.drawPath(contour,shade);shade.setShader(null);shade.setAlpha(255);c.restoreToCount(saved);}
 if(!capture){float px=getResources().getDisplayMetrics().density;specular.setStyle(Paint.Style.STROKE);specular.setShader(bevel);specular.setStrokeWidth(Math.max(1,px*(glass?2.1f:1.55f)));specular.setAlpha(220);c.drawPath(contour,specular);specular.setShader(null);specular.setAlpha(255);specular.setStyle(Paint.Style.FILL);}
 if(f<1){float fade=1-f,rr=rad*.26f;paint.setColor(0xff11151f);paint.setAlpha(Math.round(180*fade));c.drawCircle(x,y,rr,paint);paint.setColor(Color.WHITE);paint.setAlpha(Math.round(255*fade));if(loading){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(2,r*.018f));paint.setStrokeCap(Paint.Cap.ROUND);c.drawArc(x-rr*.53f,y-rr*.53f,x+rr*.53f,y+rr*.53f,t*170,230,false,paint);paint.setStyle(Paint.Style.FILL);}else{triangle.reset();triangle.moveTo(x-rr*.22f,y-rr*.44f);triangle.lineTo(x+rr*.48f,y);triangle.lineTo(x-rr*.22f,y+rr*.44f);triangle.close();paint.setPathEffect(rounding);c.drawPath(triangle,paint);paint.setPathEffect(null);}}paint.setAlpha(255);
 if(f>.85f&&activity<.99f&&!loading){float rr=rad*.35f;paint.setColor(0xe5101420);paint.setAlpha(Math.round(215*(1-activity)));c.drawCircle(x,y,rr,paint);paint.setColor(Color.WHITE);paint.setAlpha(Math.round(255*(1-activity)));triangle.reset();triangle.moveTo(x-rr*.28f,y-rr*.45f);triangle.lineTo(x+rr*.46f,y);triangle.lineTo(x-rr*.28f,y+rr*.45f);triangle.close();c.drawPath(triangle,paint);paint.setAlpha(255);}
 if(!capture&&animated&&!(getContext() instanceof MainActivity&&((MainActivity)getContext()).screenAnimating)&&isShown()&&getWindowVisibility()==VISIBLE&&(f<1||loading||activityMotion!=null||artistMotion>0||audioPlaying&&(musicReactive||glowEnabled||fireEnabled))){if(audioPlaying||activityMotion!=null||loading)postInvalidateOnAnimation();else postInvalidateDelayed(42); }}
 @Override protected void onDetachedFromWindow(){++morphGeneration;++photoGeneration;if(activityMotion!=null){activityMotion.cancel();activityMotion=null;}activity=audioPlaying?1:0;if(transition!=null){transition.cancel();transition=null;}if(photoTransition!=null){photoTransition.cancel();photoTransition=null;}oldPortrait=null;photoMix=1;beat.reset();lastSample=0;super.onDetachedFromWindow();}
}
