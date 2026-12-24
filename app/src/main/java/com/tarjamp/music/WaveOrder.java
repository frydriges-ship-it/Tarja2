package com.tarjamp.music;

import java.util.*;

/** Shuffle by a bounded distance so low randomness preserves the ranking. */
final class WaveOrder {
    static void apply(List<Track> tracks,int percent,Set<Long> previous,long playing,long seed){
        int n=tracks.size();
        if(n<2)return;
        Random r=new Random(seed);
        ShufflePolicy.wave(tracks,percent,r);
        if(percent==0){if(tracks.get(0).id==playing){for(int j=1;j<n;j++)if(tracks.get(j).id!=playing){Collections.swap(tracks,0,j);break;}}return;}
        int count=Math.min(8,Math.max(1,n/3));
        for(int i=0;i<count;i++){
            int best=i;
            int score=Integer.MAX_VALUE;
            for(int j=i;j<Math.min(n,i+48);j++){
                Track t=tracks.get(j);
                int cost=j-i;
                if(i==0&&t.id==playing)cost+=10000;
                if(previous.contains(t.id))cost+=Math.max(1,percent/2);
                if(i>0&&Objects.equals(tracks.get(i-1).artist,t.artist))cost+=Math.max(1,percent/5);
                if(cost<score){score=cost;best=j;}
                if(score==0)break;
            }
            Collections.swap(tracks,i,best);
        }
    }
}
