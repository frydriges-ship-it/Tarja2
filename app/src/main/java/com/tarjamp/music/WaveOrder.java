package com.tarjamp.music;

import java.util.*;

/** Shuffle by a bounded distance so low randomness preserves the ranking. */
final class WaveOrder {
    static void apply(List<Track> tracks,int percent,Set<Long> previous,long playing,long seed){
        int n=tracks.size();
        if(n<2)return;
        Random r=new Random(seed);
        double p=Math.min(100,Math.max(0,percent))/100d;
        int range=(int)Math.round((n-1)*p*p);
        for(int i=0;i<n-1;i++){
            int span=Math.min(n-i-1,range);
            if(span>0)Collections.swap(tracks,i,i+r.nextInt(span+1));
        }
        int count=Math.min(8,Math.max(1,n/3));
        for(int i=0;i<count;i++){
            int best=i;
            int score=Integer.MAX_VALUE;
            for(int j=i;j<Math.min(n,i+48);j++){
                Track t=tracks.get(j);
                int cost=j-i;
                if(i==0&&t.id==playing)cost+=10000;
                if(previous.contains(t.id))cost+=80;
                if(i>0&&Objects.equals(tracks.get(i-1).artist,t.artist))cost+=18;
                if(cost<score){score=cost;best=j;}
                if(score==0)break;
            }
            Collections.swap(tracks,i,best);
        }
    }
}
