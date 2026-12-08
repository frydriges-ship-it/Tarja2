package com.tarjamp.music;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public class TagFileTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void test(File f,File out)throws Exception{TagFile.Info before=TagFile.inspect(f);LinkedHashMap<String,String> e=new LinkedHashMap<>();e.put("TITLE","Музыка 日本語");e.put("ARTIST","Артист");e.put("LYRICS","[00:10.00]Строка\n[00:15.00]Ещё");e.put("DATE","2026");e.put("TRACKNUMBER","2/10");TagFile.Info after=TagFile.rewrite(f,out,e);for(String k:e.keySet())check(e.get(k).equals(after.values.get(k)),k);check(Arrays.equals(TagFile.fileHash(f,before.audio),TagFile.fileHash(out,after.audio)),"audio SHA256");File out2=new File(out.getPath()+".second");Map<String,String> next=new LinkedHashMap<>();next.put("TITLE","Новое");next.put("LYRICS","");TagFile.Info a2=TagFile.rewrite(out,out2,next);check("Новое".equals(a2.values.get("TITLE")),"updated title");check(!a2.values.containsKey("LYRICS"),"removed lyrics");check("Артист".equals(a2.values.get("ARTIST")),"unchanged artist");check(Arrays.equals(TagFile.fileHash(f,before.audio),TagFile.fileHash(out2,a2.audio)),"audio SHA256 second edit");}
 public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("tarja-tags");byte[] payload=new byte[512000];new Random(20).nextBytes(payload);payload[0]=(byte)255;payload[1]=(byte)251;
 File mp3=dir.resolve("plain.mp3").toFile();Files.write(mp3.toPath(),payload);test(mp3,dir.resolve("tagged.mp3").toFile());
 File v4=dir.resolve("v4.mp3").toFile();try(OutputStream o=new FileOutputStream(v4)){o.write(new byte[]{'I','D','3',4,0,0,0,0,0,0});o.write(payload);}test(v4,dir.resolve("v4-tagged.mp3").toFile());
 File flac=dir.resolve("plain.flac").toFile();try(OutputStream o=new FileOutputStream(flac)){o.write(new byte[]{'f','L','a','C',(byte)128,0,0,34});o.write(new byte[34]);o.write(payload);}test(flac,dir.resolve("tagged.flac").toFile());
 File bad=dir.resolve("bad.mp3").toFile();Files.write(bad.toPath(),new byte[]{'I','D','3',3,0,(byte)128,0,0,0,0,1,2,3});boolean rejected=false;try{TagFile.inspect(bad);}catch(IOException e){rejected=true;}check(rejected,"unsupported flag must fail");System.out.println("MP3 ID3v2.3/v2.4 and FLAC round-trip, Unicode, deletion, preservation and audio SHA-256 tests passed");}
}
