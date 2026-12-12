package com.tarjamp.music;
import java.util.*;
/** Small DSP descriptor: six spectral bands, spectral flatness and RMS dynamics.
 * Fixed-size FFT work buffers, sparse windows, no neural runtime or allocation per sample. */
final class AcousticProfile {
 static final int SIZE=512,DIM=8;final double[] re=new double[SIZE],im=new double[SIZE],window=new double[SIZE],bands=new double[6];final int[] edge={80,200,500,1200,2500};
 int used,skip,windows,sampleRate;double rmsSum,rmsSq,flatness;
 AcousticProfile(){for(int i=0;i<SIZE;i++)window[i]=.5-.5*Math.cos(2*Math.PI*i/(SIZE-1));}
 void push(double value,int rate){if(rate<1000||!Double.isFinite(value))return;if(sampleRate!=rate){sampleRate=rate;used=skip=0;}if(skip>0){skip--;return;}re[used++]=value;if(used==SIZE){analyze();used=0;skip=Math.max(0,rate/3-SIZE);}}
 void analyze(){double sum=0;for(int i=0;i<SIZE;i++){sum+=re[i]*re[i];re[i]*=window[i];im[i]=0;}double rms=Math.sqrt(sum/SIZE);if(rms<.0005)return;
   for(int i=1,j=0;i<SIZE;i++){int bit=SIZE>>1;for(; (j&bit)!=0;bit>>=1)j^=bit;j^=bit;if(i<j){double x=re[i];re[i]=re[j];re[j]=x;}}
   for(int len=2;len<=SIZE;len<<=1){double angle=-2*Math.PI/len,cr=Math.cos(angle),ci=Math.sin(angle);for(int base=0;base<SIZE;base+=len){double wr=1,wi=0;for(int i=0;i<len/2;i++){int x=base+i,y=x+len/2;double tr=re[y]*wr-im[y]*wi,ti=re[y]*wi+im[y]*wr;re[y]=re[x]-tr;im[y]=im[x]-ti;re[x]+=tr;im[x]+=ti;double nr=wr*cr-wi*ci;wi=wr*ci+wi*cr;wr=nr;}}}
   double[] band=new double[6];double power=0,logs=0;for(int i=1;i<SIZE/2;i++){double v=re[i]*re[i]+im[i]*im[i]+1e-12;double hz=i*(double)sampleRate/SIZE;int b=0;while(b<edge.length&&hz>=edge[b])b++;band[b]+=v;power+=v;logs+=Math.log(v);}
   if(power<=0)return;for(int i=0;i<6;i++)bands[i]+=Math.sqrt(band[i]/power);flatness+=Math.exp(logs/(SIZE/2-1))/(power/(SIZE/2-1));rmsSum+=rms;rmsSq+=rms*rms;windows++;
 }
 String encode(){if(windows<8)return "";double mean=rmsSum/windows,variance=Math.max(0,rmsSq/windows-mean*mean);StringBuilder out=new StringBuilder();for(int i=0;i<DIM;i++){double v=i<6?bands[i]/windows:i==6?Math.min(1,Math.sqrt(variance)/Math.max(.001,mean)):Math.min(1,flatness/windows);if(i>0)out.append(',');out.append((int)Math.round(v*1000));}return out.toString();}
 static double[] parse(Object raw){if(!(raw instanceof String))return null;String[] s=((String)raw).split(",");if(s.length!=DIM)return null;double[] a=new double[DIM];try{for(int i=0;i<DIM;i++){a[i]=Integer.parseInt(s[i])/1000.0;if(a[i]<0||a[i]>1)return null;}return a;}catch(NumberFormatException e){return null;}}
 static double similarity(double[] a,double[] b){if(a==null||b==null)return 0;double distance=0;for(int i=0;i<DIM;i++){double d=a[i]-b[i];distance+=d*d*(i<6?1:.5);}return Math.exp(-distance*2.7);}
}
