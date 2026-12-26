package com.tarjamp.music;

import android.content.*;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import java.util.*;

final class LibraryScanner {
    interface Progress {void update(int folders,List<Track> tracks);}
    static final class Result {final ArrayList<Track> tracks=new ArrayList<>();String message="";}
    static final class Directory {final String id,path;Directory(String i,String p){id=i;path=p;}}
    static final Set<String> EXT=new HashSet<>(Arrays.asList("mp3","flac","wav","wave","m4a","m4b","aac","ogg","oga","opus","wma","aiff","aif","alac","ape","wv","mp2","mpa","amr","ac3","eac3","dsf","dff","au","caf","mka","3ga","3gp","mid","midi"));
    static String normalize(String s){if(s==null)return "";s=s.replace('\\','/');while(s.length()>1&&s.endsWith("/"))s=s.substring(0,s.length()-1);if(s.equals("/sdcard")||s.startsWith("/sdcard/"))s="/storage/emulated/0"+s.substring(7);if(s.equals("/storage/self/primary")||s.startsWith("/storage/self/primary/"))s="/storage/emulated/0"+s.substring(21);if(s.startsWith("/mnt/media_rw/"))s="/storage/"+s.substring(14);return s;}
    static String rootPath(Context c,Uri tree,String id){if("com.android.externalstorage.documents".equals(tree.getAuthority())){String[] a=id.split(":",2);if(a.length==2){String volume=a[0].equalsIgnoreCase("primary")?Environment.getExternalStorageDirectory().getAbsolutePath():"/storage/"+a[0];return normalize(volume+(a[1].isEmpty()?"":"/"+a[1]));}}
        Uri doc=DocumentsContract.buildDocumentUriUsingTree(tree,id);String name="Музыка";try(Cursor cur=c.getContentResolver().query(doc,new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){if(cur!=null&&cur.moveToFirst()&&cur.getString(0)!=null)name=cur.getString(0);}catch(Exception ignored){}return "/"+name.replace('/','_');
    }
    static boolean inside(String path,String root){String p=normalize(path),r=normalize(root);return r.isEmpty()||p.equals(r)||p.startsWith(r+"/");}
    static String safe(String a,String b){return a==null||a.trim().isEmpty()||a.equals("<unknown>")?b:a;}
    static String parent(String p){int i=p.lastIndexOf('/');return i>0?p.substring(0,i):"";}
    static String name(String p){int i=p.lastIndexOf('/');return i>=0?p.substring(i+1):p;}
    static String strip(String n){int i=n.lastIndexOf('.');return i>0?n.substring(0,i):n;}
    static boolean audio(String n,String mime){if(mime!=null&&mime.startsWith("audio/"))return true;int i=n.lastIndexOf('.');return i>=0&&EXT.contains(n.substring(i+1).toLowerCase(Locale.ROOT));}
    static String key(String p){return normalize(p);}
    static android.content.SharedPreferences directIds(Context c){return c.getSharedPreferences("library-direct-ids",0);}
    static String directKey(String path){return java.util.UUID.nameUUIDFromBytes(key(path).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
    static String column(Cursor c,String n){int i=c.getColumnIndex(n);return i>=0&&!c.isNull(i)?c.getString(i):null;}
    static long number(Cursor c,String n,long fallback){int i=c.getColumnIndex(n);return i>=0&&!c.isNull(i)?c.getLong(i):fallback;}
    static long stableId(String s){long h=0xcbf29ce484222325L;for(int i=0;i<s.length();i++){h^=s.charAt(i);h*=0x100000001b3L;}return -3-(h&0x3fffffffffffffffL);}
    static Result scan(Context c,String root,String uri,boolean indexed,Progress progress){
        return scan(c,root,uri,indexed,progress,Collections.emptyList());
    }
    static Result scan(Context c,String root,String uri,boolean indexed,Progress progress,List<Track> saved){
        Result r=new Result();HashMap<String,Track> index=new HashMap<>();
        HashMap<String,Track> previous=new HashMap<>();for(Track t:saved)previous.put(t.uri.toString(),t);
        if(indexed){
            try{
                readIndex(c,root,index);
                if(index.isEmpty()&&!Thread.currentThread().isInterrupted()) {
                    android.util.Log.i("TarjaCatalog","Primary index empty; retrying aggregate external audio");
                    readVolume(c,root,index,"external");
                }
            }catch(Exception e){android.util.Log.w("TarjaCatalog","Audio query failed",e);if(uri.isEmpty())r.message="Не удалось прочитать системную медиатеку. Выбери папку напрямую.";}
            android.util.Log.i("TarjaCatalog","Indexed audio count="+index.size());
        }
        if(Thread.currentThread().isInterrupted())return r;
        if(!index.isEmpty())progress.update(0,new ArrayList<>(index.values()));
        if(!uri.isEmpty()){try{walk(c,Uri.parse(uri),root,index,r,progress,previous);}catch(SecurityException e){r.message="Доступ к папке утрачен. Выбери её заново.";}catch(Exception e){r.message="Не удалось полностью прочитать папку. Проверь доступ.";}
            if(r.tracks.isEmpty()&&!index.isEmpty()){r.tracks.addAll(index.values());r.message="Показана системная медиатека.";}else if(!index.isEmpty()){Set<Long> ids=new HashSet<>();for(Track t:r.tracks)ids.add(t.id);for(Track t:index.values())if(ids.add(t.id))r.tracks.add(t);}
        }else{r.tracks.addAll(index.values());if(r.tracks.isEmpty()&&r.message.isEmpty()&&!root.isEmpty())r.message="Выбранная папка не найдена в индексе. Выбери её заново для прямого сканирования.";}
        r.tracks.sort(Comparator.comparing(t->t.title,String.CASE_INSENSITIVE_ORDER));return r;
    }
    /** Cheap provider revision, not a file traversal. Include every mounted volume and database version. */
    static String revision(Context c){if(Build.VERSION.SDK_INT<30)return "";try{ArrayList<String> volumes=new ArrayList<>(MediaStore.getExternalVolumeNames(c));Collections.sort(volumes);StringBuilder stamp=new StringBuilder();for(String volume:volumes)stamp.append(volume).append(':').append(MediaStore.getVersion(c,volume)).append(':').append(MediaStore.getGeneration(c,volume)).append(';');return stamp.toString();}catch(Exception e){return "";}}
    static void readIndex(Context c,String root,Map<String,Track> out){
        Set<String> volumes=Build.VERSION.SDK_INT>=29?MediaStore.getExternalVolumeNames(c):Collections.singleton("external");
        if(volumes.isEmpty())volumes=Collections.singleton("external");
        for(String volume:volumes){if(Thread.currentThread().isInterrupted())return;readVolume(c,root,out,volume);}
    }
    static void readVolume(Context c,String root,Map<String,Track> out,String volume){
        Uri base=MediaStore.Audio.Media.getContentUri(volume);String[] common={"_id","duration","album_id","year","track","date_added","title","artist","album","_display_name","_data","mime_type"};String[] modern={"_id","duration","album_id","year","track","date_added","title","artist","album","_display_name","_data","relative_path","mime_type"};if(Build.VERSION.SDK_INT>=30){modern=Arrays.copyOf(modern,modern.length+1);modern[modern.length-1]="genre";}Cursor cursor=null;
            try{cursor=c.getContentResolver().query(base,Build.VERSION.SDK_INT>=29?modern:common,null,null,null);}catch(Exception e){String[] fallback=Build.VERSION.SDK_INT>=29?new String[]{"_id","duration","album_id","year","track","date_added","title","artist","album","_display_name","relative_path"}:new String[]{"_id","duration","album_id","year","track","date_added","title","artist","album","_display_name"};cursor=c.getContentResolver().query(base,fallback,null,null,null);}
            try(Cursor cur=cursor){if(cur==null){android.util.Log.w("TarjaCatalog","Null audio cursor for "+volume);return;}android.util.Log.i("TarjaCatalog","Audio cursor "+volume+" count="+cur.getCount());while(cur.moveToNext()&&!Thread.currentThread().isInterrupted()){long id=number(cur,"_id",-1);if(id<0)continue;String file=column(cur,"_display_name"),path=normalize(column(cur,"_data"));if(path.isEmpty()){String relative=column(cur,"relative_path");String prefix=volume.equals("external_primary")||volume.equals("external")?Environment.getExternalStorageDirectory().getAbsolutePath():"/storage/"+volume;path=normalize(prefix+"/"+(relative==null?"":relative)+safe(file,"audio-"+id));}String folder=parent(path);if(!inside(folder,root))continue;
                Uri item=ContentUris.withAppendedId(base,id);long stable=volume.equals("external_primary")||volume.equals("external")?id:stableId(item.toString());stable=directIds(c).getLong(directKey(path),stable);Track t=new Track(stable,number(cur,"duration",0),number(cur,"album_id",0),safe(column(cur,"title"),strip(name(path))),safe(column(cur,"artist"),"Неизвестный артист"),safe(column(cur,"album"),name(folder)),item,folder,(int)number(cur,"year",0),(int)number(cur,"track",0),number(cur,"date_added",0)*1000L,safe(file,name(path)),column(cur,"genre"),column(cur,"mime_type"));out.put(key(path),t);}}
    }
    static Result directMusic(Context c,String root,Progress progress){Result result=new Result();java.io.File start=root.isEmpty()?Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC):new java.io.File(root);try{start=start.getCanonicalFile();}catch(java.io.IOException e){return result;}if(!start.isDirectory()||!start.canRead())return result;String boundary=normalize(start.getPath());if(boundary.equals("/")||boundary.equals("/storage")||boundary.equals("/storage/emulated")||boundary.equals(normalize(Environment.getExternalStorageDirectory().getAbsolutePath())))return result;ArrayDeque<java.io.File> dirs=new ArrayDeque<>();dirs.add(start);Set<String> seen=new HashSet<>();int folders=0;android.content.SharedPreferences.Editor ids=directIds(c).edit();while(!dirs.isEmpty()&&!Thread.currentThread().isInterrupted()){java.io.File dir=dirs.removeFirst();String path;try{path=normalize(dir.getCanonicalPath());}catch(java.io.IOException e){continue;}if(!inside(path,boundary)||!seen.add(path))continue;folders++;java.io.File[] files;try{files=dir.listFiles();}catch(SecurityException e){continue;}if(files==null)continue;for(java.io.File f:files){if(Thread.currentThread().isInterrupted())break;if(f.isDirectory()){dirs.addLast(f);continue;}if(!f.isFile()||!f.canRead()||!audio(f.getName(),null))continue;try{String full=normalize(f.getCanonicalPath());if(!inside(full,boundary))continue;android.net.Uri uri=android.net.Uri.fromFile(f);Track t=metadata(c,uri,path,f.getName());long id=directIds(c).getLong(directKey(full),t.id);ids.putLong(directKey(full),id);result.tracks.add(new Track(id,t.duration,t.albumId,t.title,t.artist,t.album,t.uri,t.folder,t.year,t.trackNumber,t.addedAt>0?t.addedAt:f.lastModified(),t.fileName,t.genre,t.mime));}catch(java.io.IOException|SecurityException ignored){} }if(folders%12==0&&!result.tracks.isEmpty())progress.update(folders,result.tracks);}if(!Thread.currentThread().isInterrupted()){ids.apply();result.tracks.sort(Comparator.comparing(t->t.title,String.CASE_INSENSITIVE_ORDER));if(!result.tracks.isEmpty()){result.message="Прямое чтение доступных аудиофайлов";android.util.Log.i("TarjaCatalog","Direct Music count="+result.tracks.size());progress.update(folders,result.tracks);}}return result;}
    static void walk(Context c,Uri tree,String root,Map<String,Track> index,Result r,Progress progress,Map<String,Track> previous){
        ContentResolver resolver=c.getContentResolver();String rootId=DocumentsContract.getTreeDocumentId(tree);ArrayDeque<Directory> todo=new ArrayDeque<>();todo.add(new Directory(rootId,root));Set<String> visited=new HashSet<>();int folders=0;long last=0;
        String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_LAST_MODIFIED};
        while(!todo.isEmpty()&&!Thread.currentThread().isInterrupted()){Directory dir=todo.removeFirst();if(!visited.add(dir.id))continue;folders++;Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,dir.id);
            try(Cursor cur=resolver.query(children,cols,null,null,null)){if(cur==null)continue;while(cur.moveToNext()&&!Thread.currentThread().isInterrupted()){
                String id=cur.getString(0),n=cur.getString(1),mime=cur.getString(2);if(id==null||n==null)continue;n=n.replace('/','_');
                if(DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){todo.addLast(new Directory(id,normalize(dir.path+"/"+n)));continue;}if(!audio(n,mime))continue;
                Uri item=DocumentsContract.buildDocumentUriUsingTree(tree,id);String full=normalize(dir.path+"/"+n);Track old=index.get(key(full));if(old!=null){r.tracks.add(new Track(old.id,old.duration,old.albumId,old.title,old.artist,old.album,old.uri,dir.path,old.year,old.trackNumber,old.addedAt>0?old.addedAt:number(cur,DocumentsContract.Document.COLUMN_LAST_MODIFIED,0),old.fileName,old.genre,old.mime));}else{long modified=number(cur,DocumentsContract.Document.COLUMN_LAST_MODIFIED,0);Track cached=previous.get(item.toString());
                  if(modified>0&&cached!=null&&cached.addedAt==modified&&cached.folder.equals(dir.path)&&cached.fileName.equals(n)&&cached.duration>0)r.tracks.add(cached);
                  else r.tracks.add(metadata(c,item,dir.path,n,modified));}
                long now=SystemClock.elapsedRealtime();if(now-last>800){last=now;progress.update(folders,r.tracks);}
            }}catch(SecurityException e){throw e;}catch(Exception e){r.message="Некоторые папки не удалось прочитать.";}
            long now=SystemClock.elapsedRealtime();if(now-last>800){last=now;progress.update(folders,r.tracks);}
        }progress.update(folders,r.tracks);
    }
    static int parseNumber(String s){try{return Integer.parseInt(s.split("[^0-9]")[0]);}catch(Exception e){return 0;}}
    static Track metadata(Context c,Uri uri,String dir,String n){return metadata(c,uri,dir,n,0);}
    static Track metadata(Context c,Uri uri,String dir,String n,long modified){String title=strip(n),artist="Неизвестный артист",album=name(dir),genre="",mime="";long duration=0;int year=0,track=0;MediaMetadataRetriever m=new MediaMetadataRetriever();try{m.setDataSource(c,uri);title=safe(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),title);artist=safe(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),artist);album=safe(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),album);String d=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);if(d!=null)duration=Long.parseLong(d);year=parseNumber(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR));track=parseNumber(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER));genre=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE);mime=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE);}catch(Exception ignored){}finally{try{m.release();}catch(Exception ignored){}}return new Track(stableId(uri.toString()),duration,0,title,artist,album,uri,dir,year,track,modified,n,genre,mime);}
}