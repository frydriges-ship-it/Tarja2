package com.tarjamp.music;
import java.util.*;
public final class QueueIndexTest {
 public static void main(String[] args){for(int n=1;n<20;n++)for(int from=0;from<n;from++)for(int to=0;to<n;to++){ArrayList<Integer> items=new ArrayList<>();for(int i=0;i<n;i++)items.add(i);items.add(to,items.remove(from));for(int i=0;i<n;i++)if(items.get(QueueIndex.move(i,from,to))!=i)throw new AssertionError("incorrect index mapping");}for(int n=1;n<20;n++)for(int remove=0;remove<n;remove++){ArrayDeque<Integer> order=new ArrayDeque<>();for(int i=n-1;i>=0;i--)order.add(i);QueueIndex.remove(order,remove);if(order.size()!=n-1)throw new AssertionError("remove length");int expected=n-2;for(int i:order)if(i!=expected--)throw new AssertionError("remove order");}System.out.println("Queue moves and removals preserve current, shuffle and history indices");}
}
