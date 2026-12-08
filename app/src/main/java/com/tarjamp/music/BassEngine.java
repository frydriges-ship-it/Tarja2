package com.tarjamp.music;
import android.content.Context;
import android.os.ParcelFileDescriptor;
import java.lang.reflect.*;
import java.util.*;
/** One floating-point BASSmix output with two independent decoding sources. SDK is supplied by the official build download. */
final class BassEngine{
 final Context context;final int rate;Class<?> api,mix;int mixer;Source current,next;boolean started,closed;
 final Map<String,Method> methods=new HashMap<>();
 static final class Source{int handle;ParcelFileDescriptor file;int duration,frequency;boolean attached;}
 BassEngine(Context c,int rate)throws Exception{context=c;this.rate=rate;api=Class.forName("com.un4seen.bass.BASS");mix=Class.forName("com.un4seen.bass.BASSmix");if(!bool(api,"BASS_Init",-1,rate,0))throw new IllegalStateException("BASS_Init");try{call(api,"BASS_PluginLoad","libbassflac.so",0);}catch(Throwable ignored){}try{mixer=num(mix,"BASS_Mixer_StreamCreate",rate,2,flag(api,"BASS_SAMPLE_FLOAT")|flag(mix,"BASS_MIXER_NONSTOP"));if(mixer==0)throw new IllegalStateException("BASSmix");}catch(Throwable e){try{call(api,"BASS_Free");}catch(Throwable ignored){}throw new IllegalStateException(e);}}
 static Class<?> box(Class<?> c){if(c==int.class)return Integer.class;if(c==long.class)return Long.class;if(c==float.class)return Float.class;if(c==double.class)return Double.class;if(c==boolean.class)return Boolean.class;return c;}
 Object call(Class<?> type,String name,Object... args){try{StringBuilder key=new StringBuilder(type.getName()).append(name);for(Object a:args)key.append(':').append(a==null?"null":a.getClass().getName());String k=key.toString();Method found=methods.get(k);if(found==null){for(Method m:type.getMethods()){if(!m.getName().equals(name)||m.getParameterCount()!=args.length||!Modifier.isStatic(m.getModifiers()))continue;Class<?>[] ps=m.getParameterTypes();boolean ok=true;for(int i=0;i<ps.length;i++)if(args[i]!=null&&!box(ps[i]).isInstance(args[i])){ok=false;break;}if(ok){found=m;break;}}if(found==null)throw new NoSuchMethodException(name);methods.put(k,found);}return found.invoke(null,args);}catch(Throwable e){throw new IllegalStateException(name,e);}}
 int flag(Class<?> c,String name){try{return c.getField(name).getInt(null);}catch(Exception e){throw new IllegalStateException(name,e);}}
 int num(Class<?> c,String name,Object... a){return ((Number)call(c,name,a)).intValue();}
 long lng(Class<?> c,String name,Object... a){return ((Number)call(c,name,a)).longValue();}
 boolean bool(Class<?> c,String name,Object... a){return Boolean.TRUE.equals(call(c,name,a));}
 Source decode(Track t){Source s=new Source();try{s.file=context.getContentResolver().openFileDescriptor(t.uri,"r");if(s.file==null)return null;s.handle=num(api,"BASS_StreamCreateFile",s.file,0L,0L,flag(api,"BASS_STREAM_DECODE")|flag(api,"BASS_SAMPLE_FLOAT"));if(s.handle==0){free(s);return null;}long len=lng(api,"BASS_ChannelGetLength",s.handle,flag(api,"BASS_POS_BYTE"));s.duration=(int)Math.round(((Number)call(api,"BASS_ChannelBytes2Seconds",s.handle,len)).doubleValue()*1000);if(s.duration<=0)s.duration=(int)t.duration;try{Object info=Class.forName("com.un4seen.bass.BASS$BASS_CHANNELINFO").getDeclaredConstructor().newInstance();if(bool(api,"BASS_ChannelGetInfo",s.handle,info))s.frequency=info.getClass().getField("freq").getInt(info);}catch(Throwable ignored){}try{call(api,"BASS_ChannelSetAttribute",s.handle,flag(api,"BASS_ATTRIB_SRC"),5f);}catch(Throwable ignored){}return s;}catch(Throwable e){free(s);return null;}}
 boolean attach(Source s){if(s==null)return false;if(s.attached)return true;s.attached=bool(mix,"BASS_Mixer_StreamAddChannel",mixer,s.handle,0);return s.attached;}
 void free(Source s){if(s==null)return;try{if(s.attached)call(mix,"BASS_Mixer_ChannelRemove",s.handle);}catch(Throwable ignored){}try{if(s.handle!=0)call(api,"BASS_StreamFree",s.handle);}catch(Throwable ignored){}try{if(s.file!=null)s.file.close();}catch(Exception ignored){}}
 boolean open(Track t,int pos){current=decode(t);if(current==null||!attach(current))return false;if(pos>0)seek(pos);return true;}
 boolean prepare(Track t){cancelNext();next=decode(t);return next!=null;}
 boolean beginFade(){if(next==null)return false;setVolume(next,0);return attach(next);}
 boolean adopt(){if(next==null)return false;if(!attach(next))return false;Source old=current;current=next;next=null;free(old);return true;}
 void cancelNext(){Source n=next;next=null;free(n);}
 boolean play(){try{started=bool(api,"BASS_ChannelPlay",mixer,false);return started;}catch(Throwable e){return false;}}
 boolean playing(){try{return started&&num(api,"BASS_ChannelIsActive",mixer)==flag(api,"BASS_ACTIVE_PLAYING");}catch(Throwable e){return false;}}
 void pause(){started=false;try{call(api,"BASS_ChannelPause",mixer);}catch(Throwable ignored){}}
 int position(){if(current==null)return 0;try{long n=lng(mix,"BASS_Mixer_ChannelGetPosition",current.handle,flag(api,"BASS_POS_BYTE"));if(n<0)return 0;return Math.max(0,Math.min(current.duration,(int)Math.round(((Number)call(api,"BASS_ChannelBytes2Seconds",current.handle,n)).doubleValue()*1000)));}catch(Throwable e){return 0;}}
 int duration(){return current==null?0:current.duration;}
 boolean ended(){if(current==null)return false;try{return position()>=Math.max(0,duration()-35)||num(mix,"BASS_Mixer_ChannelIsActive",current.handle)==flag(api,"BASS_ACTIVE_STOPPED");}catch(Throwable e){return position()>=Math.max(0,duration()-35);}}
 void seek(int ms){if(current==null)return;try{long pos=lng(api,"BASS_ChannelSeconds2Bytes",current.handle,ms/1000d);call(mix,"BASS_Mixer_ChannelSetPosition",current.handle,pos,flag(api,"BASS_POS_BYTE"));}catch(Throwable ignored){}}
 void setVolume(Source s,float v){if(s!=null)try{call(api,"BASS_ChannelSetAttribute",s.handle,flag(api,"BASS_ATTRIB_VOL"),Math.max(0,Math.min(2,v)));}catch(Throwable ignored){}}
 void volumes(float overall,float pan,float gain,float nextGain,float f,boolean fading){try{call(api,"BASS_ChannelSetAttribute",mixer,flag(api,"BASS_ATTRIB_VOL"),Math.max(0,Math.min(1,overall)));call(api,"BASS_ChannelSetAttribute",mixer,flag(api,"BASS_ATTRIB_PAN"),pan);}catch(Throwable ignored){}float a=fading?(float)Math.cos(f*Math.PI/2):1,b=fading?(float)Math.sin(f*Math.PI/2):0;setVolume(current,gain*a);setVolume(next,nextGain*b);}
 void speed(float speed){if(current!=null&&current.frequency>0)try{call(api,"BASS_ChannelSetAttribute",current.handle,flag(api,"BASS_ATTRIB_FREQ"),current.frequency*speed);}catch(Throwable ignored){}}
 void close(){if(closed)return;closed=true;pause();cancelNext();free(current);current=null;try{if(mixer!=0)call(api,"BASS_StreamFree",mixer);}catch(Throwable ignored){}try{call(api,"BASS_Free");}catch(Throwable ignored){}}
}