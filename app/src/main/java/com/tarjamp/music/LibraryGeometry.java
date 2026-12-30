package com.tarjamp.music;
/** Geometry model for recycled rows and the live layout editor. Legacy mode numbers are preserved. */
public final class LibraryGeometry {
 public static final String[] NAMES={"Компактный","Обычный","Сетка 2","Сетка 3","Без обложек","Сетка 4","Сетка 5","Крупный список","Очень крупный","Свободный список","Свободная сетка"};
 public static final String[] KEYS={"view","art","text","gap","columns","ratio","labels","radius"};
 public final int mode,art,text,gap,columns,ratio,labels,radius;
 public LibraryGeometry(int m,int a,int t,int g,int c,int r,int l,int corner){mode=clamp(m,0,10);art=clamp(a,0,180);text=clamp(t,70,150);gap=clamp(g,0,24);columns=clamp(c,1,8);ratio=clamp(r,0,2);labels=clamp(l,0,2);radius=clamp(corner,0,40);}
 static int clamp(int x,int a,int b){return Math.max(a,Math.min(b,x));}
 public boolean grid(){return mode==2||mode==3||mode==5||mode==6||mode==10;}
 public boolean custom(){return mode>=9;}
 public boolean cover(){return grid()||mode!=4&&(!custom()||art>0);}
 public int count(){return mode==2?2:mode==3?3:mode==5?4:mode==6?5:columns;}
 public int artSize(boolean track){if(custom())return art==0?0:Math.max(24,art);return mode==0?Math.max(28,art-18):mode==7?art+14:mode==8?art+42:track?art:art+16;}
 public float aspect(){return !custom()||ratio==0?1f:ratio==1?1.333333f:.625f;}
 public int[] values(){return new int[]{mode,art,text,gap,columns,ratio,labels,radius};}
 public static LibraryGeometry from(int[] v){return new LibraryGeometry(v[0],v[1],v[2],v[3],v[4],v[5],v[6],v[7]);}
 public LibraryGeometry preset(int m){return new LibraryGeometry(m,art,text,gap,columns,ratio,labels,radius);}
 public LibraryGeometry free(){return new LibraryGeometry(grid()?10:9,grid()?art:cover()?artSize(true):0,text,gap,grid()?count():columns,ratio,labels,radius);}
 public LibraryGeometry zoom(float factor){if(!Float.isFinite(factor)||Math.abs(factor-1f)<.045f)return this;LibraryGeometry f=free();if(f.grid())return f.edit(4,Math.round(f.count()/Math.max(.35f,Math.min(3f,factor))));return new LibraryGeometry(9,f.cover()?clamp(Math.round(f.art*factor),24,180):0,Math.round(f.text*factor),f.gap,f.columns,f.ratio,f.labels,f.radius);}
 public LibraryGeometry edit(int key,int value){int[] v=free().values();v[key]=value;return from(v);}
}
