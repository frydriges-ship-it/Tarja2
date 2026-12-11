package com.tarjamp.music;
/** Pure pulse model used by both the Android vibrator and the Haptic Studio graph. */
final class HapticShape {
 static final String[] KINDS={"play","track","seek","swipe","eq","open","back","favorite","drag","edge","tap"};
 static String kind(String a){if(a==null)return "tap";switch(a){case "play":case "pause":return "play";case "next":case "prev":case "track":return "track";case "heart":case "heartFill":case "favorite":return "favorite";case "seek":case "swipe":case "eq":case "open":case "back":case "drag":case "edge":return a;default:return "tap";}}
 static final class Pattern{final long[] times;final int[] amplitudes;Pattern(long[] t,int[] a){times=t;amplitudes=a;}}
 static int defaultMode(String action,int profile){if(profile==0)return 3;if(action.equals("track")||action.equals("favorite"))return profile==1?2:1;if(action.equals("seek")||action.equals("drag")||action.equals("eq"))return 4;if(action.equals("open")||action.equals("back")||action.equals("swipe")||action.equals("edge"))return 3;return 1;}
 static Pattern make(int mode,int strength,int length,int sharp){if(mode==5||strength<=0)return null;int amp=Math.max(1,Math.min(255,Math.round(strength*2.55f))),ms=Math.max(8,Math.min(60,length));float edge=Math.max(0,Math.min(100,sharp))/100f;int attack=Math.max(1,Math.round(ms*(.40f-.28f*edge))),tail=Math.max(1,Math.round(amp*(.55f-.30f*edge)));
  if(mode==2)return new Pattern(new long[]{0,Math.max(8,ms/2),17,Math.max(6,ms/3)},new int[]{0,amp,0,Math.max(1,amp/2)});
  if(mode==3)return new Pattern(new long[]{0,attack,Math.max(2,ms-attack),8},new int[]{0,Math.max(1,amp/3),amp,tail});
  if(mode==4)return new Pattern(new long[]{0,Math.max(7,ms/2)},new int[]{0,Math.max(1,amp/2)});
  return new Pattern(new long[]{0,attack,Math.max(2,ms-attack)},new int[]{0,amp,tail});
 }
}
