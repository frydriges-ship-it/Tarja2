package com.tarjamp.music;
public final class DeBiquadTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  DeBiquad.Coeff low=DeBiquad.make(DeBiquad.LOW_PASS,48000,1000,0,.707);
  check(low.response(100,48000)>-.1);check(low.response(10000,48000)<-35);
  DeBiquad.Coeff high=DeBiquad.make(DeBiquad.HIGH_PASS,48000,1000,0,.707);
  check(high.response(100,48000)<-35);check(high.response(10000,48000)>-.1);
  DeBiquad.Coeff shelf=DeBiquad.make(DeBiquad.LOW_SHELF,48000,1000,6,.707);
  check(shelf.response(50,48000)>5.9);check(Math.abs(shelf.response(12000,48000))<.2);
  DeBiquad.Bank bank=new DeBiquad.Bank(new DeBiquad.Coeff[]{low,high,shelf});
  for(int n=0;n<48000;n++)check(Float.isFinite(bank.process(n==0?1:0,0)));
  DeAutoEq.Profile profile=DeAutoEq.parse("Preamp: -6.0 dB\nFilter 1: ON PK Fc 1000 Hz Gain 4 dB Q 1.0\nFilter 2: OFF HP Fc 100 Hz Q 0.707");
  check(profile.preamp==-60&&profile.bands.size()==2&&!profile.bands.get(1).enabled&&profile.bands.get(1).type==4);
  try{DeAutoEq.parse("Filter 1: ON PK Fc 99999 Hz Gain 4 dB Q 1");throw new AssertionError();}catch(IllegalArgumentException expected){}
 }
}
