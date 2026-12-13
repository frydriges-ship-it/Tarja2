package com.tarjamp.music;

/** The image bounds are independent of reflection settings. */
final class ArtworkGeometry {
 static final int MAX_DEPTH=60;
 static float imageHeight(float width,float height,float scale){
   return Math.max(0,Math.min(width*Math.max(0,scale),height*.77f));
 }
 static float reflectionEnd(float edge,float imageHeight,float viewportHeight,int depth){
   float room=Math.max(0,viewportHeight-edge);
   float maximum=Math.min(room,imageHeight*MAX_DEPTH/100f);
   return edge+maximum*Math.max(0,Math.min(MAX_DEPTH,depth))/MAX_DEPTH;
 }
}
