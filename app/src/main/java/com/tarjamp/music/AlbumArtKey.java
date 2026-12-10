package com.tarjamp.music;
import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
/** Qualified album names; old ambiguous overrides are retained but never silently shared. */
final class AlbumArtKey {
 static final char SEP=31;
 static String group(String artist,String title){return artist+SEP+title;}
 static String key(String artist,String title){return "album:"+group(artist,title);}
 static String key(Track t){return key(t.artist,t.album);}
 static String title(String group){int at=group.indexOf(SEP);return at<0?group:group.substring(at+1);}
 static String artist(String group){int at=group.indexOf(SEP);return at<0?"":group.substring(0,at);}
 static File file(Context c,String key){return new File(c.getFilesDir(),"art-"+UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8))+".jpg");}
 static void markMigrated(Context c,String key){c.getSharedPreferences("album-art-migration",0).edit().putBoolean(key,true).apply();}
 static void migrate(Context c,List<Track> tracks){Map<String,Set<String>> artists=new HashMap<>();for(Track t:tracks)artists.computeIfAbsent(t.album,k->new HashSet<>()).add(t.artist);for(Map.Entry<String,Set<String>> e:artists.entrySet()){if(Thread.currentThread().isInterrupted())return;if(e.getValue().size()!=1)continue;String legacy="album:"+e.getKey(),next=key(e.getValue().iterator().next(),e.getKey());File from=file(c,legacy),to=file(c,next);if(c.getSharedPreferences("album-art-migration",0).getBoolean(next,false))continue;if(to.exists()){markMigrated(c,next);continue;}if(!from.isFile())continue;AtomicFile dest=new AtomicFile(to);FileOutputStream out=null;try(InputStream in=new FileInputStream(from)){out=dest.startWrite();byte[] buffer=new byte[32768];int count;while((count=in.read(buffer))!=-1)out.write(buffer,0,count);dest.finishWrite(out);out=null;markMigrated(c,next);String source=c.getSharedPreferences("art-source",0).getString(legacy,"");if(!source.isEmpty())c.getSharedPreferences("art-source",0).edit().putString(next,source).apply();}catch(Exception ex){if(out!=null)dest.failWrite(out);}}}
}
