package com.tarjamp.music;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
/** System metadata artwork is independent of the Activity and bounded for Binder. */
final class SessionArtwork {
 static File custom(Context c,Track t){return new File(c.getFilesDir(),"art-"+UUID.nameUUIDFromBytes(("album:"+t.album).getBytes(StandardCharsets.UTF_8))+".jpg");}
 static Bitmap load(Context c,Track t){
  File f=custom(c,t);Bitmap b=null;
  try{if(f.isFile()){BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getPath(),o);o.inJustDecodeBounds=false;o.inSampleSize=sample(o);b=BitmapFactory.decodeFile(f.getPath(),o);}}catch(Exception ignored){}
  if(b==null){MediaMetadataRetriever r=new MediaMetadataRetriever();try{r.setDataSource(c,t.uri);byte[] bytes=r.getEmbeddedPicture();if(bytes!=null){BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);o.inJustDecodeBounds=false;o.inSampleSize=sample(o);b=BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);}}catch(Exception ignored){}finally{try{r.release();}catch(Exception ignored){}}}
  if(b==null)return null;int max=Math.max(b.getWidth(),b.getHeight());if(max<=384)return b;float scale=384f/max;return Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*scale)),Math.max(1,Math.round(b.getHeight()*scale)),true);
 }
 static int sample(BitmapFactory.Options o){int n=1;while(Math.max(o.outWidth,o.outHeight)/n>768)n*=2;return n;}
}
