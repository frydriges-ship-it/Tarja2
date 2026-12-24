package com.tarjamp.music;

import java.util.Collections;
import java.util.List;

/** Stable IDs: existing profiles 0–3 never change. New pairs append only. */
final class DeThemeModel {
    static final String[] FAMILIES={"DeBoobs","DeTits","DeGlass","DeAnalog","DeCinema","DeMinimal","DeSpectrum"};
    static final int COUNT=FAMILIES.length*2;
    static int normalize(int id){return id>=0&&id<COUNT?id:0;}
    static int family(int id){return normalize(id)/2;}
    static boolean full(int id) { return family(id)==0; }
    static String name(int id){return FAMILIES[family(id)]+(light(id)?" Light":" Night");}
    static boolean light(int id) { return (id & 1) != 0; }
    static int reverseQueue(List<Integer> order, int active) {
        Collections.reverse(order);
        return order.size() - 1 - active;
    }
}
