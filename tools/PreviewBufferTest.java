package com.tarjamp.music;

import java.io.*;
import java.util.*;

public final class PreviewBufferTest {
    public static void main(String[] args)throws Exception{
        byte[] source=new byte[300017];
        new Random(42).nextBytes(source);
        InputStream input=new ByteArrayInputStream(source){
            @Override public int read(byte[] b,int offset,int len){
                return super.read(b,offset,Math.min(len,1207));
            }
        };
        PreviewBuffer buffer=new PreviewBuffer(input);
        if(buffer.getSize()!=-1)throw new AssertionError("Premature length");
        byte[] output=new byte[91000];
        for(int pos:new int[]{0,65535,170000,500,296000,300017,0}){
            int count=buffer.readAt(pos,output,5,90000);
            int expected=Math.min(90000,source.length-pos);
            if(count!=(expected==0?-1:expected))throw new AssertionError("Unexpected count");
            for(int i=0;i<count;i++)if(output[i+5]!=source[i+pos])throw new AssertionError("Sample mismatch");
        }
        if(buffer.getSize()!=source.length||buffer.readAt(0,output,0,0)!=0)throw new AssertionError("Bad end");
        buffer.close();
        try{buffer.readAt(0,output,0,1);throw new AssertionError("Read after close");}
        catch(IOException expected){}
        System.out.println("Forward-only preview: partial reads, seeks, EOF and close passed");
    }
}
