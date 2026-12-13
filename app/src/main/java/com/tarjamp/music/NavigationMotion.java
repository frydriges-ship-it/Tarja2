package com.tarjamp.music;

/** Single coordinate system for all navigation. No card scaling or wipe masks. */
final class NavigationMotion {
 static final class Frame {
   float oldX,oldY,newX,newY,oldAlpha,newAlpha;
   void set(float ox,float oy,float nx,float ny,float oa,float na){oldX=ox;oldY=oy;newX=nx;newY=ny;oldAlpha=oa;newAlpha=na;}
 }
 static float clamp(float p){return Math.max(0,Math.min(1,p));}
 static void player(Frame f,float p,float height,boolean closing){
   p=clamp(p);height=Math.max(0,height);
   f.set(0,closing?height*p:0,0,closing?0:height*(1-p),1,1);
 }
 static void drag(Frame f,float p,float width,float sign){
   p=clamp(p);float distance=Math.max(0,width)*(sign<0?-1:1);
   f.set(distance*p,0,-distance*(1-p),0,1,1);
 }
 /** On tap the new content enters without retaining a duplicate behind it. */
 static void enter(Frame f,float p,float pixels,boolean back){
   p=clamp(p);f.set(0,0,Math.max(0,pixels)*(back?-1:1)*(1-p),0,0,.25f+.75f*p);
 }
 static float gestureSpan(float extent,float available,float minimum){return Math.max(1,Math.min(Math.max(1,available),Math.max(minimum,Math.min(extent*.65f,available*.90f))));}
 static boolean commit(float fraction,float velocity,boolean cancelled){
   return !cancelled&&(clamp(fraction)>=.30f||fraction>=.035f&&velocity>=.75f);
 }
}
