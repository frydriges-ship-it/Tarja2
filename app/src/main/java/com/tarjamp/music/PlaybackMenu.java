package com.tarjamp.music;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

final class PlaybackMenu {
    static final String[] ORDER={"По порядку","Все треки списка случайно","Треки случайно, папки по порядку","Папки случайно, треки по порядку","Папки и треки случайно","Альбомы случайно, треки по порядку"};
    static String[] menuOptions(){String[] items=java.util.Arrays.copyOf(ORDER,ORDER.length+2);items[ORDER.length]="Глубина случайности…";items[ORDER.length+1]="Настроить случайность";return items;}
    static String icon(PlayerService s){return new String[]{"shuffleOff","shuffle","shuffleTracks","shuffleGroups","shuffleBoth","shuffleAlbums"}[s==null?0:order(s)];}
    static String scopeIcon(PlayerService s){if(s==null)return "repeat";if(s.scope==1||s.repeat)return "repeatOne";return new String[]{"repeat","repeatOne","scopeFolder","scopeAlbum","scopeFolders","scopeAll"}[Math.max(0,Math.min(5,s.scope))];}
    static int order(PlayerService s){return s.shuffleMode==3&&s.shuffleGroup==2?5:Math.max(0,Math.min(4,s.shuffleMode));}
    static void show(MainActivity h,View anchor,String[] names,int selected,IntConsumer action){
        if(!anchor.isAttachedToWindow())return;
        LinearLayout items=h.vertical();
        items.setPadding(h.dp(8),h.dp(8),h.dp(8),h.dp(8));
        ScrollView scroll=new ScrollView(h);
        scroll.setBackground(h.skin.sheet());
        scroll.addView(items);
        int[] point=new int[2];
        anchor.getLocationOnScreen(point);
        int w=Math.min(h.dp(286),h.getResources().getDisplayMetrics().widthPixels-h.dp(24));
        int left=Math.max(h.dp(12),Math.min(point[0]+anchor.getWidth()/2-w/2,h.getResources().getDisplayMetrics().widthPixels-w-h.dp(12)));
        int above=point[1]-h.safeTop-h.dp(12);
        int below=h.getResources().getDisplayMetrics().heightPixels-point[1]-anchor.getHeight()-h.safeBottom-h.dp(12);
        boolean up=above>=below;
        int screenHeight=h.getResources().getDisplayMetrics().heightPixels;
        int top=h.safeTop+h.dp(12),bottom=screenHeight-h.safeBottom-h.dp(12);
        int height=Math.max(h.dp(60),Math.min(h.dp(16+48*names.length),bottom-top));
        int preferred=up?point[1]-height-h.dp(6):point[1]+anchor.getHeight()+h.dp(6);
        int y=Math.max(top,Math.min(preferred,bottom-height));
        PopupWindow window=new PopupWindow(scroll,w,height,true);
        window.setOutsideTouchable(true);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setElevation(h.dp(9));
        window.setAnimationStyle(0);
        for(int i=0;i<names.length;i++){
            int index=i;
            TextView label=h.text(names[i],15,selected==i?h.accent:h.fg);
            label.setPadding(h.dp(13),0,h.dp(8),0);
            label.setGravity(Gravity.CENTER_VERTICAL);
            label.setSelected(i==selected);
            if(i==selected)label.setBackground(h.shape(h.blend(h.panel,h.accent,.14f),12));
            label.setOnClickListener(v->{window.dismiss();action.accept(index);});
            items.addView(label,new LinearLayout.LayoutParams(-1,h.dp(48)));
        }
        scroll.setPivotX(point[0]+anchor.getWidth()*.5f-left);
        scroll.setPivotY(Math.max(0,Math.min(height,point[1]+anchor.getHeight()/2-y)));
        window.showAtLocation(anchor,Gravity.TOP|Gravity.LEFT,left,y);
        if(h.motion){scroll.setAlpha(0f);scroll.setScaleX(.86f);scroll.setScaleY(.78f);NativeMotion.transform(scroll,0,0,1,1,190,null);}
    }
}
