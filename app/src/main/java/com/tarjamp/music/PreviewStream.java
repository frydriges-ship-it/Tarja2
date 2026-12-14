package com.tarjamp.music;

import java.io.*;

final class PreviewStream extends android.media.MediaDataSource {
    private final PreviewBuffer buffer;
    PreviewStream(InputStream stream){buffer=new PreviewBuffer(stream);}
    @Override public int readAt(long pos,byte[] out,int offset,int size)throws IOException{
        return buffer.readAt(pos,out,offset,size);
    }
    @Override public long getSize(){return buffer.getSize();}
    @Override public void close()throws IOException{buffer.close();}
}
