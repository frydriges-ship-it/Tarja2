package com.tarjamp.music;
import java.text.Normalizer;
import java.util.*;
/** Metadata candidates, not byte-identical files. Preserve remaster/live distinctions. */
final class DuplicatePolicy {
    static String normalize(String s){return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+"," ").trim();}
    static String key(String artist,String title){String a=normalize(artist),t=normalize(title);return a.isEmpty()||t.isEmpty()?"":a+"\u0001"+t;}
    static boolean similar(long a,long b){return a>0&&b>0&&Math.abs(a-b)<=Math.max(2000,Math.min(a,b)/100);}
    static boolean under(String fileFolder,String folder){return fileFolder.equals(folder)||fileFolder.startsWith(folder.endsWith("/")?folder:folder+"/");}
}
