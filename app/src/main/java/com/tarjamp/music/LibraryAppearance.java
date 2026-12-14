package com.tarjamp.music;
import android.content.SharedPreferences;
import java.util.Map;
final class LibraryAppearance {
 static String local(MainActivity h){String s=h.librarySettingScope();return s.equals(h.filter)?s+":index":s;}
 static LibraryGeometry read(MainActivity h){
  SharedPreferences p=h.libraryPrefs();String scope=local(h),category=h.filter;
  int[] v={h.artistProfileRoute()&&h.artistAlbums&&h.artistAlbumFilter==null?2:p.getBoolean("grid",false)?2:1,h.skin.rowArt,100,h.skin.rowGap,3,0,h.skin.listMetadata?2:1,h.listRadius};
  for(int i=0;i<v.length;i++){String key=LibraryGeometry.KEYS[i]+":";v[i]=p.getInt(key+scope,p.getInt(key+h.legacyLibrarySettingScope(),p.getInt(key+category,v[i])));}
  if(v[0]<9){v[1]=h.skin.rowArt;v[2]=100;v[3]=h.skin.rowGap;v[6]=h.skin.listMetadata?2:1;v[7]=h.listRadius;}
  return LibraryGeometry.from(v);
 }
 static void save(MainActivity h,LibraryGeometry spec,boolean category){
  SharedPreferences p=h.libraryPrefs();SharedPreferences.Editor ed=p.edit();String scope=local(h),group=h.filter;
  if(category)for(String key:p.getAll().keySet())for(String prefix:LibraryGeometry.KEYS){
    String start=prefix+":";if(!key.startsWith(start))continue;String tail=key.substring(start.length());
    if(tail.equals(group)||tail.startsWith(group+":")||group.equals("Папки")&&tail.startsWith("folder:"))ed.remove(key);
  }
  int[] v=spec.values();for(int i=0;i<v.length;i++)ed.putInt(LibraryGeometry.KEYS[i]+":"+(category?group:scope),v[i]);
  ed.apply();
 }
 static void reset(MainActivity h,boolean category){SharedPreferences p=h.libraryPrefs();SharedPreferences.Editor e=p.edit();String scope=local(h),group=h.filter;for(String key:p.getAll().keySet())for(String prefix:LibraryGeometry.KEYS){String start=prefix+":";if(!key.startsWith(start))continue;String tail=key.substring(start.length());if(tail.equals(scope)||category&&(tail.equals(group)||tail.startsWith(group+":")||group.equals("Папки")&&tail.startsWith("folder:")))e.remove(key);}e.apply();}
}
