package com.tarjamp.music;

import java.util.Arrays;

/** RBJ digital biquad coefficients, evaluated and executed using the same normalized filter. */
final class DeBiquad {
    static final int PEAK=0,LOW_SHELF=1,HIGH_SHELF=2,LOW_PASS=3,HIGH_PASS=4;
    static final String[] NAMES={"Peak","Low Shelf","High Shelf","Low Pass","High Pass"};
    static double qFromWidth(int semitones){return 1/(2*Math.sinh(Math.log(2)*semitones/24.0));}
    static int widthFromQ(double q){double x=1/(2*q);return Math.max(1,Math.min(36,(int)Math.round(24*Math.log(x+Math.sqrt(1+x*x))/Math.log(2))));}
    static final class Coeff {
        final double b0,b1,b2,a1,a2;
        Coeff(double b0,double b1,double b2,double a0,double a1,double a2){this.b0=b0/a0;this.b1=b1/a0;this.b2=b2/a0;this.a1=a1/a0;this.a2=a2/a0;}
        double response(double f,int rate){double w=2*Math.PI*Math.max(0,Math.min(rate*.499,f))/rate,c=Math.cos(w),s=Math.sin(w),c2=Math.cos(2*w),s2=Math.sin(2*w);double x=b0+b1*c+b2*c2,y=-b1*s-b2*s2,u=1+a1*c+a2*c2,v=-a1*s-a2*s2;return 10*Math.log10(Math.max(1e-20,(x*x+y*y)/Math.max(1e-20,u*u+v*v)));}
        @Override public boolean equals(Object other){if(!(other instanceof Coeff))return false;Coeff c=(Coeff)other;return b0==c.b0&&b1==c.b1&&b2==c.b2&&a1==c.a1&&a2==c.a2;}
        @Override public int hashCode(){return Arrays.hashCode(new double[]{b0,b1,b2,a1,a2});}
    }
    static Coeff make(int type,int rate,double freq,double gain,double q){
        rate=Math.max(8000,rate);freq=Math.max(10,Math.min(rate*.45,freq));q=Math.max(.1,Math.min(12,q));gain=Math.max(-15,Math.min(15,gain));
        double w=2*Math.PI*freq/rate,c=Math.cos(w),s=Math.sin(w),alpha=s/(2*q),A=Math.pow(10,gain/40),beta=2*Math.sqrt(A)*alpha;
        switch(type){
            case LOW_PASS:return new Coeff((1-c)/2,1-c,(1-c)/2,1+alpha,-2*c,1-alpha);
            case HIGH_PASS:return new Coeff((1+c)/2,-(1+c),(1+c)/2,1+alpha,-2*c,1-alpha);
            case LOW_SHELF:return new Coeff(A*((A+1)-(A-1)*c+beta),2*A*((A-1)-(A+1)*c),A*((A+1)-(A-1)*c-beta),(A+1)+(A-1)*c+beta,-2*((A-1)+(A+1)*c),(A+1)+(A-1)*c-beta);
            case HIGH_SHELF:return new Coeff(A*((A+1)+(A-1)*c+beta),-2*A*((A-1)+(A+1)*c),A*((A+1)+(A-1)*c-beta),(A+1)-(A-1)*c+beta,2*((A-1)-(A+1)*c),(A+1)-(A-1)*c-beta);
            default:return new Coeff(1+alpha*A,-2*c,1-alpha*A,1+alpha/A,-2*c,1-alpha/A);
        }
    }
    /** Delay storage is owned exclusively by the audio callback. */
    static final class Bank {
        final Coeff[] coeff;final double[][] z;
        Bank(Coeff[] coeff){this.coeff=coeff;z=new double[2][coeff.length*2];}
        float process(float sample,int channel){
            double x=sample;double[] d=z[channel];
            for(int i=0;i<coeff.length;i++){Coeff c=coeff[i];int j=i*2;double y=c.b0*x+d[j];d[j]=c.b1*x-c.a1*y+d[j+1];d[j+1]=c.b2*x-c.a2*y;x=y;}
            return Double.isFinite(x)?(float)x:0;
        }
    }
}
