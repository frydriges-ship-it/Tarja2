package com.tarjamp.music;
import java.text.Normalizer;
import java.util.*;
final class SearchMatch {
 private static final java.util.regex.Pattern MARKS=java.util.regex.Pattern.compile("\\p{M}+");
 private static final java.util.regex.Pattern SEPARATORS=java.util.regex.Pattern.compile("[^\\p{L}\\p{N}]+");
 private static final String[] map={"a","b","v","g","d","e","zh","z","i","i","k","l","m","n","o","p","r","s","t","u","f","h","ts","ch","sh","sch","","y","","e","yu","ya"};
 private static final ThreadLocal<LinkedHashMap<String,String>> cache=ThreadLocal.withInitial(()->new LinkedHashMap<String,String>(512,.75f,true){
    protected boolean removeEldestEntry(Map.Entry<String,String> e){return size()>8192;}
 });
 static String fold(String value){
    if(value==null||value.isEmpty())return "";
    LinkedHashMap<String,String> recent=cache.get();String known=recent.get(value);
    if(known!=null)return known;
    String plain=MARKS.matcher(Normalizer.normalize(value,Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT).replace('ё','е');
    String key=SEPARATORS.matcher(plain).replaceAll(" ").trim();
    if(value.length()<512)recent.put(value,key);return key;
 }
 static String latin(String value){return transliterate(fold(value));}
 static String transliterate(String value){
    StringBuilder b=null;
    for(int i=0;i<value.length();i++){
        char c=value.charAt(i);
        if(c>='а'&&c<='я'){
            if(b==null)b=new StringBuilder(value.length()+8).append(value,0,i);
            b.append(map[c-'а']);
        }else if(b!=null)b.append(c);
    }
    return b==null?value:b.toString();
 }
 static boolean near(String a,String b){if(Math.abs(a.length()-b.length())>1)return false;if(a.length()==b.length()){int first=-1,last=-1,errors=0;for(int k=0;k<a.length();k++)if(a.charAt(k)!=b.charAt(k)){if(++errors>2)return false;if(first<0)first=k;last=k;}return errors<=1||(last==first+1&&a.charAt(first)==b.charAt(last)&&a.charAt(last)==b.charAt(first));}int i=0,j=0,edits=0;while(i<a.length()&&j<b.length()){if(a.charAt(i)==b.charAt(j)){i++;j++;continue;}if(++edits>1)return false;if(a.length()>=b.length())i++;if(b.length()>=a.length())j++;}return edits+(a.length()-i)+(b.length()-j)<=1;}
 static int score(String query,String primary,String secondary){String q=fold(query);if(q.isEmpty())return query==null||query.trim().isEmpty()?0:-1;String p=fold(primary);if(p.equals(q))return 1000;if(p.startsWith(q))return 800;if(p.contains(q))return 650;String lp=transliterate(p),lq=transliterate(q);if(lp.equals(lq))return 950;if(lp.contains(lq))return 620;String s=fold(secondary),ls=transliterate(s);if(s.equals(q)||ls.equals(lq))return 610;if(s.startsWith(q)||ls.startsWith(lq))return 605;int score=0;for(String term:lq.split(" ")){if(term.isEmpty())continue;if(lp.contains(term))score+=120;else if(ls.contains(term))score+=70;else{boolean found=false;if(term.length()>=4)for(String word:(lp+" "+ls).split(" "))if(near(term,word)){found=true;break;}if(!found)return -1;score+=20;}}return Math.min(600,score);}
}
