package com.tarjamp.music;

import java.util.Collections;
import java.util.List;

/** Shared pure model for the four theme families and the mirrored wheel. */
final class DeThemeModel {
    static boolean full(int id) { return id < 2; }
    static boolean light(int id) { return (id & 1) != 0; }
    static int reverseQueue(List<Integer> order, int active) {
        Collections.reverse(order);
        return order.size() - 1 - active;
    }
}
