package com.tarjamp.music;
public final class ViewportRevealTest {
  static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
  public static void main(String[] args){
    check(ViewportReveal.fraction(0,100,300,56)==1,"fully visible");
    check(ViewportReveal.fraction(300,400,300,56)==0,"outside");
    check(ViewportReveal.fraction(-100,0,300,56)==0,"above");
    float last=0;
    for(int y=0;y<=56;y++){float a=ViewportReveal.fraction(300-y,400-y,300,56);check(a>=last&&a<=1,"continuous monotone opacity");last=a;}
    check(ViewportReveal.offset(0)==1&&ViewportReveal.offset(1)==0,"exact rest pose");
    check(ViewportReveal.offset(.7f)<0,"small spring overshoot");
    check(ViewportReveal.edgeFraction(0,0,500,110)==0,"top edge");
    check(ViewportReveal.edgeFraction(250,0,500,110)==1,"interior");
    check(ViewportReveal.edgeFraction(40,0,500,110)==ViewportReveal.edgeFraction(460,0,500,110),"symmetric reveal");
    float reveal=0;
    for(int i=0;i<60;i++){float next=ViewportReveal.approach(reveal,1,16);check(next>=reveal&&next<=1,"continuous approach");reveal=next;}
    check(reveal==1,"settles fully visible");
    float partial=ViewportReveal.approach(.7f,.1f,16);
    check(partial<.7f&&partial>.1f,"reverse does not snap");
    check(ViewportReveal.approach(partial,1,16)>partial,"interrupted reverse recovers");
    System.out.println("Viewport edge spring verified");
  }
}
