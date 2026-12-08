package com.tarjamp.music;
import android.net.Uri;
final class Track {
    final long id, duration, albumId, addedAt; final int year, trackNumber; final String title, artist, album, folder; final Uri uri;
    Track(long id, long duration, long albumId, String title, String artist, String album, Uri uri, String folder) {
        this(id,duration,albumId,title,artist,album,uri,folder,0,0);
    }
    Track(long id,long duration,long albumId,String title,String artist,String album,Uri uri,String folder,int year,int trackNumber){
        this(id,duration,albumId,title,artist,album,uri,folder,year,trackNumber,0);
    }
    Track(long id,long duration,long albumId,String title,String artist,String album,Uri uri,String folder,int year,int trackNumber,long addedAt){
        this.addedAt=Math.max(0,addedAt);this.year=year;this.trackNumber=trackNumber;this.id=id; this.duration=duration; this.albumId=albumId; this.title=title; this.artist=artist; this.album=album; this.uri=uri; this.folder=folder;
    }
    Track withAddedAt(long at){return new Track(id,duration,albumId,title,artist,album,uri,folder,year,trackNumber,at);}
}
