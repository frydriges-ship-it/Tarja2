package com.tarjamp.music;
import android.graphics.*;
import android.view.View;
/** Reflection first, then the dominant-cover tint. Controls are drawn independently. */
final class PlayerSurface extends View {
    private final MainActivity host;private final CoverCarousel art;private final Paint wash=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader palette;private int lastH,lastStart,lastTint,lastBase;
    PlayerSurface(MainActivity host,CoverCarousel art){super(host);this.host=host;this.art=art;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);art.reflectionLayer=this;art.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->invalidate());}
    @Override protected void onDraw(Canvas c){
        if(!art.isAttachedToWindow()||art.getWidth()==0||art.getHeight()==0||host.service==null||host.service.current()==null)return;
        if(getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE)return;
        int x=-getLeft(),y=-getTop();View node=art;while(node!=getParent()){x+=node.getLeft();y+=node.getTop();if(!(node.getParent() instanceof View))return;node=(View)node.getParent();x-=node.getScrollX();y-=node.getScrollY();}
        int w=art.getWidth(),h=Math.min(w,art.getHeight());int save=c.save();c.translate(x,y);if(art.fullBleed)c.clipRect(0,h,w,getHeight()-y);art.drawReflection(c,getHeight()-y);c.restoreToCount(save);
        if(!host.artColors||!host.gradient||host.designInt("playerBackdropMode",0)==3)return;int tint=host.ambient==0?host.bg:host.ambient,base=host.bg;int start=Math.max(0,Math.min(getHeight()-1,y+h));int color=host.blend(base,tint,Color.luminance(base)>.45f?.30f:.62f);
        if(palette==null||lastH!=getHeight()||lastStart!=start||lastTint!=tint||lastBase!=base){lastH=getHeight();lastStart=start;lastTint=tint;lastBase=base;palette=new LinearGradient(0,start,0,Math.max(start+1,getHeight()),new int[]{color&0xffffff,(color&0xffffff)|0x95000000,(host.blend(base,tint,.31f)&0xffffff)|0xED000000},new float[]{0,.25f,1},Shader.TileMode.CLAMP);}
        wash.setShader(palette);c.drawRect(0,start,getWidth(),getHeight(),wash);wash.setShader(null);
    }
}
