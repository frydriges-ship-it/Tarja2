package com.tarjamp.music;

import java.util.*;

/** Stable priority order with artist separation. Never drops or repeats an index. */
final class SmartOrder {
    static final class Item {
        final int index; final String artist; final long last; final int plays;
        Item(int index,String artist,long last,int plays){this.index=index;this.artist=normalize(artist);this.last=Math.max(0,last);this.plays=Math.max(0,plays);}
    }
    static String normalize(String s){return s==null?"":s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");}
    static final class Bucket {
        final String artist; final ArrayDeque<Item> items=new ArrayDeque<>();
        Bucket(String artist){this.artist=artist;}
    }
    static ArrayList<Integer> arrange(List<Item> input,String previous,int priority,boolean separate){
        ArrayList<Item> ranked=new ArrayList<>(input);
        if(priority==1)ranked.sort(Comparator.comparingInt(i->i.last==0&&i.plays==0?0:1));
        else if(priority==2)ranked.sort(Comparator.comparingLong((Item i)->i.last).thenComparingInt(i->i.plays));
        else if(priority==3)ranked.sort(Comparator.comparingInt((Item i)->i.plays).thenComparingLong(i->i.last));
        ArrayList<Integer> out=new ArrayList<>(ranked.size());
        if(!separate){for(Item i:ranked)out.add(i.index);return out;}
        final Map<Integer,Integer> rank=new HashMap<>();
        LinkedHashMap<String,Bucket> grouped=new LinkedHashMap<>();
        for(int p=0;p<ranked.size();p++){
            Item i=ranked.get(p);rank.put(i.index,p);
            // Unknown artist should not prevent unrelated unknown tracks from playing.
            String key=i.artist.isEmpty()?"#"+i.index:i.artist;
            grouped.computeIfAbsent(key,Bucket::new).items.add(i);
        }
        Comparator<Bucket> byRank=Comparator.comparingInt(b->rank.get(b.items.peek().index));
        Comparator<Bucket> bySize=Comparator.<Bucket>comparingInt(b->b.items.size()).reversed().thenComparing(byRank);
        TreeSet<Bucket> ranks=new TreeSet<>(byRank),sizes=new TreeSet<>(bySize);
        ranks.addAll(grouped.values());sizes.addAll(grouped.values());
        String last=normalize(previous);int remaining=ranked.size();
        while(!ranks.isEmpty()){
            Bucket first=ranks.first(),largest=sizes.first(),chosen=first;
            if(largest.items.size()*2>=remaining&&!largest.artist.equals(last))chosen=largest;
            if(chosen.artist.equals(last)&&ranks.size()>1){
                Bucket next=ranks.higher(chosen);chosen=next==null?ranks.first():next;
            }
            ranks.remove(chosen);sizes.remove(chosen);Item item=chosen.items.removeFirst();out.add(item.index);last=chosen.artist;remaining--;
            if(!chosen.items.isEmpty()){ranks.add(chosen);sizes.add(chosen);}
        }
        return out;
    }
}
