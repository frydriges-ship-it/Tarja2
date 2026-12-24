package com.tarjamp.music;
import android.content.SharedPreferences;
import java.nio.*;
import org.json.*;
/** Persisted independent BASS settings. Parameter changes are published as immutable DSP state. */
final class AudioTuning {
 static final int[] DEFAULT_HZ={31,62,125,250,500,1000,2000,4000,8000,16000};
 final int[] hz=DEFAULT_HZ.clone(),gain=new int[10],width=new int[10],type=new int[10];
 final boolean[] bandOn=new boolean[10];final double[] qExact=new double[10];int responseRate=48000;
 boolean enabled=false,headroom=true,limiter=true;int preamp=0,ceiling=-10,release=120,stereo=100;
 AudioTuning(){java.util.Arrays.fill(width,12);java.util.Arrays.fill(bandOn,true);}
 void read(SharedPreferences p){try{fromJson(new JSONObject(p.getString("bassTuning","{}")));}catch(Exception ignored){}}
 void save(SharedPreferences p){p.edit().putString("bassTuning",json().toString()).apply();}
 static int clamp(int x,int a,int b){return Math.max(a,Math.min(b,x));}
 JSONObject json(){JSONObject j=new JSONObject();try{j.put("enabled",enabled);j.put("headroom",headroom);j.put("limiter",limiter);j.put("preamp",preamp);j.put("ceiling",ceiling);j.put("release",release);j.put("stereo",stereo);JSONArray bands=new JSONArray();for(int i=0;i<10;i++){JSONArray band=new JSONArray();band.put(hz[i]);band.put(gain[i]);band.put(width[i]);band.put(type[i]);band.put(bandOn[i]);band.put(qExact[i]);bands.put(band);}j.put("bands",bands);}catch(Exception ignored){}return j;}
 void fromJson(JSONObject j){enabled=j.optBoolean("enabled",false);headroom=j.optBoolean("headroom",true);limiter=j.optBoolean("limiter",true);preamp=clamp(j.optInt("preamp",0),-240,120);ceiling=clamp(j.optInt("ceiling",-10),-60,0);release=clamp(j.optInt("release",120),30,500);stereo=clamp(j.optInt("stereo",100),0,150);JSONArray a=j.optJSONArray("bands");for(int i=0;i<10;i++){JSONArray v=a==null?null:a.optJSONArray(i);hz[i]=v==null?DEFAULT_HZ[i]:clamp(v.optInt(0,DEFAULT_HZ[i]),20,20000);gain[i]=v==null?0:clamp(v.optInt(1),-150,150);width[i]=v==null?12:clamp(v.optInt(2,12),1,36);type[i]=v==null?0:clamp(v.optInt(3,0),0,4);bandOn[i]=v==null||v.optBoolean(4,true);double q=v==null?0:v.optDouble(5,0);qExact[i]=Double.isFinite(q)&&q>=.1&&q<=12?q:0;}}
 void preset(int[] db){enabled=true;for(int i=0;i<10;i++){hz[i]=DEFAULT_HZ[i];gain[i]=db[i]*10;width[i]=12;type[i]=0;bandOn[i]=true;qExact[i]=0;}}
 private final int[] previous=new int[50];
 private int previousRate;private final double[] previousQ=new double[10];
 private float peakBoost;
 private final DeBiquad.Coeff[] responseCoeffs=new DeBiquad.Coeff[10];
 private final int[][] responseKeys=new int[10][5];private final double[] responseQ=new double[10];
 double q(int i){return qExact[i]>0?qExact[i]:DeBiquad.qFromWidth(width[i]);}
 boolean software(int i){return type[i]!=0||qExact[i]>0;}
 DeBiquad.Coeff coeff(int i){int[] key=responseKeys[i];if(responseCoeffs[i]==null||key[0]!=type[i]||key[1]!=responseRate||key[2]!=hz[i]||key[3]!=gain[i]||key[4]!=width[i]||responseQ[i]!=q(i)){key[0]=type[i];key[1]=responseRate;key[2]=hz[i];key[3]=gain[i];key[4]=width[i];responseQ[i]=q(i);responseCoeffs[i]=DeBiquad.make(type[i],responseRate,hz[i],gain[i]/10.0,q(i));}return responseCoeffs[i];}
 double response(double frequency){
    double db=0;
    for(int i=0;i<10;i++){
        if(!bandOn[i])continue;
        if(software(i)){db+=coeff(i).response(frequency,responseRate);continue;}
        if(gain[i]==0)continue;
        double a=Math.pow(10,gain[i]/400.0),ratio=frequency/hz[i];
        double bw=Math.pow(2,width[i]/24.0)-Math.pow(2,-width[i]/24.0),z=(ratio-1/ratio)/bw;
        db+=10*Math.log10((z*z+a*a)/(z*z+1/(a*a)));
    }
    return db;
 }
 float attenuation(){
    if(!enabled||!headroom)return 0;
    boolean changed=previousRate!=responseRate;previousRate=responseRate;
    for(int i=0;i<10;i++){
        changed|=previous[i]!=gain[i]||previous[i+10]!=hz[i]||previous[i+20]!=width[i]||previous[i+30]!=type[i]||previous[i+40]!=(bandOn[i]?1:0)||previousQ[i]!=qExact[i];
        previous[i]=gain[i];previous[i+10]=hz[i];previous[i+20]=width[i];previous[i+30]=type[i];previous[i+40]=bandOn[i]?1:0;previousQ[i]=qExact[i];
    }
    if(changed){
        double peak=0;
        for(int center:hz)peak=Math.max(peak,response(center));
        for(double f=16;f<=22000;f*=1.0293022366)peak=Math.max(peak,response(f));
        peakBoost=(float)peak;
    }
    int sum=0;if(!limiter)for(int i=0;i<10;i++)if(bandOn[i]&&!software(i))sum+=Math.max(0,gain[i]);return Math.max(0,Math.max(peakBoost,sum/10f)+preamp/10f);
 }
 static float linear(float db){return (float)Math.pow(10,db/20);}
 State state(int rate){responseRate=rate;java.util.ArrayList<DeBiquad.Coeff> filters=new java.util.ArrayList<>();if(enabled)for(int i=0;i<10;i++)if(bandOn[i]&&software(i))filters.add(coeff(i));return new State(linear(enabled?preamp/10f-attenuation():0),linear(ceiling/10f), (float)Math.exp(-1.0/(Math.max(1,rate)*release/1000.0)),enabled&&limiter,enabled?stereo/100f:1f,filters.toArray(new DeBiquad.Coeff[0]));}
 static final class State {final float gain,ceiling,release,stereo;final boolean limiter;final DeBiquad.Coeff[] filters;State(float g,float c,float r,boolean l,float s,DeBiquad.Coeff[] f){gain=g;ceiling=c;release=r;limiter=l;stereo=s;filters=f;}}
 /** Stereo-linked sample-peak limiter (not a true-peak or look-ahead limiter). */
 static final class Processor{
 volatile State state;volatile float reductionDb,peak,peakLeft,peakRight;volatile boolean running=false,failed=false;float envelope=1,smoothedGain=1;
 final int transitionSamples;DeBiquad.Bank bank=new DeBiquad.Bank(new DeBiquad.Coeff[0]),prior;int remaining;
 Processor(int rate){transitionSamples=Math.max(1,rate/50);state=new AudioTuning().state(rate);}
 void process(ByteBuffer buffer,int bytes){if(buffer==null)return;try{State s=state;if(!java.util.Arrays.equals(bank.coeff,s.filters)){prior=bank;bank=new DeBiquad.Bank(s.filters);remaining=transitionSamples;}buffer.order(ByteOrder.nativeOrder());int end=Math.min(bytes,buffer.limit())&~7;float max=0,maxLeft=0,maxRight=0,minGain=1;for(int i=0;i<end;i+=8){smoothedGain+=(s.gain-smoothedGain)*.004f;float inL=buffer.getFloat(i),inR=buffer.getFloat(i+4);if(!Float.isFinite(inL))inL=0;if(!Float.isFinite(inR))inR=0;float l=bank.process(inL,0),r=bank.process(inR,1);if(prior!=null&&remaining>0){float mix=1-remaining/(float)transitionSamples;l=prior.process(inL,0)*(1-mix)+l*mix;r=prior.process(inR,1)*(1-mix)+r*mix;if(--remaining==0)prior=null;}l*=smoothedGain;r*=smoothedGain;if(s.stereo!=1f){float mid=(l+r)*.5f,side=(l-r)*.5f*s.stereo;l=mid+side;r=mid-side;}if(!Float.isFinite(l)||!Float.isFinite(r)){l=0;r=0;}float p=Math.max(Math.abs(l),Math.abs(r));if(s.limiter){float need=p>s.ceiling?s.ceiling/p:1f;envelope=need<envelope?need:Math.min(need,1-(1-envelope)*s.release);l*=envelope;r*=envelope;minGain=Math.min(minGain,envelope);}else envelope=1;maxLeft=Math.max(maxLeft,Math.abs(l));maxRight=Math.max(maxRight,Math.abs(r));max=Math.max(maxLeft,maxRight);buffer.putFloat(i,l);buffer.putFloat(i+4,r);}peakLeft=maxLeft;peakRight=maxRight;peak=max;reductionDb=(float)(-20*Math.log10(Math.max(.00001f,minGain)));running=true;}catch(RuntimeException e){failed=true;}}
 }
}