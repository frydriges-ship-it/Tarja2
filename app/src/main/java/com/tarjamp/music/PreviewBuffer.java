package com.tarjamp.music;

import java.io.*;
import java.util.ArrayList;

/** Replay already-read bytes when a decoder seeks in a forward-only provider stream.
 * Blocks are allocated lazily, never persisted, and bounded per preview. */
final class PreviewBuffer implements Closeable {
    private static final int BLOCK=64*1024;
    private static final int LIMIT=16*1024*1024;
    private final InputStream stream;
    private final ArrayList<byte[]> blocks=new ArrayList<>();
    private int filled;
    private boolean eof;
    private volatile boolean closed;

    PreviewBuffer(InputStream stream){this.stream=stream;}

    public synchronized int readAt(long pos,byte[] out,int offset,int size)throws IOException{
        if(closed)throw new IOException("Preview closed");
        if(pos<0||offset<0||size<0||offset>out.length-size)throw new IllegalArgumentException();
        if(size==0)return 0;
        if(pos>=LIMIT)return -1;
        int start=(int)pos;
        int end=start+Math.min(size,LIMIT-start);
        while(!closed&&!eof&&filled<end){
            int index=filled/BLOCK,within=filled%BLOCK;
            if(index==blocks.size())blocks.add(new byte[BLOCK]);
            int got=stream.read(blocks.get(index),within,BLOCK-within);
            if(got<0)eof=true;
            else if(got==0)throw new IOException("Provider returned no bytes");
            else filled+=got;
        }
        if(closed||filled<=start)return -1;
        int count=Math.min(filled,end)-start;
        for(int copied=0;copied<count;){
            int cursor=start+copied;
            int n=Math.min(count-copied,BLOCK-cursor%BLOCK);
            System.arraycopy(blocks.get(cursor/BLOCK),cursor%BLOCK,out,offset+copied,n);
            copied+=n;
        }
        return count;
    }
    public synchronized long getSize(){return eof||filled==LIMIT?filled:-1L;}
    @Override public void close()throws IOException{
        if(closed)return;
        closed=true;
        stream.close();
    }
}
