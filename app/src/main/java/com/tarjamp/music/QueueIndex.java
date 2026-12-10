package com.tarjamp.music;
final class QueueIndex {
 static int move(int index,int from,int to){if(index==from)return to;if(from<index&&index<=to)return index-1;if(to<=index&&index<from)return index+1;return index;}
}
