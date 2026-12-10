package com.tarjamp.music;
import java.text.Normalizer;
import java.util.*;
final class SearchMatch {
 static String fold(String value){return Normalizer.normalize(value==null?"":value,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("[^\\p{L}\\p{N}]+"," ").trim();}
 static String latin(String value){String[] map={"a","b","v","g","d","e","zh","z","i","i","k","l","m","n","o","p","r","s","t","u","f","h","ts","ch","sh","sch","","y","","e","yu","ya"};StringBuilder b=new StringBuilder();for(char c:fold(value).toCharArray())b.append(c>='а'&&c<='я'?map[c-'а']:String.valueOf(c));return b.toString();}
 static boolean near(String a,String b){if(Math.abs(a.length()-b.length())>1)return false;int i=0,j=0,edits=0;while(i<a.length()&&j<b.length()){if(a.charAt(i)==b.charAt(j)){i++;j++;continue;}if(++edits>1)return false;if(a.length()>=b.length())i++;if(b.length()>=a.length())j++;}return edits+(a.length()-i)+(b.length()-j)<=1;}
 static int score(String query,String primary,String secondary){String q=fold(query),p=fold(primary),s=fold(secondary);if(q.isEmpty())return 0;if(p.equals(q))return 1000;if(p.startsWith(q))return 800;if(p.contains(q))return 650;String lp=latin(p),ls=latin(s),lq=latin(q);if(lp.equals(lq))return 950;if(lp.contains(lq))return 620;int score=0;for(String term:lq.split(" ")){if(term.isEmpty())continue;if(lp.contains(term))score+=120;else if(ls.contains(term))score+=70;else{boolean found=false;if(term.length()>=4)for(String word:(lp+" "+ls).split(" "))if(near(term,word)){found=true;break;}if(!found)return -1;score+=20;}}return Math.min(600,score);}
}
