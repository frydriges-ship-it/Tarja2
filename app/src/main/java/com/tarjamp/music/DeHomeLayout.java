package com.tarjamp.music;
import java.util.*;
import android.view.*;
import android.widget.*;

/** Reorders existing collection sections, without changing data, catalog or navigation. */
final class DeHomeLayout {
    static final String[] IDS={"wave","tracks","recent","categories","stats","shortcuts"};
    static final String[] NAMES={"Волна","Все треки","Недавно добавленные","Категории медиатеки","История и статистика","Управление папками"};
    static List<String> order(String raw){LinkedHashSet<String> out=new LinkedHashSet<>();for(String k:raw.split(","))if(Arrays.asList(IDS).contains(k))out.add(k);out.addAll(Arrays.asList(IDS));return new ArrayList<>(out);}
    static String title(String id){int n=Arrays.asList(IDS).indexOf(id);return n<0?id:NAMES[n];}
    static boolean shown(MainActivity h,String id){return id.equals("tracks")||id.equals("categories")||!Arrays.asList(h.prefs.getString("deHomeHidden","").split(",")).contains(id);}
    static void apply(MainActivity h,LinearLayout parent,Map<String,List<View>> groups,View tail){
        if(!h.prefs.contains("deHomeOrder")&&!h.prefs.contains("deHomeHidden"))return;
        parent.removeAllViews();
        for(String id:order(h.prefs.getString("deHomeOrder","")))if(shown(h,id)){
            List<View> views=groups.get(id);if(views!=null)for(View view:views)parent.addView(view);
        }
        parent.addView(tail);
    }
    static void edit(MainActivity h,LinearLayout rows,Runnable reload){
        h.add(rows,h.label("ПОРЯДОК И ВИДИМОСТЬ БЛОКОВ"));
        List<String> order=order(h.prefs.getString("deHomeOrder",""));
        for(String id:order){
            LinearLayout row=h.horizontal();
            Switch show=h.museSwitch();show.setText(title(id));show.setTextColor(h.fg);show.setChecked(shown(h,id));show.setEnabled(!id.equals("tracks")&&!id.equals("categories"));h.weighted(row,show);
            show.setOnCheckedChangeListener((b,on)->{LinkedHashSet<String> hidden=new LinkedHashSet<>(Arrays.asList(h.prefs.getString("deHomeHidden","").split(",")));hidden.remove("");if(on)hidden.remove(id);else hidden.add(id);h.prefs.edit().putString("deHomeHidden",android.text.TextUtils.join(",",hidden)).apply();});
            for(int step:new int[]{-1,1}){TextView arrow=h.button(step<0?"↑":"↓",()->{int i=order.indexOf(id),j=i+step;if(j<0||j>=order.size())return;Collections.swap(order,i,j);h.prefs.edit().putString("deHomeOrder",android.text.TextUtils.join(",",order)).apply();reload.run();});row.addView(arrow,new LinearLayout.LayoutParams(h.dp(44),h.dp(44)));}
            h.add(rows,row);
        }
    }
}
