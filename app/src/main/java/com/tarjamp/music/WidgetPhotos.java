package com.tarjamp.music;
import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.util.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
/** Content-addressed local widget photos. Decoding is bounded and never occurs on the UI thread. */
final class WidgetPhotos{
 static final ExecutorService io=Executors.newSingleThreadExecutor();
 static final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(16*1024*1024){protected int sizeOf(String key,Bitmap b){return b.getByteCount();}};
 static final Map<String,ArrayList<Runnable>> waiting=new HashMap<>();
 static final Set<String> missing=new HashSet<>();
 static String valid(String key){return key!=null&&key.matches("[a-f0-9]{64}")?key:"";}
 static File file(Context c,String key){return new File(new File(c.getFilesDir(),"widget-photos"),key+".jpg");}
 static Bitmap decode(Context c,Uri uri)throws IOException{BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(InputStream in=c.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();BitmapFactory.decodeStream(in,null,o);}if(o.outWidth<=0||o.outHeight<=0||o.outWidth>20000||o.outHeight>20000)throw new IOException("Image size");int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>1440)sample*=2;o.inSampleSize=sample;o.inJustDecodeBounds=false;try(InputStream in=c.getContentResolver().openInputStream(uri)){Bitmap b=BitmapFactory.decodeStream(in,null,o);if(b==null)throw new IOException();return b;}}
 static String importImage(Context c,Uri uri)throws Exception{Bitmap raw=decode(c,uri);float scale=Math.min(1,960f/Math.max(raw.getWidth(),raw.getHeight()));Bitmap b=scale<1?Bitmap.createScaledBitmap(raw,Math.max(1,Math.round(raw.getWidth()*scale)),Math.max(1,Math.round(raw.getHeight()*scale)),true):raw;if(b!=raw)raw.recycle();ByteArrayOutputStream data=new ByteArrayOutputStream();if(!b.compress(Bitmap.CompressFormat.JPEG,86,data))throw new IOException();byte[] bytes=data.toByteArray();byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(bytes);StringBuilder name=new StringBuilder();for(byte v:hash)name.append(String.format(Locale.ROOT,"%02x",v&255));String key=name.toString();File target=file(c,key);if(!target.getParentFile().exists()&&!target.getParentFile().mkdirs())throw new IOException();if(!target.exists()){AtomicFile f=new AtomicFile(target);FileOutputStream out=null;try{out=f.startWrite();out.write(bytes);f.finishWrite(out);out=null;}finally{if(out!=null)f.failWrite(out);}}cache.put(key,b);synchronized(waiting){missing.remove(key);}return key;}
 static Bitmap cachedOrLoad(Context context,String raw,Runnable onReady){String key=valid(raw);if(key.isEmpty())return null;Bitmap b=cache.get(key);if(b!=null)return b;Context c=context.getApplicationContext();synchronized(waiting){if(missing.contains(key))return null;if(waiting.containsKey(key)){ArrayList<Runnable> callbacks=waiting.get(key);if(callbacks.size()<24)callbacks.add(onReady);return null;}ArrayList<Runnable> callbacks=new ArrayList<>();callbacks.add(onReady);waiting.put(key,callbacks);}io.execute(()->{Bitmap result=BitmapFactory.decodeFile(file(c,key).getAbsolutePath());if(result!=null)cache.put(key,result);ArrayList<Runnable> callbacks;synchronized(waiting){callbacks=waiting.remove(key);if(result==null)missing.add(key);}if(result!=null&&callbacks!=null)new Handler(Looper.getMainLooper()).post(()->{for(Runnable callback:callbacks)callback.run();});});return null;}
}
