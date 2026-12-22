package com.tarjamp.music;
import java.util.*;
public final class DeThemeModelTest {
    private static void check(boolean value) { if (!value) throw new AssertionError(); }
    public static void main(String[] args) {
        for (int i=0;i<4;i++) {
            check(DeThemeModel.full(i)==(i==0||i==1));
            check(DeThemeModel.light(i)==(i==1||i==3));
        }
        List<Integer> order=new ArrayList<>(Arrays.asList(5,4,3,2,1));
        int active=DeThemeModel.reverseQueue(order,2);
        check(active==2&&order.equals(Arrays.asList(1,2,3,4,5)));
        order=new ArrayList<>(Arrays.asList(8,7,6,3));
        check(DeThemeModel.reverseQueue(order,2)==1&&order.get(1)==6);
        order=new ArrayList<>(Collections.singletonList(4));
        check(DeThemeModel.reverseQueue(order,0)==0&&order.get(0)==4);
    }
}
