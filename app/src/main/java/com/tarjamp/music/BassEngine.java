package com.tarjamp.music;
import android.content.Context;
import android.os.ParcelFileDescriptor;
import java.lang.reflect.*;
import java.util.*;
/** One floating-point BASSmix output with two independent decoding sources. SDK is supplied by the official build download. */
final class BassEngine{
 static final java.util.concurrent.Semaphore DEVICE_LEASE=new java.util.concurrent.Semaphore(1,true);
 final Context context;final int rate;Class<?> api,mix;int mixer;boolean leased;Source current,next,tail;float tailGain=1;boolean started;volatile boolean closed;final Object decodeLock=new Object();int decoding;final Set<Source> staged=new HashSet<>();
 final Map<String,Method> methods=new java.util.concurrent.ConcurrentHashMap<>();final Map<String,Integer> flags=new java.util.concurrent.ConcurrentHashMap<>();
 final int[] eqHandles=new int[10];final Object[] eqParams=new Object[10];AudioTuning.Processor processor;Object dspCallback;int dspHandle;String tuningStatus="Не подключено";
 static final class Source{int handle;ParcelFileDescriptor file;java.io.File transientFile;int duration,frequency;boolean attached;float volumeTarget=Float.NaN;}
 BassEngine(Context c,int rate)throws Exception{context=c;this.rate=rate;api=Class.forName("com.un4seen.bass.BASS");mix=Class.forName("com.un4seen.bass.BASSmix");if(!bool(api,"BASS_Init",-1,rate,0))throw new IllegalStateException("BASS_Init");try{call(api,"BASS_PluginLoad","libbassflac.so",0);}catch(Throwable ignored){}try{mixer=num(mix,"BASS_Mixer_StreamCreate",rate,2,flag(api,"BASS_SAMPLE_FLOAT")|flag(mix,"BASS_MIXER_NONSTOP"));if(mixer==0)throw new IllegalStateException("BASSmix");}catch(Throwable e){try{call(api,"BASS_Free");}catch(Throwable ignored){}throw new IllegalStateException(e);}}
 static BassEngine openExclusive(Context context,int rate,Track track,int position,AudioTuning snapshot)throws Exception{DEVICE_LEASE.acquire();BassEngine engine=null;try{engine=new BassEngine(context,rate);engine.leased=true;if(!engine.open(track,position))throw new IllegalStateException("Декодер не открыл файл");engine.installTuning(snapshot);return engine;}catch(Throwable failure){if(engine!=null)engine.close();else DEVICE_LEASE.release();if(failure instanceof Exception)throw (Exception)failure;throw new IllegalStateException("BASS initialization",failure);}}
 boolean installTuning(AudioTuning tuning){try{Class<?> type=Class.forName("com.un4seen.bass.BASS$BASS_DX8_PARAMEQ");for(int i=0;i<10;i++){eqHandles[i]=num(api,"BASS_ChannelSetFX",mixer,flag(api,"BASS_FX_DX8_PARAMEQ"),20-i);if(eqHandles[i]==0)throw new IllegalStateException("EQ "+i);eqParams[i]=type.getDeclaredConstructor().newInstance();}processor=new AudioTuning.Processor(rate);Class<?> proc=Class.forName("com.un4seen.bass.BASS$DSPPROC");dspCallback=Proxy.newProxyInstance(proc.getClassLoader(),new Class<?>[]{proc},(o,method,args)->{if(method.getName().equals("DSPPROC")){processor.process((java.nio.ByteBuffer)args[2],((Number)args[3]).intValue());return null;}if(method.getName().equals("hashCode"))return System.identityHashCode(o);if(method.getName().equals("equals"))return o==args[0];return "Tarja DSP";});dspHandle=num(api,"BASS_ChannelSetDSP",mixer,dspCallback,null,-10);if(dspHandle==0)throw new IllegalStateException("DSP");if(!updateTuning(tuning))throw new IllegalStateException("parameters");return true;}catch(Throwable e){removeTuning();tuningStatus="DSP недоступен: "+e.getClass().getSimpleName();return false;}}
 boolean updateTuning(AudioTuning t){if(processor==null||dspHandle==0)return false;try{for(int i=0;i<10;i++){Object v=eqParams[i];Class<?> c=v.getClass();c.getField("fCenter").setFloat(v,Math.min(rate*.45f,t.hz[i]));c.getField("fBandwidth").setFloat(v,t.width[i]);c.getField("fGain").setFloat(v,t.enabled&&t.bandOn[i]&&!t.software(i)?t.gain[i]/10f:0);if(!bool(api,"BASS_FXSetParameters",eqHandles[i],v))throw new IllegalStateException("EQ "+i);}processor.state=t.state(rate);tuningStatus="Подключено · 10 полос + Float DSP";return true;}catch(Throwable e){removeTuning();tuningStatus="DSP отключён: ошибка параметров";return false;}}
 void removeTuning(){try{if(dspHandle!=0)call(api,"BASS_ChannelRemoveDSP",mixer,dspHandle);}catch(Throwable ignored){}dspHandle=0;for(int i=0;i<eqHandles.length;i++){try{if(eqHandles[i]!=0)call(api,"BASS_ChannelRemoveFX",mixer,eqHandles[i]);}catch(Throwable ignored){}eqHandles[i]=0;eqParams[i]=null;}dspCallback=null;processor=null;}
 static Class<?> box(Class<?> c){if(c==int.class)return Integer.class;if(c==long.class)return Long.class;if(c==float.class)return Float.class;if(c==double.class)return Double.class;if(c==boolean.class)return Boolean.class;return c;}
 Object call(Class<?> type,String name,Object... args){try{StringBuilder key=new StringBuilder(type.getName()).append(name);for(Object a:args)key.append(':').append(a==null?"null":a.getClass().getName());String k=key.toString();Method found=methods.get(k);if(found==null){for(Method m:type.getMethods()){if(!m.getName().equals(name)||m.getParameterCount()!=args.length||!Modifier.isStatic(m.getModifiers()))continue;Class<?>[] ps=m.getParameterTypes();boolean ok=true;for(int i=0;i<ps.length;i++)if(args[i]!=null&&!box(ps[i]).isInstance(args[i])){ok=false;break;}if(ok){found=m;break;}}if(found==null)throw new NoSuchMethodException(name);methods.put(k,found);}return found.invoke(null,args);}catch(Throwable e){throw new IllegalStateException(name,e);}}
 int flag(Class<?> c,String name){String key=c.getName()+":"+name;Integer cached=flags.get(key);if(cached!=null)return cached;try{int value=c.getField(name).getInt(null);flags.put(key,value);return value;}catch(Exception e){throw new IllegalStateException(name,e);}}
 int num(Class<?> c,String name,Object... a){return ((Number)call(c,name,a)).intValue();}
 long lng(Class<?> c,String name,Object... a){return ((Number)call(c,name,a)).longValue();}
 boolean bool(Class<?> c,String name,Object... a){return Boolean.TRUE.equals(call(c,name,a));}
 // The provider exposes a forward-only pipe by default; BASS requires a seekable file.
 // Only an explicitly played track reaches this path, never a discovery scan.
 java.io.File bufferRemote(Track t)throws java.io.IOException{
   java.io.File dir=new java.io.File(context.getCacheDir(),"murglar-playback");if(!dir.exists()&&!dir.mkdirs())throw new java.io.IOException("Cache directory");
   java.io.File[] stale=dir.listFiles();if(stale!=null)for(java.io.File old:stale)if(System.currentTimeMillis()-old.lastModified()>86400000L)old.delete();
   java.io.File temp=java.io.File.createTempFile("track-", ".audio",dir);boolean done=false;
   try{try{context.getContentResolver().call(android.net.Uri.parse("content://"+MurglarFeed.AUTHORITY),"registerOpenMode","PIPE",null);}catch(RuntimeException ignored){}
     try(java.io.InputStream in=context.getContentResolver().openInputStream(t.uri);java.io.FileOutputStream out=new java.io.FileOutputStream(temp)){if(in==null)throw new java.io.IOException("No provider stream");byte[] data=new byte[65536];long total=0;int n;while((n=in.read(data))!=-1){if(Thread.currentThread().isInterrupted()||closed)throw new java.io.InterruptedIOException();total+=n;if(total>128L*1024*1024)throw new java.io.IOException("Track exceeds temporary buffer limit");out.write(data,0,n);}if(total==0)throw new java.io.IOException("Empty provider stream");}
     done=true;return temp;
   }finally{if(!done)temp.delete();}
 }
 Source decode(Track t){Source s=new Source();try{if(MurglarFeed.remote(t)){s.transientFile=bufferRemote(t);s.file=ParcelFileDescriptor.open(s.transientFile,ParcelFileDescriptor.MODE_READ_ONLY);}else s.file=context.getContentResolver().openFileDescriptor(t.uri,"r");if(s.file==null){free(s);return null;}s.handle=num(api,"BASS_StreamCreateFile",s.file,0L,0L,flag(api,"BASS_STREAM_DECODE")|flag(api,"BASS_SAMPLE_FLOAT"));if(s.handle==0){free(s);return null;}long len=lng(api,"BASS_ChannelGetLength",s.handle,flag(api,"BASS_POS_BYTE"));s.duration=(int)Math.round(((Number)call(api,"BASS_ChannelBytes2Seconds",s.handle,len)).doubleValue()*1000);if(s.duration<=0)s.duration=(int)t.duration;try{Object info=Class.forName("com.un4seen.bass.BASS$BASS_CHANNELINFO").getDeclaredConstructor().newInstance();if(bool(api,"BASS_ChannelGetInfo",s.handle,info))s.frequency=info.getClass().getField("freq").getInt(info);}catch(Throwable ignored){}try{call(api,"BASS_ChannelSetAttribute",s.handle,flag(api,"BASS_ATTRIB_SRC"),5f);}catch(Throwable ignored){}return s;}catch(Throwable e){free(s);return null;}}
 boolean attach(Source s){if(s==null)return false;if(s.attached)return true;s.attached=bool(mix,"BASS_Mixer_StreamAddChannel",mixer,s.handle,0);return s.attached;}
 void free(Source s){if(s==null)return;try{if(s.attached)call(mix,"BASS_Mixer_ChannelRemove",s.handle);}catch(Throwable ignored){}try{if(s.handle!=0)call(api,"BASS_StreamFree",s.handle);}catch(Throwable ignored){}try{if(s.file!=null)s.file.close();}catch(Exception ignored){}if(s.transientFile!=null)s.transientFile.delete();}
 boolean open(Track t,int pos){current=decode(t);if(current==null||!attach(current))return false;if(pos>0)seek(pos);return true;}
 /** Decode an unattached source on the preparation worker; BASS_Free is deferred until that worker releases its lease. */
 Source decodeDetached(Track t){synchronized(decodeLock){if(closed)return null;decoding++;}Source result=null;try{result=decode(t);synchronized(decodeLock){if(closed){free(result);result=null;}else if(result!=null)staged.add(result);}return result;}finally{boolean finish;synchronized(decodeLock){decoding--;finish=closed&&decoding==0;}if(finish)finishClose();}}
 boolean acceptPrepared(Source s){if(s==null)return false;synchronized(decodeLock){if(closed||!staged.remove(s))return false;cancelNext();next=s;return true;}}
 void discardDetached(Source s){if(s==null)return;synchronized(decodeLock){if(!closed&&staged.remove(s))free(s);}}
 boolean switchWithPreparedTail(){Source incoming=next;if(incoming==null||incoming.attached)return false;setVolume(incoming,0);if(!attach(incoming))return false;next=null;clearTail();tail=current;current=incoming;return true;}
 boolean beginFade(){if(next==null)return false;setVolume(next,0);return attach(next);}
 boolean adopt(){if(next==null)return false;if(!attach(next))return false;Source old=current;current=next;next=null;free(old);return true;}
 boolean switchWithTail(Track t){Source incoming=decode(t);if(incoming==null)return false;setVolume(incoming,0);if(!attach(incoming)){free(incoming);return false;}clearTail();tail=current;current=incoming;return true;}
 void clearTail(){free(tail);tail=null;}
 void master(float overall,float pan){try{call(api,"BASS_ChannelSetAttribute",mixer,flag(api,"BASS_ATTRIB_VOL"),Math.max(0,Math.min(1,overall)));call(api,"BASS_ChannelSetAttribute",mixer,flag(api,"BASS_ATTRIB_PAN"),pan);}catch(Throwable ignored){}}
 int fadeProfile;
 void manualVolumes(float overall,float pan,float gain,float f){master(overall,pan);float a=tailGain*FadeCurve.incoming(1-f,fadeProfile),b=gain*FadeCurve.incoming(f,fadeProfile),head=FadeCurve.overlapHeadroom(a,b,tailGain,gain);rampVolume(current,b*head);rampVolume(tail,a*head);}
 void cancelNext(){Source n=next;next=null;free(n);}
 boolean play(){try{started=bool(api,"BASS_ChannelPlay",mixer,false);return started;}catch(Throwable e){return false;}}
 // Read only the audible mixer buffer, never a decoding source. No microphone or extra decoder.
 boolean visualData(java.nio.ByteBuffer buffer,boolean fft){
   if(closed||!started||mixer==0)return false;
   try{buffer.clear();int length=fft?flag(api,"BASS_DATA_FFT2048"):(buffer.capacity()|flag(api,"BASS_DATA_FLOAT"));
       int read=num(api,"BASS_ChannelGetData",mixer,buffer,length);
       if(read<=0)return false;
       if(!fft)for(int i=Math.min(buffer.capacity(),read)&~3;i<buffer.capacity();i+=4)buffer.putFloat(i,0f);
       return true;
   }catch(Throwable ignored){return false;}
 }
 boolean playing(){try{return started&&num(api,"BASS_ChannelIsActive",mixer)==flag(api,"BASS_ACTIVE_PLAYING");}catch(Throwable e){return false;}}
 void pause(){started=false;try{call(api,"BASS_ChannelPause",mixer);}catch(Throwable ignored){}}
 int position(){if(current==null)return 0;try{long n=lng(mix,"BASS_Mixer_ChannelGetPosition",current.handle,flag(api,"BASS_POS_BYTE"));if(n<0)return 0;return Math.max(0,Math.min(current.duration,(int)Math.round(((Number)call(api,"BASS_ChannelBytes2Seconds",current.handle,n)).doubleValue()*1000)));}catch(Throwable e){return 0;}}
 int duration(){return current==null?0:current.duration;}
 boolean ended(){if(current==null)return false;try{return position()>=Math.max(0,duration()-35)||num(mix,"BASS_Mixer_ChannelIsActive",current.handle)==flag(api,"BASS_ACTIVE_STOPPED");}catch(Throwable e){return position()>=Math.max(0,duration()-35);}}
 boolean seek(int ms){if(current==null)return false;try{int mode=flag(api,"BASS_POS_BYTE");long pos=lng(api,"BASS_ChannelSeconds2Bytes",current.handle,Math.max(0,Math.min(ms,Math.max(0,current.duration-20)))/1000d);if(pos<0)return false;int reset=0x10000;try{reset=flag(mix,"BASS_POS_MIXER_RESET");}catch(Throwable ignored){}boolean ok=bool(mix,"BASS_Mixer_ChannelSetPosition",current.handle,pos,mode|reset);if(!ok){ok=bool(mix,"BASS_Mixer_ChannelSetPosition",current.handle,pos,mode);if(ok)call(api,"BASS_ChannelSetPosition",mixer,0L,mode);}if(!ok){if(current.attached){bool(mix,"BASS_Mixer_ChannelRemove",current.handle);current.attached=false;}ok=bool(api,"BASS_ChannelSetPosition",current.handle,pos,mode);if(!attach(current))return false;if(ok)call(api,"BASS_ChannelSetPosition",mixer,0L,mode);}return ok;}catch(Throwable e){return false;}}
 void setVolume(Source s,float v){if(s!=null)try{float value=Math.max(0,Math.min(2,v));call(api,"BASS_ChannelSetAttribute",s.handle,flag(api,"BASS_ATTRIB_VOL"),value);s.volumeTarget=value;}catch(Throwable ignored){}}
 // Short native ramps connect adjacent control points on the mixer clock.
 // Initial/prepared source setVolume remains immediate so preloading is silent.
 void rampVolume(Source s,float v){if(s==null)return;float value=Math.max(0,Math.min(2,v));if(Float.isFinite(s.volumeTarget)&&Math.abs(s.volumeTarget-value)<.0008f)return;
   if(!s.attached){setVolume(s,value);return;}
   try{if(bool(api,"BASS_ChannelSlideAttribute",s.handle,flag(api,"BASS_ATTRIB_VOL"),value,24)){s.volumeTarget=value;return;}}catch(Throwable ignored){}
   setVolume(s,value);
 }
 void volumes(float overall,float pan,float gain,float nextGain,float f,boolean fading){master(overall,pan);float a=gain*(fading?FadeCurve.incoming(1-f,fadeProfile):1),b=nextGain*(fading?FadeCurve.incoming(f,fadeProfile):0),head=fading?FadeCurve.overlapHeadroom(a,b,gain,nextGain):1;rampVolume(current,a*head);rampVolume(next,b*head);}
 void sourceSpeed(Source s,float speed){if(s!=null&&s.frequency>0)try{call(api,"BASS_ChannelSetAttribute",s.handle,flag(api,"BASS_ATTRIB_FREQ"),s.frequency*speed);}catch(Throwable ignored){}}
 void speed(float speed){sourceSpeed(current,speed);sourceSpeed(next,speed);sourceSpeed(tail,speed);}
 void close(){boolean finish;synchronized(decodeLock){if(closed)return;closed=true;pause();finish=decoding==0;}if(finish)finishClose();}
 private void finishClose(){try{synchronized(decodeLock){for(Source s:staged)free(s);staged.clear();}removeTuning();clearTail();cancelNext();free(current);current=null;try{if(mixer!=0)call(api,"BASS_StreamFree",mixer);}catch(Throwable ignored){}try{call(api,"BASS_Free");}catch(Throwable ignored){}}finally{if(leased){leased=false;DEVICE_LEASE.release();}}}
}