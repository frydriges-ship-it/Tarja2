package com.tarjamp.music;
import java.util.*;
public class PlaybackPolicyTest {
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 public static void main(String[] args){
  List<String> groups=Arrays.asList("A","A","B","B","C","C");
  for(int mode=1;mode<=4;mode++)for(int current=0;current<groups.size();current++){
    List<Integer> p=ShufflePolicy.plan(groups,current,mode,19);
    check(p.size()==5&&new HashSet<>(p).size()==5&&!p.contains(current),"permutation");
    check(p.equals(ShufflePolicy.plan(groups,current,mode,19)),"stable next");
  }
  for(int mode=1;mode<=4;mode++)for(int depth:new int[]{0,25,50,75,100})for(int current=0;current<groups.size();current++){
    List<Integer> plan=ShufflePolicy.plan(groups,current,mode,19,depth);
    check(plan.size()==5&&new HashSet<>(plan).size()==5&&!plan.contains(current),"depth permutation");
  }
  check(ShufflePolicy.plan(groups,2,1,19,0).equals(Arrays.asList(3,4,5,0,1)),"zero depth keeps cyclic queue order");
  List<Integer> p=ShufflePolicy.plan(groups,2,2,19);
  check(p.get(0)==3&&p.containsAll(Arrays.asList(4,5))&&p.indexOf(4)<p.indexOf(0)&&p.indexOf(5)<p.indexOf(0),"category rotation");
  List<Integer> ordered=new ArrayList<>(Arrays.asList(1,2,3,4,5));
  ShufflePolicy.wave(ordered,0,new Random(1));check(ordered.equals(Arrays.asList(1,2,3,4,5)),"zero");
  ShufflePolicy.wave(ordered,100,new Random(1));check(!ordered.equals(Arrays.asList(1,2,3,4,5))&&new HashSet<>(ordered).size()==5,"full");
  check(LyricsPolicy.upgrade("plain","[00:02.30] synced"),"plain upgrade");
  check(!LyricsPolicy.upgrade("[00:02] original","plain"),"no downgrade");
  check(!LyricsPolicy.upgrade("[00:02] original","[00:04] other"),"preserve edited sync");
  check(LyricsPolicy.editIndex(new long[]{0,1000,2000},1100)==1,"resume editing near playback position");
  check(LyricsPolicy.editIndex(new long[]{0,1000,2000},0)==0,"fully timed text starts on first line");
  check(LyricsPolicy.editIndex(new long[]{0,1000,-1},500)==2,"select pending timestamp");
  check(LyricsPolicy.editIndex(new long[]{-1,-1},500)==0,"plain text starts first");
  check(LyricsPolicy.editIndex(new long[]{0,-1,2000,-1},2100)==3,"select next pending line");
  System.out.println("Playback and lyrics policy OK");
 }
}
