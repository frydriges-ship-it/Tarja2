package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
/** GPU lens over the shared artwork texture. Never captures the entire view tree or blurs text. */
final class GlassLens {
 static Drawable create(MainActivity h,View owner,int radius,boolean sheet,boolean selected){
   Drawable fallback=h.skin.glassPlate(radius,selected,sheet);
   if(Build.VERSION.SDK_INT<33)return fallback;
   try{return new Lens(h,owner,radius,sheet,selected,fallback);}catch(RuntimeException|LinkageError e){return fallback;}
 }
 @android.annotation.TargetApi(33)
 private static final class Lens extends Drawable {
   static final String CODE=
     "uniform shader scene; uniform float2 size; uniform float radius, bend, soft, opacity, shine; uniform float3 tint;"+
     "float sdf(float2 p){float2 q=abs(p-size*0.5)-(size*0.5-radius);return length(max(q,0.0))+min(max(q.x,q.y),0.0)-radius;}"+
     "half4 main(float2 p){float d=sdf(p);float alpha=1.0-smoothstep(-0.7,0.7,d);"+
     "float2 n=normalize(float2(sdf(p+float2(1,0))-sdf(p-float2(1,0)),sdf(p+float2(0,1))-sdf(p-float2(0,1)))+float2(0.0001));"+
     "float rim=1.0-smoothstep(0.0,max(2.0,radius*0.55),abs(d));float2 q=p-n*bend*rim;"+
     "half3 col=scene.eval(q).rgb*0.24;"+
     "col+=(scene.eval(q+float2(soft,0)).rgb+scene.eval(q-float2(soft,0)).rgb+scene.eval(q+float2(0,soft)).rgb+scene.eval(q-float2(0,soft)).rgb)*0.12;"+
     "col+=(scene.eval(q+float2(soft,soft)).rgb+scene.eval(q-float2(soft,soft)).rgb+scene.eval(q+float2(soft,-soft)).rgb+scene.eval(q+float2(-soft,soft)).rgb)*0.07;"+
     "float spec=pow(max(0.0,dot(n,normalize(float2(-0.5,-1.0)))),5.0);"+
     "float edge=1.0-smoothstep(0.0,1.8,abs(d));float highlight=(rim*spec*0.20+edge*(0.10+spec*0.40))*shine;"+
     "float3 rgb=mix(float3(col)*0.90,tint,clamp(opacity,0.0,1.0))+highlight;return half4(half3(clamp(rgb,0.0,1.0))*half(alpha),half(alpha));}";
   final MainActivity host;final View owner,stage;final int corner,radiusDp;final boolean sheet,selected;Drawable fallback;int materialRevision=-1;final Paint paint=new Paint(3);final RectF rect=new RectF();final Matrix matrix=new Matrix();final int[] origin=new int[2],base=new int[2];RuntimeShader shader;BitmapShader sample;Bitmap source;boolean failed,reported;int alpha=255;
   Lens(MainActivity h,View view,int r,boolean s,boolean picked,Drawable f){host=h;owner=view;stage=h.stage;corner=h.dp(r);radiusDp=r;sheet=s;selected=picked;fallback=f;}
   @Override public void draw(Canvas c){Rect b=getBounds();if(b.isEmpty())return;if(materialRevision!=host.glassMaterialRevision){materialRevision=host.glassMaterialRevision;fallback=host.skin.glassPlate(radiusDp,selected,sheet);}Bitmap art=host.glassArtwork();if(failed||!c.isHardwareAccelerated()||stage==null||host.stage!=stage||art==null||art.isRecycled()||stage.getWidth()<=0||stage.getHeight()<=0){fallback.setBounds(b);fallback.setAlpha(alpha);fallback.draw(c);return;}
     try{if(shader==null)shader=new RuntimeShader(CODE);if(source!=art){source=art;sample=new BitmapShader(art,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);shader.setInputShader("scene",sample);}
       View scene=stage;for(android.view.ViewParent parent=owner.getParent();parent instanceof View;parent=parent.getParent()){View node=(View)parent;if("glass-preview-source".equals(node.getTag())){scene=node;break;}}owner.getLocationInWindow(origin);scene.getLocationInWindow(base);float w=b.width(),h=b.height();float scale=Math.max(scene.getWidth()/(float)art.getWidth(),scene.getHeight()/(float)art.getHeight());matrix.reset();matrix.setScale(scale,scale);matrix.postTranslate((scene.getWidth()-art.getWidth()*scale)/2f-(origin[0]-base[0])-b.left,(scene.getHeight()-art.getHeight()*scale)/2f-(origin[1]-base[1])-b.top);sample.setLocalMatrix(matrix);shader.setInputShader("scene",sample);
       shader.setFloatUniform("size",w,h);shader.setFloatUniform("radius",Math.max(1,Math.min(corner,Math.min(w,h)*.5f)));shader.setFloatUniform("bend",host.dp(host.designInt("glassRefraction",12)));shader.setFloatUniform("soft",Math.max(0,host.dp(host.designInt("glassBlur",24))*.55f));shader.setFloatUniform("shine",host.designInt("glassShine",55)/100f);shader.setFloatUniform("opacity",(sheet?host.designInt("glassOpacity",68):host.designInt("glassControlOpacity",48))/100f);int tint=selected?SkinUi.mix(host.panel,host.accent,.15f):host.panel;shader.setFloatUniform("tint",Color.red(tint)/255f,Color.green(tint)/255f,Color.blue(tint)/255f);paint.setShader(shader);paint.setAlpha(alpha);int save=c.save();c.translate(b.left,b.top);rect.set(0,0,w,h);try{c.drawRect(rect,paint);}finally{c.restoreToCount(save);}if(!reported){reported=true;android.util.Log.i("TarjaGlass","AGSL lens drawn");}
     }catch(RuntimeException|LinkageError e){failed=true;paint.setShader(null);android.util.Log.w("TarjaGlass","Shader unavailable; using dark glass",e);fallback.setBounds(b);fallback.draw(c);}
   }
   @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
   @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);fallback.setColorFilter(f);invalidateSelf();}
   @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
}
