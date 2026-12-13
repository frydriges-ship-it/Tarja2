package com.tarjamp.music;

/** The image bounds are independent of reflection settings. */
final class ArtworkGeometry {
 static final int MAX_DEPTH=100;
 static float imageHeight(float width,float height,float scale){
   return Math.max(0,Math.min(width*Math.max(0,scale),height));
 }
 static float fitScale(float bitmapWidth,float bitmapHeight,float availableWidth,float availableHeight){
   return Math.max(0,Math.min(availableWidth/Math.max(1,bitmapWidth),availableHeight/Math.max(1,bitmapHeight)));
 }
 static float reflectionEnd(float edge,float imageHeight,float viewportHeight,int depth){
   float room=Math.max(0,viewportHeight-edge);
   return edge+Math.min(room,imageHeight*Math.max(0,Math.min(MAX_DEPTH,depth))/100f);
 }
}
