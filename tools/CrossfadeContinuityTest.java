package com.tarjamp.music;
public final class CrossfadeContinuityTest {
  public static void main(String[] args) {
    for(int mode=0;mode<3;mode++) {
      float priorA=1,priorB=0;
      for(int i=0;i<=1000;i++) {
        float f=i/1000f,a=FadeCurve.incoming(1-f,mode),b=FadeCurve.incoming(f,mode),h=FadeCurve.overlapHeadroom(a,b,1,1);
        a*=h;b*=h;
        if(!Float.isFinite(a)||!Float.isFinite(b)||a<0||b<0||a+b>1.1501f||Math.abs(a-priorA)>.006f||Math.abs(b-priorB)>.006f)throw new AssertionError("discontinuous fade "+mode+" "+i);
        priorA=a;priorB=b;
      }
      if(priorA>.00001f||Math.abs(priorB-1)>.00001f)throw new AssertionError("broken endpoint");
    }
    if(FadeCurve.window(5000,1000,1)!=500||FadeCurve.window(0,1000,1)!=0||FadeCurve.overlapHeadroom(1.6f,0,1.6f,1)!=1)throw new AssertionError("fade bound or gain");
    System.out.println("Crossfade continuity, headroom and short-track bounds passed");
  }
}
