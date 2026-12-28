package com.tarjamp.music;
import java.util.regex.Pattern;
final class LyricsPolicy {
 private static final Pattern TIME=Pattern.compile("(?m)^\\s*\\[\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?\\]");
 static boolean synced(String s){return s!=null&&TIME.matcher(s).find();}
 static boolean upgrade(String old,String next){return next!=null&&!next.trim().isEmpty()&&old!=null&&!synced(old)&&synced(next);}
 /** First outstanding line; an already synchronized text follows the current playback position. */
 static int editIndex(long[] times,long position){
  if(times==null||times.length==0)return 0;
  int firstUnset=-1,active=0;long latest=Long.MIN_VALUE,earliest=Long.MAX_VALUE;
  for(int i=0;i<times.length;i++){
   long t=times[i];if(t<0){if(firstUnset<0)firstUnset=i;continue;}
   if(latest==Long.MIN_VALUE&&t<earliest){earliest=t;active=i;}
   if(t<=position&&t>=latest){latest=t;active=i;}
  }
  if(firstUnset<0)return active;
  for(int i=active;i<times.length;i++)if(times[i]<0)return i;
  return firstUnset;
 }
}
