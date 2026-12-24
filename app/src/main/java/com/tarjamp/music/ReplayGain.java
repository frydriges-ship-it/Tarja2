package com.tarjamp.music;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.Locale;

/** Bounded tag-only reads. ID3 TXXX and FLAC Vorbis comments, never scans the audio payload. */
final class ReplayGain {
    static final int LIMIT=4*1024*1024;
    static float read(Context c,Uri uri){
        SharedPreferences p=c.getSharedPreferences("audio",0);
        ReplayGainPolicy.Tags tags=new ReplayGainPolicy.Tags();
        try(InputStream raw=c.getContentResolver().openInputStream(uri)){
            if(raw!=null)readTags(new BufferedInputStream(raw),tags);
        }catch(Exception ignored){}
        return ReplayGainPolicy.multiplier(tags,p.getBoolean("rgAlbum",false),
            Math.max(-120,Math.min(120,p.getInt("rgPreamp",0)))/10.0,
            Math.max(-240,Math.min(0,p.getInt("rgMissing",0)))/10.0,p.getBoolean("rgProtect",true));
    }
    static void readTags(InputStream in,ReplayGainPolicy.Tags tags)throws IOException{
        byte[] first=new byte[4];if(readFully(in,first,4)!=4)return;
        if(first[0]=='f'&&first[1]=='L'&&first[2]=='a'&&first[3]=='C'){
            int remaining=LIMIT;
            while(remaining>=4){
                byte[] head=new byte[4];if(readFully(in,head,4)!=4)return;
                int type=head[0]&127,n=((head[1]&255)<<16)|((head[2]&255)<<8)|(head[3]&255);
                remaining-=4;if(n>remaining)return;remaining-=n;
                byte[] data=new byte[n];if(readFully(in,data,n)!=n)return;
                if(type==4)vorbis(data,tags);
                if((head[0]&128)!=0)return;
            }
        }else if(first[0]=='I'&&first[1]=='D'&&first[2]=='3'){
            int version=first[3]&255;byte[] head=new byte[6];if(readFully(in,head,6)!=6||version<3||version>4)return;
            int n=sync(head,2);if(n<0||n>LIMIT)return;byte[] data=new byte[n];if(readFully(in,data,n)!=n)return;
            int pos=0,flags=head[1]&255;
            if((flags&128)!=0)return; // unsynchronization requires a complete ID3 decoder
            if((flags&64)!=0){if(n<4)return;pos=version==4?sync(data,0):4+int32(data,0);}
            while(pos>=0&&pos<=n-10){
                String id=new String(data,pos,4,StandardCharsets.US_ASCII);int size=version==4?sync(data,pos+4):int32(data,pos+4);
                int frameFlags=data[pos+9]&255;pos+=10;if(size<=0||size>n-pos)return;
                if(id.equals("TXXX")&&frameFlags==0&&size>1){
                    int enc=data[pos]&255;Charset charset=enc==0?StandardCharsets.ISO_8859_1:enc==1?StandardCharsets.UTF_16:enc==2?StandardCharsets.UTF_16BE:enc==3?StandardCharsets.UTF_8:null;
                    if(charset!=null){String text=new String(data,pos+1,size-1,charset);int split=text.indexOf(0);if(split>0)tags.add(text.substring(0,split),text.substring(split+1).replace("\u0000","").replace("\ufeff",""));}
                }
                pos+=size;
            }
        }
    }
    static void vorbis(byte[] data,ReplayGainPolicy.Tags tags){
        ByteBuffer b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        try{int vendor=b.getInt();if(vendor<0||vendor>b.remaining()-4)return;b.position(b.position()+vendor);int count=b.getInt();if(count<0||count>100000)return;
            for(int i=0;i<count;i++){int n=b.getInt();if(n<0||n>b.remaining())return;byte[] field=new byte[n];b.get(field);String text=new String(field,StandardCharsets.UTF_8);int split=text.indexOf('=');if(split>0)tags.add(text.substring(0,split),text.substring(split+1));}
        }catch(BufferUnderflowException ignored){}
    }
    static int int32(byte[] b,int at){return ((b[at]&255)<<24)|((b[at+1]&255)<<16)|((b[at+2]&255)<<8)|(b[at+3]&255);}
    static int sync(byte[] b,int at){int n=0;for(int i=0;i<4;i++){int x=b[at+i]&255;if(x>127)return -1;n=(n<<7)|x;}return n;}
    static int readFully(InputStream in,byte[] b,int count)throws IOException{int pos=0,n;while(pos<count&&(n=in.read(b,pos,count-pos))>0)pos+=n;return pos;}
}
