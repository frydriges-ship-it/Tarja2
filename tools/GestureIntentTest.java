package com.tarjamp.music;
public final class GestureIntentTest {
    static void yes(boolean condition){if(!condition)throw new AssertionError();}
    public static void main(String[] args){
        GestureIntent g=new GestureIntent();
        yes(g.update(3,5,8)==0);yes(g.update(10,10,8)==0);
        yes(g.update(15,35,8)==GestureIntent.VERTICAL);yes(g.update(90,5,8)==GestureIntent.VERTICAL);
        g.reset();yes(g.update(-30,4,8)==GestureIntent.HORIZONTAL);
        yes(GestureIntent.page(-.09f,-600,500)==1);
        yes(GestureIntent.page(.55f,0,500)==-1);yes(GestureIntent.page(.09f,0,500)==0);
        yes(GestureIntent.collapse(.8f,-700,1f,360));
        yes(!GestureIntent.collapse(.2f,700,0f,360));
        yes(GestureIntent.projectReveal(.47f,0f,.05f)==.47f);
        yes(GestureIntent.projectReveal(.8f,3f,.05f)==1f);
        yes(GestureIntent.projectReveal(.2f,-3f,.05f)==0f);
        yes(GestureIntent.projectReveal(.5f,.5f,.05f)>.5f);
        yes(GestureIntent.smoothRange(.1f,.13f,.64f)==0f);
        yes(GestureIntent.smoothRange(.9f,.13f,.64f)==1f);
        System.out.println("GestureIntent: slop, axis lock, snap and velocity passed");
    }
}
