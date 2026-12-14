package com.tarjamp.music;

import android.graphics.*;

/** Two independent animated landscapes. All layers share the host timeline and audio envelope. */
final class WaveScene {
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path ribbon=new Path();
    private final LinearGradient[] fill=new LinearGradient[3];
    private final int[] rims=new int[3];
    private int lastWidth,lastHeight,lastMode,lastTint;
    private static int mix(int a,int b,float f){
        return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),
               (int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));
    }
    void render(Canvas c,int mode,int tint,int w,int h,float edge,float time,float energy){
        if(mode==0||w<1||h<1)return;
        boolean sea=mode==1;
        if(w!=lastWidth||h!=lastHeight||mode!=lastMode||tint!=lastTint){
            lastWidth=w;lastHeight=h;lastMode=mode;lastTint=tint;
            for(int i=0;i<3;i++){
                int color=mix(tint,sea?(i==0?0xff3f72da:i==1?0xff26d8d2:0xff69caff):
                    (i==0?0xffae76ff:i==1?0xff36e9ce:0xff698cff),.72f);
                rims[i]=mix(color,Color.WHITE,.44f);
                fill[i]=new LinearGradient(0,0,0,h,
                    new int[]{color&0xffffff, (color&0xffffff)|0x99000000,0x10132647,0x00081223},
                    new float[]{0,.44f,.72f,1}, Shader.TileMode.CLAMP);
            }
        }
        float anchor=Math.min(h*.62f,Math.max(h*.31f,edge));
        float amp=Math.min(w,h)*(.064f+energy*.045f);
        for(int i=0;i<3;i++){
            ribbon.reset();
            for(int j=0;j<=64;j++){
                float u=j/64f;
                double phase=time*(.94+i*.26)+i*2.15;
                float crest=(float)(Math.sin(u*6.28+phase)*.63+Math.sin(u*11.3-phase*.7)*.34);
                float y=anchor+(i-1)*amp*.75f+amp*crest;
                if(!sea)y+=amp*(float)(Math.sin(17*u+phase*.6)+2.4*(u-.5)*Math.cos(phase*.4));
                if(j==0)ribbon.moveTo(0,y);else ribbon.lineTo(u*w,y);
            }
            brush.setStyle(Paint.Style.STROKE);brush.setShader(null);brush.setColor(rims[i]);
            brush.setStrokeWidth(Math.max(1,w*.002f));brush.setAlpha(165);c.drawPath(ribbon,brush);
            if(!sea)for(int j=1;j<=12;j++){
                int save=c.save();c.translate(0,-amp*j*.24f);
                brush.setAlpha(100-j*8);brush.setStrokeWidth(amp*.25f);c.drawPath(ribbon,brush);c.restoreToCount(save);
            }
            ribbon.lineTo(w,h);ribbon.lineTo(0,h);ribbon.close();
            brush.setStyle(Paint.Style.FILL);brush.setShader(fill[i]);brush.setAlpha(sea?185:88);c.drawPath(ribbon,brush);
        }
    }
}
