package com.tarjamp.music;
public final class RebuildEngineTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void near(float a,float b){check(Math.abs(a-b)<.0001f,a+" != "+b);}
 public static void main(String[] args){
   SeekEngine e=new SeekEngine();
   e.update(1,10000,100000,true,1,1000);near(e.position(1100),.101f);
   e.begin(.5f,true,45,1100);near(e.drag(.5f,true,100),.101f);near(e.drag(.4f,true,100),.146f);
   e.update(1,10200,100000,true,1,1200);near(e.position(1200),.146f);
   check(e.commit(.146f,1200)==14600,"seek target");
   e.update(1,10300,100000,true,1,1300);near(e.position(1300),.147f);
   e.update(1,14700,100000,true,1,1400);check(e.position(1400)>=.147f,"seek acknowledgement");
   e.begin(.5f,false,45,1500);check(e.update(2,0,50000,false,1,1600),"new track cancels seek");near(e.position(1600),0);
   e.begin(0,false,45,1700);near(e.drag(.75f,false,100),.75f);e.cancel();near(e.position(1700),0);
   NavigationMotion.Frame f=new NavigationMotion.Frame();
   NavigationMotion.player(f,0,1800,false);near(f.newY,1800);near(f.oldY,0);
   NavigationMotion.player(f,.4f,1800,false);near(f.newY,1080);
   NavigationMotion.player(f,1,1800,true);near(f.oldY,1800);near(f.newY,0);
   for(float p:new float[]{0,.1f,.5f,.9f,1})for(float sign:new float[]{-1,1}){
     NavigationMotion.drag(f,p,1080,sign);near(Math.abs(f.oldX-f.newX)/1080,1);near(f.oldAlpha,1);near(f.newAlpha,1);
   }
   NavigationMotion.enter(f,.5f,18,false);near(f.oldAlpha,0);near(f.newX,9);near(f.newAlpha,.625f);
   check(!NavigationMotion.commit(.9f,4,true),"cancel always wins");
   check(NavigationMotion.commit(.4f,0,false),"distance commit");
   check(NavigationMotion.commit(.1f,1,false),"fast flick");
   for(float h:new float[]{300,600,1080})for(float w:new float[]{360,1080}){
     float edge=ArtworkGeometry.imageHeight(w,h,1f);
     near(ArtworkGeometry.reflectionEnd(edge,edge,h,0),edge);
     float previous=edge;
     for(int depth=1;depth<=100;depth++){float end=ArtworkGeometry.reflectionEnd(edge,edge,h,depth);check(end>=previous&&end<=h+.001f,"reflection grows downward only");near(ArtworkGeometry.imageHeight(w,h,1f),edge);previous=end;}
   }
   for(float p:new float[]{0f,.01f,.5f,.99f,1f}){
     float window=.2f;
     near(SeekEngine.local(p,SeekEngine.start(p,window),window),.5f);
   }
   near(ArtworkGeometry.reflectionEnd(500,500,1300,100),1000);
   near(ArtworkGeometry.reflectionEnd(500,500,1300,50),750);
   near(ArtworkGeometry.imageHeight(1080,1080,1),1080);
   near(ArtworkGeometry.fitScale(1000,1000,1080,800),.8f);
   near(ArtworkGeometry.fitScale(1200,600,1080,800),.9f);
   near(ArtworkGeometry.fitScale(600,1200,1080,800),800f/1200f);
   for(float available:new float[]{20,60,150,500,1080}){float span=NavigationMotion.gestureSpan(1080,available,24);check(span<=available,"gesture endpoint is reachable");check(span>0,"positive gesture distance");}
   System.out.println("RebuildEngineTest: timeline, seek cancellation, and navigation geometry passed");
 }
}
