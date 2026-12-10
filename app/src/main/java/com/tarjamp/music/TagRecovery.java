package com.tarjamp.music;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import org.json.JSONObject;

/** A durable marker is committed only after the audio backup is fully fsynced.
 * The original provider URI is informational; recovery never writes it automatically.
 */
final class TagRecovery {
 static File marker(File backup){return new File(backup.getParentFile(),backup.getName()+".json");}
 static void begin(File backup,String name,String uri)throws IOException{
  AtomicFile marker=new AtomicFile(marker(backup));FileOutputStream stream=null;
  try{JSONObject j=new JSONObject();j.put("version",1);j.put("name",name);j.put("uri",uri);j.put("bytes",backup.length());j.put("created",System.currentTimeMillis());stream=marker.startWrite();stream.write(j.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));marker.finishWrite(stream);stream=null;}
  catch(Exception e){if(stream!=null)marker.failWrite(stream);throw new IOException("Не удалось сохранить журнал восстановления",e);}
 }
 static boolean clear(File backup){File record=marker(backup);new AtomicFile(record).delete();if(record.exists()||new File(record.getPath()+".bak").exists()||new File(record.getPath()+".new").exists())return false;return !backup.exists()||backup.delete();}
 static final class Entry{final File backup;final String name;final boolean verified;Entry(File b,String n,boolean v){backup=b;name=n;verified=v;}}
 static ArrayList<Entry> list(Context c){ArrayList<Entry> out=new ArrayList<>();File dir=new File(c.getFilesDir(),"tag-recovery");File[] files=dir.listFiles((d,n)->n.startsWith("audio-")&&n.endsWith(".backup"));if(files==null)return out;for(File file:files){if(!file.isFile())continue;String name=file.getName();boolean verified=false;try{AtomicFile record=new AtomicFile(marker(file));try(InputStream input=record.openRead();ByteArrayOutputStream data=new ByteArrayOutputStream()){byte[] buffer=new byte[4096];int n;while((n=input.read(buffer))!=-1){if(data.size()+n>65536)throw new IOException();data.write(buffer,0,n);}JSONObject j=new JSONObject(data.toString("UTF-8"));name=j.optString("name",name);verified=j.optLong("bytes",-1)==file.length()&&j.optInt("version",0)==1;}}catch(Exception ignored){}out.add(new Entry(file,name,verified));}out.sort((a,b)->Long.compare(b.backup.lastModified(),a.backup.lastModified()));return out;}
}
