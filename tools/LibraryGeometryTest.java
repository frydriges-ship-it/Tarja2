package com.tarjamp.music;
public final class LibraryGeometryTest {
 public static void main(String[] args){
  LibraryGeometry s=new LibraryGeometry(1,60,100,7,3,0,2,14);
  for(int i=0;i<11;i++){LibraryGeometry p=s.preset(i);if(p.mode!=i)throw new AssertionError();if(p.grid()&&p.count()<1)throw new AssertionError();if(p.free().grid()!=p.grid())throw new AssertionError();}
  if(s.preset(4).free().cover())throw new AssertionError("no cover migration");
  if(s.preset(8).free().artSize(true)!=102)throw new AssertionError("large migration");
  if(s.preset(6).free().count()!=5)throw new AssertionError("grid migration");
  LibraryGeometry x=s.preset(10).edit(4,8).edit(5,2);if(x.count()!=8||x.aspect()!=.625f)throw new AssertionError();
  if(s.edit(1,999).art!=180||s.edit(2,0).text!=70||s.edit(3,-1).gap!=0)throw new AssertionError("bounds");
  if(s.zoom(1f)!=s||s.zoom(1.5f).artSize(true)!=90||s.preset(6).zoom(2f).count()!=3||s.preset(4).zoom(1.5f).cover())throw new AssertionError("pinch scale");
  System.out.println("LibraryGeometry: legacy modes, custom geometry, migration, pinch scale and bounds OK");
 }
}
