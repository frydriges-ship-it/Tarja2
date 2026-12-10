package com.tarjamp.music;
import android.net.Uri;
final class Track {
    final long id, duration, albumId, addedAt; final int year, trackNumber; final String title, artist, album, folder, fileName, genre, mime; final Uri uri;
    Track(long id, long duration, long albumId, String title, String artist, String album, Uri uri, String folder) {
        this(id,duration,albumId,title,artist,album,uri,folder,0,0);
    }
    Track(long id,long duration,long albumId,String title,String artist,String album,Uri uri,String folder,int year,int trackNumber){
        this(id,duration,albumId,title,artist,album,uri,folder,year,trackNumber,0);
    }
    Track(long id,long duration,long albumId,String title,String artist,String album,Uri uri,String folder,int year,int trackNumber,long addedAt){
        this(id,duration,albumId,title,artist,album,uri,folder,year,trackNumber,addedAt,"","","");
    }
    Track(long id,long duration,long albumId,String title,String artist,String album,Uri uri,String folder,int year,int trackNumber,long addedAt,String fileName,String genre,String mime){
        this.fileName=fileName==null?"":fileName;this.genre=genre==null?"":genre;this.mime=mime==null?"":mime;this.addedAt=Math.max(0,addedAt);this.year=year;this.trackNumber=trackNumber;this.id=id; this.duration=duration; this.albumId=albumId; this.title=title; this.artist=artist; this.album=album; this.uri=uri; this.folder=folder;
    }
    String formatName(){String n=fileName.toLowerCase(java.util.Locale.ROOT);int dot=n.lastIndexOf('.');if(dot>=0&&dot<n.length()-1)return n.substring(dot+1).toUpperCase(java.util.Locale.ROOT);if(mime.startsWith("audio/")){String m=mime.substring(6);return m.equals("mpeg")?"MP3":m.equals("mp4")?"M4A":m.replace("x-","").toUpperCase(java.util.Locale.ROOT);}return "";}
    Track withAddedAt(long at){return new Track(id,duration,albumId,title,artist,album,uri,folder,year,trackNumber,at,fileName,genre,mime);}
}
