package com.tarjamp.music;
public final class AcousticProfileTest {
 static double[] tone(int hz,double gain){AcousticProfile p=new AcousticProfile();for(int i=0;i<11025*5;i++)p.push(gain*Math.sin(2*Math.PI*hz*i/11025),11025);return AcousticProfile.parse(p.encode());}
 public static void main(String[] args){double[] bass=tone(110,.2),same=tone(110,.7),high=tone(1800,.2);if(bass==null||same==null||high==null)throw new AssertionError("descriptor missing");if(AcousticProfile.similarity(bass,same)<.94)throw new AssertionError("gain invariance");if(AcousticProfile.similarity(bass,high)>.35)throw new AssertionError("spectral discrimination");if(AcousticProfile.parse("1,2")==null&&AcousticProfile.parse("1000,0,0,0,0,0,0,0")!=null)System.out.println("Acoustic descriptor checks passed");else throw new AssertionError("descriptor validation");}
}
