package com.tarjamp.music;
import android.graphics.*;
import android.view.View;
import java.util.WeakHashMap;
import java.lang.ref.WeakReference;
/** Cached optical textures from artwork only. No UI screenshots, animated view draws,
 * recurring invalidation, or bitmap processing on the rendering thread. */
final class GlassScene {
 static final WeakHashMap<View,GlassScene> scenes=new WeakHashMap<>();
 static GlassScene get(View root){GlassScene s=scenes.get(root);if(s==null){s=new GlassScene(root);scenes.put(root,s);}return s;}
 final WeakReference<View> root;Bitmap ready,dock;Bitmap requestedArt;int width,height,revision=-1,serial;boolean pending,initialized;
 float scaleX=1,scaleY=1;
 GlassScene(View v){root=new WeakReference<>(v);}
 void request(MainActivity h){View v=root.get();if(v==null||!v.isAttachedToWindow()||v.getWidth()<2||v.getHeight()<2||h.screenAnimating)return;
   Bitmap art=h.glassArtwork();int rev=h.glassMaterialRevision,w=v.getWidth(),heightPx=v.getHeight();
   if(initialized&&requestedArt==art&&revision==rev&&width==w&&height==heightPx)return;
   if(pending)return;
   pending=true;initialized=true;requestedArt=art;revision=rev;width=w;height=heightPx;
   final int background=h.bg,shade=h.page.equals("mix")?30:Math.max(28,Math.min(85,h.dim));
   final int tw=Math.max(2,Math.min(160,w/6)),th=Math.max(2,Math.min(288,heightPx/6));
   final int blur=Math.min(14,Math.round(h.dp(h.designInt("glassBlur",24))*tw/(float)w*.55f));
   final int dockBlur=Math.min(18,Math.round(h.dp(h.designInt("dockFrostBlur",28))*tw/(float)w*.55f));
   try{FrostWorker.EXEC.execute(()->{Bitmap lens=null,bar=null;
     try{if(art!=null&&!art.isRecycled()&&art.getConfig()!=Bitmap.Config.HARDWARE){
       Bitmap raw=Bitmap.createBitmap(tw,th,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(raw);c.drawColor(background);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
       float s=Math.max(tw/(float)art.getWidth(),th/(float)art.getHeight()),aw=art.getWidth()*s,ah=art.getHeight()*s;
       c.drawBitmap(art,null,new RectF((tw-aw)/2,(th-ah)/2,(tw+aw)/2,(th+ah)/2),paint);c.drawColor((Math.round(shade*2.55f)<<24)|(background&0xffffff));
       lens=raw.copy(Bitmap.Config.ARGB_8888,true);bar=raw;GlassLens.soften(lens,blur);GlassLens.soften(bar,dockBlur);
     }}catch(RuntimeException|OutOfMemoryError ex){lens=null;bar=null;}
     final Bitmap a=lens,b=bar;FrostWorker.MAIN.post(()->{pending=false;View owner=root.get();if(owner==null||!owner.isAttachedToWindow()||h.destroyed)return;if(h.glassArtwork()!=art||h.glassMaterialRevision!=rev||owner.getWidth()!=w||owner.getHeight()!=heightPx){initialized=false;owner.invalidate();h.invalidateGlassViews();return;}ready=a;dock=b;scaleX=w/(float)tw;scaleY=heightPx/(float)th;serial++;h.invalidateGlassViews();owner.invalidate();});
   });}catch(java.util.concurrent.RejectedExecutionException e){pending=false;initialized=false;}
 }
}
