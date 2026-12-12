package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.*;
import java.util.*;
import java.lang.ref.WeakReference;
/** One optical scene per screen. Excludes controls, text and overlays so the glass
 * cannot reflect itself. The main thread captures only the artwork/background;
 * the worker performs blur once for every lens sharing the scene. */
final class GlassScene {
 static final WeakHashMap<View,GlassScene> scenes=new WeakHashMap<>();
 static GlassScene get(View root){GlassScene s=scenes.get(root);if(s==null){s=new GlassScene(root);scenes.put(root,s);}return s;}
 final WeakReference<View> root;Bitmap ready;float scale=.20f;int width,height,revision=-1;long last;boolean pending;Bitmap artwork;int serial;
 GlassScene(View v){root=new WeakReference<>(v);}
 void request(MainActivity h){View v=root.get();if(v==null||!v.isAttachedToWindow()||v.getWidth()<2||v.getHeight()<2||pending||h.screenAnimating)return;
   long now=SystemClock.uptimeMillis();Bitmap art=h.glassArtwork();int rev=h.glassMaterialRevision;boolean dynamic=v==h.stage&&h.page.equals("mix");
   if(ready!=null&&width==v.getWidth()&&height==v.getHeight()&&revision==rev&&artwork==art&&(!dynamic||now-last<650))return;
   if(now-last<230)return;last=now;pending=true;v.post(()->capture(h,rev,art));
 }
 void drawLayer(Canvas c,View root,View layer){if(layer==null||!layer.isAttachedToWindow()||layer.getVisibility()!=View.VISIBLE||layer.getWidth()<2)return;int[] a=new int[2],b=new int[2];root.getLocationInWindow(a);layer.getLocationInWindow(b);int save=c.save();c.translate(b[0]-a[0],b[1]-a[1]);layer.draw(c);c.restoreToCount(save);}
 void capture(MainActivity h,int rev,Bitmap art){View v=root.get();if(v==null||!v.isAttachedToWindow()||h.destroyed||h.screenAnimating){pending=false;return;}
   int w=v.getWidth(),heightPx=v.getHeight();float f=Math.min(.25f,Math.min(360f/Math.max(1,w),680f/Math.max(1,heightPx)));f=Math.max(.08f,f);
   try{Bitmap raw=Bitmap.createBitmap(Math.max(2,Math.round(w*f)),Math.max(2,Math.round(heightPx*f)),Bitmap.Config.ARGB_8888);raw.eraseColor(h.bg);Canvas c=new Canvas(raw);c.scale(f,f);boolean before=GlassLens.capturing;GlassLens.capturing=true;try{
      Drawable background=v.getBackground();if(background!=null)background.draw(c);
      if("glass-preview-source".equals(v.getTag())&&v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;if(group.getChildCount()>0)drawLayer(c,v,group.getChildAt(0));}
      else if(v==h.stage){if(h.page.equals("mix"))drawLayer(c,v,h.mixBackdrop);else if(h.page.equals("player"))drawLayer(c,v,h.cover);else if(h.page.equals("library"))drawLayer(c,v,h.bannerImage);}
    }finally{GlassLens.capturing=before;}
    final float factor=f;int radius=Math.min(18,Math.round(h.dp(h.designInt("glassBlur",24))*f*.5f));
    if(!FrostWorker.submit(raw,radius,bitmap->{pending=false;View owner=root.get();if(bitmap==null||owner==null||!owner.isAttachedToWindow()||h.destroyed)return;ready=bitmap;scale=factor;width=w;height=heightPx;revision=rev;artwork=art;serial++;h.invalidateGlassViews();}))pending=false;
   }catch(RuntimeException|OutOfMemoryError ex){pending=false;}
 }
}
