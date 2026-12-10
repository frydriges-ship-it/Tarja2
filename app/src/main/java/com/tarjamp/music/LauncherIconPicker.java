package com.tarjamp.music;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

/** Launcher appearance only. No playback or interface settings are touched. */
final class LauncherIconPicker {
    private static final String[] BG={"#202126","#18141e","#1a2832","#182a25","#35212b","#111113","#e9e7e2","#d7c6ad"};
    private static final String[] FG={"#ffffff","#ffbc36","#ff465c","#b7a3ff","#61d8ff","#82e1b5","#f3a5cc","#15171b"};
    private static final String[] BG_NAMES={"Графит","Слива","Ночной синий","Хвойный","Бордовый","Чёрный","Светлый","Песочный"};
    private static final String[] FG_NAMES={"Белый","Янтарь","Красный","Лаванда","Голубой","Мятный","Розовый","Графит"};
    private static final int COUNT=64;
    static int dp(Activity a,int v){return Math.round(v*a.getResources().getDisplayMetrics().density);}
    static ComponentName alias(Activity a,int i){return new ComponentName(a.getPackageName(),"com.tarjamp.music.MuseIcon"+i);}
    static int current(Activity a){
        PackageManager pm=a.getPackageManager();
        for(int i=0;i<COUNT;i++){int s=pm.getComponentEnabledSetting(alias(a,i));if(s==PackageManager.COMPONENT_ENABLED_STATE_ENABLED||(i==0&&s==PackageManager.COMPONENT_ENABLED_STATE_DEFAULT))return i;}
        return 0;
    }
    static void apply(Activity a,int chosen){
        PackageManager pm=a.getPackageManager();
        if(Build.VERSION.SDK_INT>=33){
            List<PackageManager.ComponentEnabledSetting> changes=new ArrayList<>();
            for(int i=0;i<COUNT;i++)changes.add(new PackageManager.ComponentEnabledSetting(alias(a,i),i==chosen?PackageManager.COMPONENT_ENABLED_STATE_ENABLED:PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP));
            pm.setComponentEnabledSettings(changes);
        }else{
            pm.setComponentEnabledSetting(alias(a,chosen),PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
            for(int i=0;i<COUNT;i++)if(i!=chosen)pm.setComponentEnabledSetting(alias(a,i),PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
        }
    }
    static void show(Activity a){new LauncherIconPicker(a).open();}
    final Activity a; final LinearLayout body; final ImageView preview;final TextView summary;final int[] selected;final TextView[][] swatches=new TextView[2][8];
    LauncherIconPicker(Activity activity){
        a=activity;selected=new int[]{current(a)/8,current(a)%8};
        body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(a,18),dp(a,8),dp(a,18),dp(a,12));
        preview=new ImageView(a);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setContentDescription("Предпросмотр иконки TM");
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(a,144),dp(a,144));lp.gravity=Gravity.CENTER_HORIZONTAL;body.addView(preview,lp);
        summary=new TextView(a);summary.setGravity(Gravity.CENTER);summary.setPadding(0,dp(a,8),0,dp(a,8));body.addView(summary);
        palette("Цвет фона",BG,BG_NAMES,0);palette("Цвет логотипа",FG,FG_NAMES,1);refresh();
    }
    void palette(String title,String[] colors,String[] labels,int which){
        TextView heading=new TextView(a);heading.setText(title);heading.setTextSize(15);heading.setPadding(0,dp(a,12),0,dp(a,6));body.addView(heading);
        for(int row=0;row<2;row++){
            LinearLayout strip=new LinearLayout(a);strip.setOrientation(LinearLayout.HORIZONTAL);body.addView(strip);
            for(int col=0;col<4;col++){final int index=row*4+col;TextView v=new TextView(a);swatches[which][index]=v;v.setTextSize(19);v.setGravity(Gravity.CENTER);v.setContentDescription(labels[index]);v.setOnClickListener(x->{selected[which]=index;refresh();});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(a,44),1);lp.setMargins(dp(a,3),dp(a,3),dp(a,3),dp(a,3));strip.addView(v,lp);}
        }
    }
    void refresh(){
        int i=selected[0]*8+selected[1];preview.setImageResource(a.getResources().getIdentifier("tm_preview_"+i,"drawable",a.getPackageName()));summary.setText(BG_NAMES[selected[0]]+" / "+FG_NAMES[selected[1]]);
        for(int which=0;which<2;which++)for(int k=0;k<8;k++){TextView v=swatches[which][k];if(v==null)continue;int c=Color.parseColor((which==0?BG:FG)[k]);GradientDrawable shape=new GradientDrawable();shape.setColor(c);shape.setCornerRadius(dp(a,5));shape.setStroke(dp(a,selected[which]==k?3:1),selected[which]==k?0xff849dff:0xff666666);v.setBackground(shape);v.setText(selected[which]==k?"✓":"");v.setTextColor(Color.luminance(c)>.45?Color.BLACK:Color.WHITE);v.setSelected(selected[which]==k);}
    }
    void open(){
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(false);scroll.addView(body);
        new AlertDialog.Builder(a).setTitle("Иконка TARJA MUSE").setView(scroll).setNegativeButton("Отмена",null).setNeutralButton("По умолчанию",(d,w)->{try{apply(a,0);Toast.makeText(a,"Иконка изменена",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(a,"Не удалось изменить иконку: "+e.getMessage(),Toast.LENGTH_LONG).show();}}).setPositiveButton("Применить",(d,w)->{try{apply(a,selected[0]*8+selected[1]);Toast.makeText(a,"Иконка изменена",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(a,"Не удалось изменить иконку: "+e.getMessage(),Toast.LENGTH_LONG).show();}}).show();
    }
}
