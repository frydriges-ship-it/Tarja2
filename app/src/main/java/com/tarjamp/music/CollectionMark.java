package com.tarjamp.music;


import android.graphics.*;
import android.view.View;

/** A single clipped, translucent light sweep over the collection banner. */
final class CollectionMark extends View {
    final MainActivity host;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path wave=new Path();
    final Matrix transform=new Matrix();
    Shader base,glint,glass;
    final Rect visible=new Rect();
    CollectionMark(MainActivity h){super(h);host=h;setWillNotDraw(false);}
    protected void onSizeChanged(int w,int h,int oldW,int oldH){
        if(w<=0||h<=0)return;
        base=new LinearGradient(0,0,w,h,new int[]{0xff007546,0xff00a943,0xff57ce25},null,Shader.TileMode.CLAMP);
        glass=new LinearGradient(0,0,0,h,new int[]{0x47ffffff,0x04ffffff,0x1800130d,0x33002214},new float[]{0,.32f,.68f,1},Shader.TileMode.CLAMP);
        glint=new LinearGradient(-w*.35f,0,w*.35f,h,new int[]{0x00ffffff,0x32ffffff,0x00ffffff},null,Shader.TileMode.CLAMP);
    }
    NativeMotion.Handle cycle;
    float phaseTime;
    void stopLight(){if(cycle!=null){cycle.cancel();cycle=null;}}
    protected void onDetachedFromWindow(){stopLight();super.onDetachedFromWindow();}
    protected void onWindowVisibilityChanged(int v){
        super.onWindowVisibilityChanged(v);
        if(v!=VISIBLE)stopLight();else invalidate();
    }
    protected void onDraw(Canvas c){
        if(base==null)return;
        float w=getWidth(),h=getHeight();
        boolean animate=host.motionFor("backgroundMotion")&&MotionUi.systemEnabled()&&getWindowVisibility()==VISIBLE&&isShown()&&getLocalVisibleRect(visible);
        if(animate&&cycle==null)cycle=NativeMotion.linearFloat(0,1,7400,p->{
            if(!isShown()||!getLocalVisibleRect(visible)){stopLight();return;}
            phaseTime=p;invalidate();
        },()->{cycle=null;invalidate();});
        if(!animate)stopLight();
        float t=animate?phaseTime:.32f;
        float phase=(float)Math.sin(t*2*Math.PI);
        paint.setShader(base);c.drawRect(0,0,w,h,paint);paint.setShader(null);
        for(int i=0;i<3;i++){
            wave.reset();wave.moveTo(0,h*(.58f+i*.12f));
            wave.cubicTo(.35f*w,h*(.1f+.35f*phase),.62f*w,h*(1.55f-.25f*phase),w,h*(.24f+.16f*i+.14f*phase));
            wave.lineTo(w,h);wave.lineTo(0,h);wave.close();
            paint.setColor(i==0?0x345cfb99:i==1?0x465fff43:0x669eff30);c.drawPath(wave,paint);
        }
        paint.setColor(Color.WHITE);paint.setShader(glass);c.drawRect(0,0,w,h,paint);
        transform.setTranslate(w*(t*2-.5f),0);glint.setLocalMatrix(transform);
        paint.setShader(glint);c.drawRect(0,0,w,h,paint);

    }
}
