package com.tarjamp.music;

import android.app.Dialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;

/** Independent choices. Dismissing the preview leaves the active theme untouched. */
final class AppearanceStudio {
    static final String[] transitions={"Стекло","Сдвиг","Растворение","Сразу","Куб","Переворот","Веер","Изгиб","Зум","Параллакс","Диафрагма","Стопка"};
    static final String[] scenes={"Исходная","Прилив","Сияние"};
    static final String[] forms={"Цунами","Орбита","Лепестки","Мягкий квадрат"};
    static final int[] effects={8,2,1,0,4,5,6,7,3,9,10,11};
    final MainActivity h;
    final Dialog dialog;
    final LinearLayout rows;
    final FrameLayout preview;
    final int[] choices;
    final Bitmap[] samples=new Bitmap[2];
    int page;
    final java.util.ArrayList<TextView[]> groups=new java.util.ArrayList<>();
    void updateChoices(){
        for(int id=0;id<groups.size();id++){
            TextView[] buttons=groups.get(id);
            for(int i=0;i<buttons.length;i++){
                TextView v=buttons[i];boolean active=choices[id]==i;
                android.graphics.drawable.GradientDrawable plate=h.shape(active?h.accent:h.panel,14);
                v.setBackground(plate);v.setTextColor(active?h.readable(h.accent):h.muted);
                v.setSelected(active);
            }
        }
    }
    AppearanceStudio(MainActivity h){
        this.h=h;dialog=new Dialog(h);
        choices=new int[]{h.fullBleed()?0:1,h.liquid()?0:1,Math.max(0,Math.min(AppearanceStudio.effects.length-1,h.designInt("artTransition",0))),Math.max(0,Math.min(3,h.designInt("orbForm",0))),Math.max(0,Math.min(2,h.designInt("waveScene",0)))};
        LinearLayout root=h.vertical();root.setBackground(h.skin.sheet());root.setPadding(h.dp(16),h.dp(12),h.dp(16),h.dp(12));
        h.add(root,h.text("Оформление",22,h.fg));h.gap(root,10);
        preview=new FrameLayout(h);root.addView(preview,-1,h.dp(146));
        ScrollView scroll=new ScrollView(h);rows=h.vertical();scroll.addView(rows);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout actions=h.horizontal();h.weighted(actions,h.button("Отмена",dialog::dismiss));h.gap(actions,8);
        h.weighted(actions,h.button("Применить",()->{
            if(DeThemeModel.family(h.deProfiles.active())<2||choices[0]==0)h.deProfiles.select((choices[0]==0?0:2)+(DeProfiles.light(h.deProfiles.active())?1:0));h.rememberDesign(null);h.prefs.edit().putBoolean("darkLiquidGlass",choices[1]==0&&!DeProfiles.light(h.deProfiles.active()))
                .putInt("artTransition",choices[2]).putInt("orbForm",choices[3]).putInt("waveScene",choices[4]).apply();
            h.parkedPlayer=null;h.parkedFolders.clear();h.loadDesign();dialog.dismiss();h.build();
        }));h.add(root,actions);
        for(int i=0;i<2;i++){
            Bitmap b=Bitmap.createBitmap(320,320,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(3);
            p.setShader(new LinearGradient(0,0,320,300,i==0?0xff152955:0xff6a1744,i==0?0xff22c4ae:0xffffae56,Shader.TileMode.CLAMP));c.drawPaint(p);
            p.setShader(null);p.setColor(0x66ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);
            for(int j=0;j<20;j++)c.drawCircle(95+j*6,205-j*4,50+j*5,p);
            samples[i]=b;
        }
        Bitmap current=h.cachedArtwork(h.service==null?null:h.service.current()),next=h.cachedArtwork(h.neighbor(1));
        if(current!=null)samples[0]=current;if(next!=null)samples[1]=next;
        draw();h.showStyledSheet(dialog,root);dialog.getWindow().setLayout(-1,(int)(h.getResources().getDisplayMetrics().heightPixels*.89f));
    }
    void group(int id,String title,String... names){
        h.gap(rows,12);h.add(rows,h.label(title));
        int cols=names.length>=9||names.length==3?3:2;
        TextView[] buttons=new TextView[names.length];groups.add(buttons);LinearLayout row=null;
        for(int i=0;i<names.length;i++){
            if(i%cols==0){row=h.horizontal();h.add(rows,row);}
            int n=i;TextView v=h.text(names[i],13,h.fg);v.setGravity(Gravity.CENTER);
            v.setBackground(h.shape(choices[id]==i?h.blend(h.panel,h.accent,.28f):h.panel,14));
            buttons[i]=v;v.setOnClickListener(x->{choices[id]=n;draw();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,h.dp(46),1);lp.setMargins(h.dp(2),h.dp(2),h.dp(2),h.dp(2));row.addView(v,lp);
        }
    }
    void draw(){
        preview.removeAllViews();if(groups.isEmpty()){
        group(0,"ПЛЕЕР","От края до края","Классический");
        group(1,"МАТЕРИАЛ","Стекло","Матовый");
        group(2,"СМЕНА ОБЛОЖКИ",transitions);group(3,"ФОРМА КНОПКИ",forms);group(4,"ЭКРАН ЦУНАМИ",scenes);h.gap(rows,12);
        }
        updateChoices();
        if(h.motion){NativeMotion.cancelView(preview);preview.setAlpha(.65f);NativeMotion.transform(preview,0,0,1,1,240,null);}
        CoverCarousel art=h.carousel();art.fullBleed=choices[0]==0;art.tileFraction=art.fullBleed?1f:h.designInt("playingArtSize",86)/100f;
        art.corner=art.fullBleed?0:h.dp(h.radius)*.36f;art.externalReflection=true;art.shadow=false;
        int side=Math.min(h.dp(142),(h.getResources().getDisplayMetrics().widthPixels-h.dp(46))/2);int coverSide=Math.min(side,h.dp(118));
        View reflection=new View(h){
            @Override protected void onDraw(Canvas c){art.drawReflection(c,getHeight());}
        };
        art.reflectionLayer=reflection;
        preview.addView(reflection,new FrameLayout.LayoutParams(coverSide,-1,Gravity.START|Gravity.TOP));
        preview.addView(art,new FrameLayout.LayoutParams(coverSide,coverSide,Gravity.START|Gravity.TOP));
        WaveOrb orb=new WaveOrb(h,h.accent,h.motion);orb.form=choices[3];orb.glass=choices[1]==0;orb.glowEnabled=false;
        FrameLayout wave=new FrameLayout(h);
        preview.addView(wave,new FrameLayout.LayoutParams(side,side,Gravity.END|Gravity.CENTER_VERTICAL));
        if(choices[4]!=0){
            MixBackdrop water=new MixBackdrop(h,h.accent,h.bg);water.tsunami=true;water.waveScene=choices[4];
            water.setTsunamiEdge(side/2);water.animated=h.motion;water.bokeh=0;water.setPortrait(samples[page%2]);
            wave.addView(water,-1,-1);wave.setBackground(h.shape(h.panel,16));wave.setClipToOutline(true);
        }
        int diameter=choices[4]==0?side:side/2;
        wave.addView(orb,new FrameLayout.LayoutParams(diameter,diameter,Gravity.CENTER));
        art.present(page,samples[page%2],1,0,0);orb.setPortrait(samples[page%2]);orb.showArtist(true);
        Runnable test=()->{if(art.getParent()!=preview)return;page++;art.present(page,samples[page%2],1,effects[choices[2]],h.designInt("artTransitionMs",540));};
        art.setOnClickListener(v->test.run());orb.setOnClickListener(v->test.run());if(h.motion)art.postDelayed(test,280);
    }
}
