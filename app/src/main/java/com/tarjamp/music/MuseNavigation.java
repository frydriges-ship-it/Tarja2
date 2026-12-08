package com.tarjamp.music;
import android.animation.*;
import android.graphics.*;
import android.util.LruCache;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;

/** Frame-driven page motion; no view is destroyed until its exit has finished. */
final class MuseNavigation {
 final FrameLayout host;final LruCache<String,Bitmap> previous=new LruCache<>(4);
 final PathInterpolator ease=new PathInterpolator(.20f,.75f,.15f,1f);
 ValueAnimator animator;ImageView preview;View dragged,entering;int serial;
 MuseNavigation(FrameLayout h){host=h;}
 void remember(String destination,View source){if(source.getWidth()<2||source.getHeight()<2)return;try{float scale=Math.min(1,600f/source.getWidth());Bitmap b=Bitmap.createBitmap(Math.max(1,Math.round(source.getWidth()*scale)),Math.max(1,Math.round(source.getHeight()*scale)),Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.scale(scale,scale);source.draw(c);previous.put(destination,b);}catch(Exception|OutOfMemoryError ignored){}}
 void beginDrag(String key,View v){removePreview();dragged=v;Bitmap b=previous.get(key);if(b!=null){preview=new ImageView(host.getContext());preview.setScaleType(ImageView.ScaleType.FIT_XY);preview.setImageBitmap(b);preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);host.addView(preview,0,new FrameLayout.LayoutParams(-1,-1));}}
 void drag(View v,float x,float y){v.setTranslationX(x);v.setTranslationY(y);if(preview!=null){float fraction=Math.min(1,Math.max(Math.abs(x)/Math.max(1,host.getWidth()),Math.abs(y)/Math.max(1,host.getHeight())));preview.setScaleX(.95f+.05f*fraction);preview.setScaleY(.95f+.05f*fraction);preview.setTranslationX(-x*.12f*(1-fraction));preview.setTranslationY(-y*.12f*(1-fraction));}}
 void cancelDrag(View v){if(v==null){removePreview();return;}float x=v.getTranslationX(),y=v.getTranslationY();stop();final int token=++serial;ValueAnimator a=ValueAnimator.ofFloat(0,1);animator=a;a.setDuration(240);a.setInterpolator(ease);a.addUpdateListener(t->{float f=(Float)t.getAnimatedValue();drag(v,x*(1-f),y*(1-f));});a.addListener(new AnimatorListenerAdapter(){public void onAnimationEnd(Animator x){if(serial==token){animator=null;reset(v);removePreview();dragged=null;}}});a.start();}
 void transition(View outgoing,View incoming,boolean back,boolean vertical,RectF source,boolean dissolve,int duration,Runnable done){
  stop();removePreview();dragged=null;entering=incoming;final int token=++serial;outgoing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);outgoing.setEnabled(false);boolean shared=source!=null;if(shared)incoming.bringToFront();else if(back||dissolve)outgoing.bringToFront();
  final float startX=outgoing.getTranslationX(),startY=outgoing.getTranslationY();
  incoming.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){public boolean onPreDraw(){if(incoming.getViewTreeObserver().isAlive())incoming.getViewTreeObserver().removeOnPreDrawListener(this);if(token!=serial||incoming.getParent()!=host||outgoing.getParent()!=host)return true;
   float width=Math.max(1,host.getWidth()),height=Math.max(1,host.getHeight());float axisX=vertical?0:width,axisY=vertical?height:0;float endX=vertical?0:(startX<0?-width:width),endY=vertical?height:0;
   ValueAnimator a=ValueAnimator.ofFloat(0,1);animator=a;a.setDuration(duration);a.setInterpolator(ease);
   java.util.function.Consumer<Float> draw=f->{if(shared){incoming.setAlpha(1);incoming.setTranslationX(0);incoming.setTranslationY(0);int left=(int)(Math.max(0,Math.min(width,source.left))*(1-f)),top=(int)(Math.max(0,Math.min(height,source.top))*(1-f)),right=(int)(Math.max(0,Math.min(width,source.right))*(1-f)+width*f),bottom=(int)(Math.max(0,Math.min(height,source.bottom))*(1-f)+height*f);incoming.setClipBounds(new Rect(left,top,Math.max(left+1,right),Math.max(top+1,bottom)));outgoing.setTranslationX(startX*(1-f));outgoing.setTranslationY(startY*(1-f));outgoing.setAlpha(1);}else if(dissolve){reset(incoming);outgoing.setAlpha(1-f);}else if(back){incoming.setTranslationX(-axisX*.16f*(1-f));incoming.setTranslationY(-axisY*.12f*(1-f));incoming.setScaleX(.965f+.035f*f);incoming.setScaleY(.965f+.035f*f);outgoing.setTranslationX(startX+(endX-startX)*f);outgoing.setTranslationY(startY+(endY-startY)*f);outgoing.setAlpha(1);}else{incoming.setTranslationX(axisX*(1-f));incoming.setTranslationY(axisY*(1-f));outgoing.setTranslationX(-axisX*.18f*f);outgoing.setTranslationY(-axisY*.12f*f);outgoing.setScaleX(1-.035f*f);outgoing.setScaleY(1-.035f*f);}};
   draw.accept(0f);a.addUpdateListener(v->draw.accept((Float)v.getAnimatedValue()));a.addListener(new AnimatorListenerAdapter(){public void onAnimationEnd(Animator x){if(token==serial){animator=null;reset(incoming);entering=null;done.run();}}});a.start();return true;}});
 }
 void stop(){serial++;if(animator!=null){animator.removeAllListeners();animator.removeAllUpdateListeners();animator.cancel();animator=null;}}
 void cancel(){stop();if(entering!=null){reset(entering);entering=null;}removePreview();dragged=null;}
 void removePreview(){if(preview!=null){host.removeView(preview);preview=null;}}
 static void reset(View v){v.setClipBounds(null);v.setTranslationX(0);v.setTranslationY(0);v.setScaleX(1);v.setScaleY(1);v.setAlpha(1);}
}
