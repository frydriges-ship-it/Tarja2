package com.tarjamp.music;
import java.util.*;
public final class NextFeaturesTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  List<SmartOrder.Item> a=Arrays.asList(new SmartOrder.Item(0,"A",99,2),new SmartOrder.Item(1,"A",0,0),new SmartOrder.Item(2,"B",0,0),new SmartOrder.Item(3,"B",50,1),new SmartOrder.Item(4,"C",0,0));
  ArrayList<Integer> p=SmartOrder.arrange(a,"A",1,true);check(p.size()==5&&new HashSet<>(p).size()==5,"permutation");String last="a";for(int i:p){check(!a.get(i).artist.equals(last),"adjacent artist");last=a.get(i).artist;}
  check(SmartOrder.arrange(a,"",1,false).subList(0,3).equals(Arrays.asList(1,2,4)),"unheard comes first");
  int[] colors=new int[100];Arrays.fill(colors,0xff444444);colors[0]=0xffcc00ff;ArtworkPalette m=ArtworkPalette.from(colors,0xff101010);
  check(m.neutral&&ArtworkPalette.r(m.contrast)==ArtworkPalette.g(m.contrast)&&ArtworkPalette.g(m.contrast)==ArtworkPalette.b(m.contrast),"neutral palette");
  Arrays.fill(colors,0xff134289);for(int i=0;i<15;i++)colors[i]=0xfff39c40;ArtworkPalette c=ArtworkPalette.from(colors,0xff101010);check(c.dominant==0xff134289,"dominant population");
  check(DuplicatePolicy.key(" Artist ","Song!").equals(DuplicatePolicy.key("artist","Song")),"metadata normalization");
  check(!DuplicatePolicy.key("artist","Song Live").equals(DuplicatePolicy.key("artist","Song")),"different versions");check(DuplicatePolicy.similar(180000,181500)&&!DuplicatePolicy.similar(180000,190000),"duration tolerance");
  check(DuplicatePolicy.under("/Music/Pop/A","/Music/Pop")&&!DuplicatePolicy.under("/Music/Popcorn","/Music/Pop"),"folder boundary");
  System.out.println("Smart queue, palette and duplicate rules passed");
 }
}
