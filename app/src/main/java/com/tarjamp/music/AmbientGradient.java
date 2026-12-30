package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
/** An atmospheric field, made of overlapping broad radial lights rather than a flat vertical ramp. */
final class AmbientGradient extends Drawable {
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);int base,dominant,secondary,alpha=255;Shader upper,side,shade;boolean dirty=true;
    AmbientGradient(int b,int d,int s){setColors(b,d,s);}
    void setColors(int b,int d,int s){if(base==b&&dominant==d&&secondary==s&&!dirty)return;base=b;dominant=d;secondary=s;dirty=true;invalidateSelf();}
    @Override protected void onBoundsChange(Rect b){dirty=true;}
    private int rgbAlpha(int c,int a){return(c&0xffffff)|(a<<24);}
    private void rebuild(){int w=getBounds().width(),h=getBounds().height();if(w<=0||h<=0)return;boolean light=ArtworkPalette.lum(base)>150;
        int main=ArtworkPalette.mix(base,dominant,light?.42f:.69f),sub=ArtworkPalette.mix(base,secondary,light?.22f:.26f);
        upper=new RadialGradient(w*.70f,-h*.10f,Math.max(w,h)*.86f,new int[]{rgbAlpha(main,255),rgbAlpha(main,210),rgbAlpha(main,68),rgbAlpha(main,0)},new float[]{0,.35f,.72f,1},Shader.TileMode.CLAMP);
        side=new RadialGradient(-w*.24f,h*.39f,Math.max(w,h)*.72f,new int[]{rgbAlpha(sub,140),rgbAlpha(sub,75),rgbAlpha(sub,0)},new float[]{0,.44f,1},Shader.TileMode.CLAMP);
        shade=new LinearGradient(0,0,w*.21f,h,new int[]{rgbAlpha(base,0),rgbAlpha(base,4),rgbAlpha(base,110),base},new float[]{0,.36f,.81f,1},Shader.TileMode.CLAMP);dirty=false;}
    @Override public void draw(Canvas c){if(dirty)rebuild();if(upper==null)return;Rect b=getBounds();int save=c.save();c.translate(b.left,b.top);paint.setShader(null);paint.setColor(base);paint.setAlpha(alpha);c.drawRect(0,0,b.width(),b.height(),paint);for(Shader shader:new Shader[]{upper,side,shade}){paint.setShader(shader);paint.setAlpha(alpha);c.drawRect(0,0,b.width(),b.height(),paint);}paint.setShader(null);c.restoreToCount(save);}
    @Override public void setAlpha(int a){alpha=a;invalidateSelf();}@Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}@Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
