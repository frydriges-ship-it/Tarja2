package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;
/** Low-cost optical material: one cached image sample and a directional rim.
 * No AGSL per-control passes and no capture of the view hierarchy. */
final class GlassLens extends Drawable {
 static boolean capturing=false;
 static Drawable create(MainActivity h,View owner,int radius,boolean sheet,boolean selected){return new GlassLens(h,owner,radius,sheet,selected);}
 final MainActivity host;final View owner;final int radiusDp;final boolean sheet,selected;
 final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final RectF rect=new RectF();final Matrix matrix=new Matrix();final int[] origin=new int[2],base=new int[2];
 Drawable rim;int revision=-1,serial=-1,alpha=255;GlassScene scene;BitmapShader sample;
 GlassLens(MainActivity h,View owner,int radius,boolean sheet,boolean selected){this.host=h;this.owner=owner;radiusDp=radius;this.sheet=sheet;this.selected=selected;}
 View sourceRoot(){View root=host.stage;for(ViewParent p=owner.getParent();p instanceof View;p=p.getParent()){View v=(View)p;if("glass-preview-source".equals(v.getTag())||v==root)return v;}return null;}
 @Override public void draw(Canvas c){Rect b=getBounds();if(b.isEmpty())return;
   if(rim==null||revision!=host.glassMaterialRevision){revision=host.glassMaterialRevision;rim=TsunaGlass.plate(host,radiusDp,selected,sheet);}
   View root=sourceRoot();if(root!=null&&!capturing){GlassScene next=GlassScene.get(root);next.request(host);if(scene!=next||serial!=next.serial){scene=next;serial=next.serial;sample=next.ready==null?null:new BitmapShader(next.ready,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);}
     if(sample!=null){owner.getLocationInWindow(origin);root.getLocationInWindow(base);float x=origin[0]-base[0]+b.left,y=origin[1]-base[1]+b.top;
       float zoom=1+host.designInt("glassRefraction",12)*.004f;matrix.setScale(next.scaleX*zoom,next.scaleY*zoom);matrix.postTranslate(-x*zoom-b.width()*(zoom-1)/2+b.left,-y*zoom-b.height()*(zoom-1)/2+b.top);sample.setLocalMatrix(matrix);
       rect.set(b);float radius=Math.min(host.dp(radiusDp),Math.min(b.width(),b.height())*.5f);paint.setShader(sample);paint.setAlpha(Math.round(alpha*.72f));c.drawRoundRect(rect,radius,radius,paint);paint.setShader(null);}
   }
   rim.setBounds(b);rim.setAlpha(alpha);rim.draw(c);
 }
 static void soften(Bitmap b,int radius){if(radius<1)return;int w=b.getWidth(),h=b.getHeight();int[] a=new int[w*h],t=new int[w*h];b.getPixels(a,0,w,0,0,w,h);for(int pass=0;pass<2;pass++){int[] src=pass==0?a:t,dst=pass==0?t:a;boolean hor=pass==0;int major=hor?h:w,minor=hor?w:h;for(int m=0;m<major;m++){int rs=0,gs=0,bs=0;for(int k=-radius;k<=radius;k++){int i=Math.max(0,Math.min(minor-1,k)),v=src[hor?m*w+i:i*w+m];rs+=Color.red(v);gs+=Color.green(v);bs+=Color.blue(v);}int n=radius*2+1;for(int k=0;k<minor;k++){dst[hor?m*w+k:k*w+m]=Color.rgb(rs/n,gs/n,bs/n);int i=Math.max(0,k-radius),j=Math.min(minor-1,k+radius+1),u=src[hor?m*w+i:i*w+m],v=src[hor?m*w+j:j*w+m];rs+=Color.red(v)-Color.red(u);gs+=Color.green(v)-Color.green(u);bs+=Color.blue(v)-Color.blue(u);}}}b.setPixels(a,0,w,0,0,w,h);}

 static Drawable windowBackdrop(MainActivity host,Window window){return null;}
 public void setAlpha(int a){if(alpha!=a){alpha=a;invalidateSelf();}}public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
