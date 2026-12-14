package com.tarjamp.music;

import android.graphics.*;
import android.view.View;

/** Independent drawing pass. The stage and controls never inherit artwork zoom. */
final class PlayerSurface extends View {
    private final MainActivity host;
    private final CoverCarousel art;
    private final int[] target=new int[2],origin=new int[2];
    private final Paint wash=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge=new Paint(Paint.ANTI_ALIAS_FLAG);
    private int lastWidth,lastHeight,lastTint;
    private Shader lower;
    PlayerSurface(MainActivity host,CoverCarousel art){
        super(host);
        this.host=host;this.art=art;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        edge.setColor(0x24ffffff);
        edge.setStrokeWidth(1);
        art.reflectionLayer=this;
    }
    @Override protected void onDraw(Canvas c){
        if(!art.isAttachedToWindow()||art.getWidth()==0||art.getHeight()==0)return;
        if(host.service==null||host.service.current()==null)return;
        art.getLocationInWindow(target);
        getLocationInWindow(origin);
        int x=target[0]-origin[0],y=target[1]-origin[1];
        int w=art.getWidth(),h=Math.min(w,art.getHeight());
        int save=c.save();
        c.translate(x,y);
        if(art.fullBleed&&art.getAlpha()>0)art.drawSceneArtwork(c);
        art.drawReflection(c,getHeight()-y);
        if(art.fullBleed&&host.fg!=0&&Color.luminance(host.fg)>.4f){
            int room=Math.max(1,getHeight()-y-h);
            int tint=host.ambient;
            if(lower==null||room!=lastHeight||lastWidth!=w||lastTint!=tint){
                int ink=Color.rgb(Color.red(tint)/5,Color.green(tint)/5,Color.blue(tint)/5);
                lower=new LinearGradient(0,0,0,room,new int[]{ink&0xffffff,
                    (ink&0xffffff)|0x60000000,(ink&0xffffff)|0xba000000},
                    new float[]{0,.32f,1},Shader.TileMode.CLAMP);
                lastWidth=w;lastHeight=room;lastTint=tint;
            }
            c.translate(0,h);
            wash.setShader(lower);
            c.drawRect(0,0,w,room,wash);
            if(art.mirrorOpacity>0&&art.mirrorDepth>0)c.drawLine(0,.5f,w,.5f,edge);
        }
        c.restoreToCount(save);
    }
}
