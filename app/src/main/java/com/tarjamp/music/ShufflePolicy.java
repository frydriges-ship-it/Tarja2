package com.tarjamp.music;
import java.util.*;
final class ShufflePolicy {
 static ArrayList<Integer> plan(List<String> groups,int current,int mode,long seed){
  return plan(groups,current,mode,seed,100);
 }
 static ArrayList<Integer> plan(List<String> groups,int current,int mode,long seed,int depth){
  ArrayList<Integer> out=new ArrayList<>();int n=groups.size();
  if(current<0||current>=n||n<2)return out;
  Random rng=new Random(seed);
  if(mode<=1){for(int offset=1;offset<n;offset++)out.add((current+offset)%n);wave(out,depth,rng);return out;}
  LinkedHashMap<String,ArrayList<Integer>> grouped=new LinkedHashMap<>();
  for(int i=0;i<n;i++)grouped.computeIfAbsent(groups.get(i),k->new ArrayList<>()).add(i);
  String active=groups.get(current);ArrayList<String> keys=new ArrayList<>(grouped.keySet());
  if(mode==2)Collections.rotate(keys,-keys.indexOf(active));
  else{keys.remove(active);wave(keys,depth,rng);keys.add(0,active);}
  for(String key:keys){
   ArrayList<Integer> items=grouped.get(key);
   if(key.equals(active)){if(mode==3)Collections.rotate(items,-items.indexOf(current));items.remove(Integer.valueOf(current));}
   if(mode==2||mode==4)wave(items,depth,rng);
   out.addAll(items);
  }
  return out;
 }
 // Bounded Fisher-Yates: zero keeps the ranked order, 100 is a full shuffle.
 static void wave(List<?> list,int percent,Random rng){
  int n=list.size();double p=Math.min(100,Math.max(0,percent))/100d;
  for(int i=0;i<n-1;i++){int left=n-i-1;int span=(int)Math.round(left*p);if(span>0)Collections.swap(list,i,i+rng.nextInt(span+1));}
 }
}
