package com.tarjamp.music;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.*;
import java.util.function.Consumer;
/** Bounded background queue; the UI captures pixels, never runs the blur passes. */
final class FrostWorker {
 static final Handler MAIN=new Handler(Looper.getMainLooper());
 static final ThreadPoolExecutor EXEC=new ThreadPoolExecutor(1,1,15,TimeUnit.SECONDS,new ArrayBlockingQueue<>(4),r->{Thread t=new Thread(r,"TarjaFrost");t.setDaemon(true);t.setPriority(Thread.NORM_PRIORITY-2);return t;});
 static boolean submit(Bitmap b,int radius,Consumer<Bitmap> done){
   try{EXEC.execute(()->{Bitmap result=b;try{if(radius>0){GlassLens.soften(b,radius);GlassLens.soften(b,radius);}}catch(RuntimeException|OutOfMemoryError ex){result=null;}final Bitmap ready=result;MAIN.post(()->done.accept(ready));});return true;}catch(RejectedExecutionException ex){return false;}
 }
}
