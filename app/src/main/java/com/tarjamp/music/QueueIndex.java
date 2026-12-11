package com.tarjamp.music;
final class QueueIndex {
 static void remove(java.util.ArrayDeque<Integer> indexes,int removed){java.util.ArrayDeque<Integer> kept=new java.util.ArrayDeque<>();for(int i:indexes)if(i!=removed)kept.add(i>removed?i-1:i);indexes.clear();indexes.addAll(kept);}
 static int move(int index,int from,int to){if(index==from)return to;if(from<index&&index<=to)return index-1;if(to<=index&&index<from)return index+1;return index;}
}
