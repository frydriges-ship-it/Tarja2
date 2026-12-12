package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.*;
import java.util.ArrayList;

/** Samples the actual already-painted layers behind an in-window control.
 * Never derives the lens from a palette or a standalone album bitmap. */
final class GlassLens extends Drawable {
 static boolean capturing=false;
 static Drawable create(MainActivity h,View owner,int radius,boolean sheet,boolean selected){return new GlassLens(h,owner,radius,sheet,selected);}
 final MainActivity host;final View owner;final int radiusDp;final boolean sheet,selected;
 final Paint paint=new Paint(3),rim=new Paint(3);final RectF rect=new RectF();final Path clip=new Path();
 final Matrix matrix=new Matrix();final int[] origin=new int[2],base=new int[2];final ArrayList<View> chain=new ArrayList<>();
 boolean pending;long requestedAt;Bitmap snapshot;BitmapShader sample;Drawable fallback;long capturedAt;int previousX,previousY,revision=-1,pad,alpha=255;float factor=.25f;boolean reported,failed;Object gpu;
 GlassLens(MainActivity h,View v,int radius,boolean sheet,boolean selected){host=h;owner=v;radiusDp=radius;this.sheet=sheet;this.selected=selected;fallback=h.skin.glassPlate(radius,selected,sheet);}
 View sourceRoot(){View root=host.stage;for(ViewParent p=owner.getParent();p instanceof View;p=p.getParent()){View v=(View)p;if("glass-preview-source".equals(v.getTag()))return v;if(v==root)return root;}return null;}
 void drawBackground(Canvas c,View view){Drawable d=view.getBackground();if(d!=null)d.draw(c);}
 void drawBefore(Canvas c,View parent,int level){drawBackground(c,parent);if(!(parent instanceof ViewGroup)||level>=chain.size())return;ViewGroup group=(ViewGroup)parent;View target=chain.get(level);for(int i=0;i<group.getChildCount();i++){View v=group.getChildAt(i);if(v.getVisibility()!=View.VISIBLE){if(v==target)return;continue;}int save=c.save();c.translate(v.getLeft()-group.getScrollX(),v.getTop()-group.getScrollY());c.concat(v.getMatrix());if(v==target){if(level+1<chain.size())drawBefore(c,v,level+1);c.restoreToCount(save);return;}if(!c.quickReject(0,0,v.getWidth(),v.getHeight(),Canvas.EdgeType.AA))v.draw(c);c.restoreToCount(save);}}
 boolean capture(Rect b){View root=sourceRoot();if(root==null||root.getWidth()<=0||root.getHeight()<=0)return false;owner.getLocationInWindow(origin);root.getLocationInWindow(base);int x=origin[0]-base[0]+b.left,y=origin[1]-base[1]+b.top;int rev=host.glassMaterialRevision;long now=SystemClock.uptimeMillis();int blur=host.dp(host.designInt("glassBlur",24)),bend=host.dp(host.designInt("glassRefraction",12));factor=blur<host.dp(3)?.5f:blur<host.dp(9)?.33f:.20f;int margin=Math.max(8,blur+bend+host.dp(4));int w=Math.max(2,(int)Math.ceil((b.width()+2*margin)*factor)),h=Math.max(2,(int)Math.ceil((b.height()+2*margin)*factor));
   boolean usable=sample!=null;
   if(pending||host.screenAnimating||now-requestedAt<260)return usable;
   if(usable&&snapshot.getWidth()==w&&snapshot.getHeight()==h&&previousX==x&&previousY==y&&revision==rev&&now-capturedAt<(!host.page.equals("mix")?1200:500))return true;
   chain.clear();for(View v=owner;v!=root;){chain.add(0,v);if(!(v.getParent() instanceof View))return usable;v=(View)v.getParent();}
   try{Bitmap raw=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);raw.eraseColor(host.bg);Canvas c=new Canvas(raw);c.scale(factor,factor);c.translate(margin-x,margin-y);capturing=true;try{drawBefore(c,root,0);}finally{capturing=false;}
     final float scale=factor;int radius=Math.min(15,Math.round(blur*scale*.40f));requestedAt=now;pending=true;
     if(!FrostWorker.submit(raw,radius,ready->{pending=false;if(ready==null||!owner.isAttachedToWindow())return;snapshot=ready;sample=new BitmapShader(ready,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);matrix.reset();matrix.setScale(1/scale,1/scale);matrix.postTranslate(-margin,-margin);sample.setLocalMatrix(matrix);pad=margin;previousX=x;previousY=y;revision=rev;capturedAt=SystemClock.uptimeMillis();invalidateSelf();owner.invalidate();}))pending=false;
     return usable;
   }catch(RuntimeException|OutOfMemoryError ex){capturing=false;pending=false;return usable;}
 }
 static void soften(Bitmap b,int radius){if(radius<1)return;int w=b.getWidth(),h=b.getHeight();int[] a=new int[w*h],t=new int[w*h];b.getPixels(a,0,w,0,0,w,h);for(int pass=0;pass<2;pass++){int[] src=pass==0?a:t,dst=pass==0?t:a;boolean hor=pass==0;int major=hor?h:w,minor=hor?w:h;for(int m=0;m<major;m++){int rs=0,gs=0,bs=0;for(int k=-radius;k<=radius;k++){int i=Math.max(0,Math.min(minor-1,k)),v=src[hor?m*w+i:i*w+m];rs+=Color.red(v);gs+=Color.green(v);bs+=Color.blue(v);}int n=radius*2+1;for(int k=0;k<minor;k++){dst[hor?m*w+k:k*w+m]=Color.rgb(rs/n,gs/n,bs/n);int i=Math.max(0,k-radius),j=Math.min(minor-1,k+radius+1),u=src[hor?m*w+i:i*w+m],v=src[hor?m*w+j:j*w+m];rs+=Color.red(v)-Color.red(u);gs+=Color.green(v)-Color.green(u);bs+=Color.blue(v)-Color.blue(u);}}}b.setPixels(a,0,w,0,0,w,h);}
 @Override public void draw(Canvas c){Rect b=getBounds();if(b.isEmpty())return;if(capturing){fallback.setBounds(b);fallback.draw(c);return;}if(revision!=host.glassMaterialRevision)fallback=host.skin.glassPlate(radiusDp,selected,sheet);if(!capture(b)){fallback.setBounds(b);fallback.setAlpha(alpha);fallback.draw(c);return;}
   int save=c.save();try{c.translate(b.left,b.top);rect.set(0,0,b.width(),b.height());float radius=Math.min(host.dp(radiusDp),Math.min(b.width(),b.height())*.5f);boolean rendered=false;if(Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated()&&!failed){try{if(gpu==null)gpu=new Gpu();((Gpu)gpu).draw(c,this,radius);rendered=true;if(!reported){reported=true;android.util.Log.i("TarjaGlass","AGSL lens drawn from rendered backdrop");}}catch(RuntimeException|LinkageError ex){failed=true;capturedAt=0;android.util.Log.w("TarjaGlass","Shader unavailable; using captured backdrop",ex);}}
     if(!rendered){clip.reset();clip.addRoundRect(rect,radius,radius,Path.Direction.CW);c.clipPath(clip);paint.setShader(sample);paint.setAlpha(alpha);c.drawRect(rect,paint);paint.setShader(null);paint.setColor(Color.BLACK);paint.setAlpha(Math.round(alpha*(sheet?host.designInt("glassOpacity",38):host.designInt("glassControlOpacity",22))/100f));c.drawRect(rect,paint);rim.setColor(Color.WHITE);rim.setAlpha(Math.round(host.designInt("glassShine",55)*1.5f));rim.setStyle(Paint.Style.STROKE);rim.setStrokeWidth(Math.max(1,host.dp(1)));c.drawRoundRect(rect,radius,radius,rim);}
   }finally{c.restoreToCount(save);}if(owner.isShown()&&host.page.equals("mix")&&!host.screenAnimating)owner.postInvalidateDelayed(420);
 }
 @android.annotation.TargetApi(33) static final class Gpu{
   static final String CODE="uniform shader scene; uniform float2 size; uniform float radius,bend,soft,opacity,shine;"+
    "float sdf(float2 p){float2 q=abs(p-size*0.5)-(size*0.5-radius);return length(max(q,0.0))+min(max(q.x,q.y),0.0)-radius;}"+
    "half4 main(float2 p){float d=sdf(p);float alpha=1.0-smoothstep(-0.7,0.7,d);float2 n=normalize(float2(sdf(p+float2(1,0))-sdf(p-float2(1,0)),sdf(p+float2(0,1))-sdf(p-float2(0,1)))+float2(0.0001));float rim=1.0-smoothstep(0.0,max(2.0,radius*0.7),abs(d));float2 q=p-n*bend*rim;"+
    "half3 col=scene.eval(q).rgb*0.24;col+=(scene.eval(q+float2(soft,0)).rgb+scene.eval(q-float2(soft,0)).rgb+scene.eval(q+float2(0,soft)).rgb+scene.eval(q-float2(0,soft)).rgb)*0.12;col+=(scene.eval(q+float2(soft,soft)).rgb+scene.eval(q-float2(soft,soft)).rgb+scene.eval(q+float2(soft,-soft)).rgb+scene.eval(q+float2(-soft,soft)).rgb)*0.07;"+
    "float spec=pow(max(0.0,dot(n,normalize(float2(-0.5,-1.0)))),5.0);float edge=1.0-smoothstep(0.0,1.8,abs(d));float highlight=(rim*spec*0.15+edge*(0.06+spec*0.34))*shine;float3 rgb=float3(col)*(1.0-opacity)+float3(0.025,0.028,0.038)*opacity+highlight;return half4(half3(clamp(rgb,0.0,1.0))*half(alpha),half(alpha));}";
   final RuntimeShader shader=new RuntimeShader(CODE);
   void draw(Canvas c,GlassLens l,float radius){MainActivity h=l.host;shader.setInputShader("scene",l.sample);shader.setFloatUniform("size",l.rect.width(),l.rect.height());shader.setFloatUniform("radius",Math.max(1,radius));shader.setFloatUniform("bend",h.dp(h.designInt("glassRefraction",12)));shader.setFloatUniform("soft",Math.min(1.5f,h.dp(h.designInt("glassBlur",24))*.06f));shader.setFloatUniform("shine",h.designInt("glassShine",55)/100f);shader.setFloatUniform("opacity",(l.sheet?h.designInt("glassOpacity",38):h.designInt("glassControlOpacity",22))/100f);l.paint.setShader(shader);l.paint.setAlpha(l.alpha);c.drawRect(l.rect,l.paint);l.paint.setShader(null);}
 }
 /** Fallback when Android cross-window blur is disabled: a snapshot of the actual
  * app under the dialog, sampled at the dialog's screen coordinates. */
 static Drawable windowBackdrop(MainActivity host,Window window){View root=host.root,decor=window.getDecorView();if(root==null||root.getWidth()<=0||root.getHeight()<=0)return null;try{float scale=.22f;Bitmap bitmap=Bitmap.createBitmap(Math.max(2,Math.round(root.getWidth()*scale)),Math.max(2,Math.round(root.getHeight()*scale)),Bitmap.Config.ARGB_8888);Canvas capture=new Canvas(bitmap);capture.scale(scale,scale);bitmap.eraseColor(host.bg);capturing=true;try{root.draw(capture);}finally{capturing=false;}soften(bitmap,Math.max(0,Math.min(24,Math.round(host.dp(host.designInt("glassBlur",24))*scale*.55f))));int[] at=new int[2];root.getLocationOnScreen(at);final int x=at[0],y=at[1];return new Drawable(){final Paint p=new Paint(3);final BitmapShader shader=new BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);final Matrix m=new Matrix();final RectF dst=new RectF();final int[] pos=new int[2];public void draw(Canvas c){Rect b=getBounds();decor.getLocationOnScreen(pos);m.reset();m.setScale(1/scale,1/scale);m.postTranslate(x-pos[0],y-pos[1]);shader.setLocalMatrix(m);p.setShader(shader);dst.set(b);float radius=host.dp(host.skin.surfaceRadius);c.drawRoundRect(dst,radius,radius,p);}public void setAlpha(int a){p.setAlpha(a);}public void setColorFilter(ColorFilter f){p.setColorFilter(f);}public int getOpacity(){return PixelFormat.TRANSLUCENT;}};}catch(RuntimeException|OutOfMemoryError ex){capturing=false;return null;}}
 @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
 @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
 @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
