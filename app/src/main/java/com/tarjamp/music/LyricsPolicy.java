package com.tarjamp.music;
import java.util.regex.Pattern;
final class LyricsPolicy {
 private static final Pattern TIME=Pattern.compile("(?m)^\\s*\\[\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?\\]");
 static boolean synced(String s){return s!=null&&TIME.matcher(s).find();}
 static boolean upgrade(String old,String next){return next!=null&&!next.trim().isEmpty()&&old!=null&&!synced(old)&&synced(next);}
}
