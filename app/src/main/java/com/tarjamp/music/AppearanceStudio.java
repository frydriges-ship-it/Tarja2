package com.tarjamp.music;

import android.app.Dialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;

/** Independent choices. Dismissing the preview leaves the active theme untouched. */
final class AppearanceStudio {
    static final String[] transitions={"Стекло","Сдвиг","Растворение","Сразу","Куб","Переворот","Веер","Изгиб","Зум"};
    static final String[] forms={"Цунами","Орбита","Лепестки","Мягкий квадрат"};
    static final int[] effects={8,2,1,0,4,5,6,7,3};
    final MainActivity h;
    final Dialog dialog;
    final LinearLayout rows;
    final FrameLayout preview;
    final int[] choices;
    final Bitmap[] samples=new Bitmap[2];
    int page;
    AppearanceStudio(MainActivity h){
        this.h=h;dialog=new Dialog(h);
        choices=new int[]{h.fullBleed()?0:1,h.liquid()?0:1,Math.max(0,Math.min(8,h.designInt("artTransition",0))),Math.max(0,Math.min(3,h.designInt("orbForm",0)))};
        LinearLayout root=h.vertical();root.setBackground(h.skin.sheet());root.setPadding(h.dp(16),h.dp(12),h.dp(16),h.dp(12));
        h.add(root,h.text("Оформление",22,h.fg));h.gap(root,10);
        preview=new FrameLayout(h);root.addView(preview,-1,h.dp(146));
        ScrollView scroll=new ScrollView(h);rows=h.vertical();scroll.addView(rows);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout actions=h.horizontal();h.weighted(actions,h.button("Отмена",dialog::dismiss));h.gap(actions,8);
        h.weighted(actions,h.button("Применить",()->{
            h.prefs.edit().putBoolean("fullBleedMuse",choices[0]==0).putBoolean("darkLiquidGlass",choices[1]==0)
                .putInt("artTransition",choices[2]).putInt("orbForm",choices[3]).apply();
            h.parkedPlayer=null;h.parkedFolders.clear();h.loadDesign();dialog.dismiss();h.build();
        }));h.add(root,actions);
        for(int i=0;i<2;i++){
            Bitmap b=Bitmap.createBitmap(320,320,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(3);
            p.setShader(new LinearGradient(0,0,320,300,i==0?0xff152955:0xff6a1744,i==0?0xff22c4ae:0xffffae56,Shader.TileMode.CLAMP));c.drawPaint(p);
            p.setShader(null);p.setColor(0x66ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);
            for(int j=0;j<20;j++)c.drawCircle(95+j*6,205-j*4,50+j*5,p);
            samples[i]=b;
        }
        draw();h.showStyledSheet(dialog,root);dialog.getWindow().setLayout(-1,(int)(h.getResources().getDisplayMetrics().heightPixels*.89f));
    }
    void group(int id,String title,String... names){
        h.gap(rows,12);h.add(rows,h.label(title));
        int cols=names.length==9?3:2;
        LinearLayout row=null;
        for(int i=0;i<names.length;i++){
            if(i%cols==0){row=h.horizontal();h.add(rows,row);}
            int n=i;TextView v=h.text(names[i],13,h.fg);v.setGravity(Gravity.CENTER);
            v.setBackground(h.shape(choices[id]==i?h.blend(h.panel,h.accent,.28f):h.panel,14));
            v.setSelected(choices[id]==i);v.setOnClickListener(x->{choices[id]=n;draw();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,h.dp(46),1);lp.setMargins(h.dp(2),h.dp(2),h.dp(2),h.dp(2));row.addView(v,lp);
        }
    }
    void draw(){
        rows.removeAllViews();preview.removeAllViews();
        group(0,"ПЛЕЕР","От края до края","Классический");
        group(1,"МАТЕРИАЛ","Стекло","Матовый");
        group(2,"СМЕНА ОБЛОЖКИ",transitions);group(3,"ФОРМА ЦУНАМИ",forms);h.gap(rows,12);
        CoverCarousel art=h.carousel();art.fullBleed=choices[0]==0;art.tileFraction=art.fullBleed?1f:.79f;
        art.corner=art.fullBleed?0:h.dp(15);art.mirrorOpacity=0;art.shadow=false;
        int side=h.dp(142);preview.addView(art,new FrameLayout.LayoutParams(side,side,Gravity.START|Gravity.CENTER_VERTICAL));
        WaveOrb orb=new WaveOrb(h,h.accent,h.motion);orb.form=choices[3];orb.glass=choices[1]==0;orb.glowEnabled=false;
        preview.addView(orb,new FrameLayout.LayoutParams(side,side,Gravity.END|Gravity.CENTER_VERTICAL));
        art.present(page,samples[page%2],1,0,0);
        Runnable test=()->{if(art.getParent()!=preview)return;page++;art.present(page,samples[page%2],1,effects[choices[2]],h.designInt("artTransitionMs",540));};
        art.setOnClickListener(v->test.run());orb.setOnClickListener(v->test.run());art.postDelayed(test,150);
    }
}
