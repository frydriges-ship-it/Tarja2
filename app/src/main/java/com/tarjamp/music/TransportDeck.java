package com.tarjamp.music;

import android.view.*;
import android.widget.*;
import java.util.*;

/** Measures the transport independently of the art. Scroll only on compact screens. */
final class TransportDeck extends ScrollView {
    final MainActivity host;
    final LinearLayout rows;
    final ArrayList<String> ids=new ArrayList<>();
    final View well;
    TransportDeck(MainActivity h, View artwork, Map<String,View> blocks){
        super(h);
        host=h;well=artwork;
        setFillViewport(true);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setVerticalScrollBarEnabled(false);
        rows=h.vertical();
        rows.setGravity(Gravity.CENTER_VERTICAL);
        addView(rows,new ScrollView.LayoutParams(-1,-2));
        for(String key:h.playerBlockOrder()){
            View v=blocks.get(key);
            if(v==null||v==artwork||v.getVisibility()==GONE)continue;
            ids.add(key);
            int inset=h.dp(Math.min(36,Math.max(8,h.padding+h.designInt("blockInset_"+key,0))));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
            lp.leftMargin=lp.rightMargin=inset;
            rows.addView(v,lp);
        }
    }
    int measureArt(int width,int height){
        int sum=0,gaps=0;
        for(int i=0;i<ids.size();i++){
            View child=rows.getChildAt(i);
            LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)child.getLayoutParams();
            child.measure(MeasureSpec.makeMeasureSpec(Math.max(1,width-lp.leftMargin-lp.rightMargin),MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
            String k=ids.get(i);
            int gap=host.designInt("blockGap_"+k,k.equals("info")?host.designInt("coverInfoGap",16):host.designInt("playerSpacing",8));
            lp.topMargin=host.dp(Math.max(0,Math.min(32,gap)));
            sum+=child.getMeasuredHeight();gaps+=lp.topMargin;
        }
        int ideal=host.service==null||host.service.current()==null?Math.min(width,host.dp(204)+host.safeTop):width;
        int art=Math.max(0,Math.min(ideal,Math.max(height-sum,Math.min((int)(height*.48f),height-host.dp(122)))));
        int spare=Math.max(0,height-art-sum);
        for(int i=0;i<ids.size();i++){
            LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)rows.getChildAt(i).getLayoutParams();
            if(spare<gaps)lp.topMargin=Math.round(lp.topMargin*(float)spare/gaps);
            else lp.topMargin+=(spare-gaps)/(ids.size()+1);
        }
        return art;
    }
}
