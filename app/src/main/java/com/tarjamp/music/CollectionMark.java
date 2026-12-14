package com.tarjamp.music;
import android.graphics.*;
import android.view.View;

/** Vector emblems with layered highlights. All geometry is in a 100-unit square. */
final class CollectionMark extends View {
    final int kind;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path=new Path();
    CollectionMark(MainActivity h,int kind){super(h);this.kind=kind;}
    void color(int light,int middle,int dark){
        paint.setShader(new LinearGradient(23,8,66,95,new int[]{light,middle,dark},null,Shader.TileMode.CLAMP));
    }
    void solid(int c){paint.setShader(null);paint.setColor(c);}
    protected void onDraw(Canvas c){
        c.save();c.scale(getWidth()/100f,getHeight()/100f);
        if(kind<0){
            color(0xff008947,0xff00af48,0xff04df50);c.drawRect(0,0,100,100,paint);
            for(int i=0;i<5;i++){
                path.reset();path.moveTo(0,55+i*7);path.cubicTo(32,5+i*14,58,162-i*8,100,18+i*6);
                path.lineTo(100,100);path.lineTo(0,100);path.close();
                paint.setShader(new LinearGradient(0,10,99,70,new int[]{0x6465ff18,0x2200ff89,0x90aaff12},null,Shader.TileMode.CLAMP));
                c.drawPath(path,paint);
            }
        }else if(kind==0){
            c.rotate(-12,50,50);
            color(0xffffb496,0xffff4333,0xffa70a36);c.drawCircle(49,54,43,paint);
            color(0xffffdac2,0xffff5940,0xffec1235);c.drawCircle(52,48,42,paint);
            solid(0xfffff1dc);for(int i=0;i<5;i++){int x=26+i*11,y=new int[]{10,20,13,26,9}[i];c.drawRoundRect(x,49-y,x+7,49+y,4,4,paint);}
        }else if(kind==1){
            c.rotate(-8,50,50);color(0xffffedaa,0xffffb125,0xffc75900);c.drawRoundRect(6,14,48,49,10,10,paint);c.drawRoundRect(6,24,90,88,10,10,paint);
            solid(0xfffff4d0);c.drawRoundRect(14,32,87,74,6,6,paint);
            color(0xfffff399,0xffffc845,0xffed740b);c.skew(-.11f,0);c.drawRoundRect(16,39,103,88,10,10,paint);
        }else if(kind==2){
            color(0xffffbcff,0xffb169ff,0xff6024ca);c.drawCircle(50,30,23,paint);
            color(0xffefd8ff,0xffbb87ff,0xff6237f2);c.drawRoundRect(10,55,90,94,24,24,paint);
        }else if(kind==3){
            color(0xff9affff,0xff0099ff,0xff3820ce);c.drawCircle(50,50,45,paint);
            solid(0x66ffffff);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.5f);
            for(int r=24;r<42;r+=5)c.drawCircle(50,50,r,paint);
            paint.setStyle(Paint.Style.FILL);solid(0xffd0ffff);c.drawCircle(50,50,17,paint);solid(0xff14348c);c.drawCircle(50,50,6,paint);
        }else if(kind==4){
            c.rotate(9,50,50);color(0xffbdff95,0xff22e3a9,0xff058972);
            for(int i=0;i<3;i++)c.drawRoundRect(8+i*4,11+i*28,90-i*5,30+i*28,10,10,paint);
        }else{
            c.rotate(-15,50,50);path.reset();path.moveTo(50,92);path.cubicTo(-41,38,26,-15,50,27);path.cubicTo(76,-15,141,38,50,92);
            color(0xffffcaa7,0xffff4268,0xffbc0046);c.drawPath(path,paint);
        }
        c.restore();
    }
}
