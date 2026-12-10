package com.tarjamp.music;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.nio.*;
import java.util.Arrays;

/** Actual post-mixer signal visualization. Drawing is demand-driven and stops when the dialog is hidden. */
final class MuseVisualizer extends View {
    private static final int COUNT=64, FFT=1024, SIZE=FFT*4;
    private static final String[] MODES={"Спектр","Зеркальный спектр","Кольцо","Осциллограф","Частотный ландшафт","Жидкий свет","Тоннель","Стереоскоп","Ленты спектра"};
    final MainActivity host;
    final SharedPreferences preferences;
    final ByteBuffer buffer=ByteBuffer.allocateDirect(SIZE).order(ByteOrder.nativeOrder());
    final float[] levels=new float[COUNT],peaks=new float[COUNT],history=new float[COUNT*48];
    final float[] xs=new float[COUNT],ys=new float[COUNT];final int[] bandLow=new int[COUNT],bandHigh=new int[COUNT];
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path=new Path();final MuseShader shader=new MuseShader();MusePreset preset=MusePreset.defaults();long startedAt=android.os.SystemClock.uptimeMillis();
    int mode, fps, sensitivity, colorMode, historyRow=0;
    boolean available=false, running=false;
    MuseVisualizer(MainActivity a){
        super(a);host=a;preferences=a.getSharedPreferences("visualizer",0);
        mode=clamp(preferences.getInt("mode",0),0,MODES.length-1);preset=MusePreset.parse(preferences.getString("milkStatic",""));
        fps=validFps(preferences.getInt("fps",30));sensitivity=clamp(preferences.getInt("gain",100),30,200);
        colorMode=clamp(preferences.getInt("color",0),0,2);
        setContentDescription("Визуализация аудиосигнала BASS");
        setLayerType(View.LAYER_TYPE_HARDWARE,null);
        for(int i=0;i<COUNT;i++){double angle=i*Math.PI*2/COUNT-Math.PI/2;xs[i]=(float)Math.cos(angle);ys[i]=(float)Math.sin(angle);bandLow[i]=Math.max(1,(int)Math.pow(FFT-1,i/(double)COUNT));bandHigh[i]=Math.max(bandLow[i]+1,Math.min(FFT,(int)Math.pow(FFT-1,(i+1d)/COUNT)));}
    }
    static int validFps(int n){return n==24||n==30||n==45||n==60?n:30;}
    static int clamp(int x,int a,int b){return Math.max(a,Math.min(b,x));}
    static float limit(float x){return Float.isFinite(x)?Math.max(0,Math.min(1,x)):0;}
    void select(int next){mode=clamp(next,0,MODES.length-1);Arrays.fill(levels,0);Arrays.fill(peaks,0);Arrays.fill(history,0);preferences.edit().putInt("mode",mode).apply();invalidate();}
    void start(){running=true;invalidate();}
    void stop(){running=false;}
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
    int tint(int i){if(colorMode==1)return 0xffe6edf7;if(colorMode==2){float p=i/(float)COUNT;return SkinUi.mix(0xff9d82ff,0xff51d9ef,p);}return host.accent;}
    void read(){
        BassEngine e=host.service==null?null:host.service.bassEngine;
        boolean pcm=mode==3||mode==7;available=e!=null&&e.visualData(buffer,!pcm);
        if(pcm){if(!available)for(int i=0;i<SIZE;i+=4)buffer.putFloat(i,0);return;}
        for(int i=0;i<COUNT;i++){
            int low=bandLow[i],high=bandHigh[i];
            float value=0;
            if(available)for(int k=low;k<high;k++){float v=buffer.getFloat(k*4);if(Float.isFinite(v))value=Math.max(value,v);}
            float target=limit((float)Math.sqrt(Math.max(0,value))*3.4f*sensitivity/100f);
            levels[i]+=(target-levels[i])*(target>levels[i]?.72f:.23f);
            peaks[i]=Math.max(levels[i],peaks[i]-.018f);
        }
        if(mode==4){historyRow=(historyRow+1)%48;System.arraycopy(levels,0,history,historyRow*COUNT,COUNT);}
    }
    void bars(Canvas c,float w,float h,boolean mirror){
        float pad=w*.055f,step=(w-2*pad)/COUNT,base=mirror?h*.5f:h*.87f,max=h*(mirror?.37f:.72f);
        for(int i=0;i<COUNT;i++){float x=pad+step*i,amp=levels[i]*max,r=Math.min(step*.27f,4f);paint.setColor(tint(i));paint.setAlpha(220);
            c.drawRoundRect(x,base-amp,x+step*.67f,base+(mirror?amp:0),r,r,paint);
            if(!mirror){paint.setAlpha(180);float y=base-peaks[i]*max;c.drawRoundRect(x,y-2,x+step*.67f,y+2,r,r,paint);}
        }
    }
    void ring(Canvas c,float w,float h){
        float x=w*.5f,y=h*.5f,r=Math.min(w,h)*.22f,extent=Math.min(w,h)*.22f;
        paint.setStrokeWidth(Math.max(2,r*.018f));paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(tint(0));paint.setAlpha(55);paint.setStyle(Paint.Style.STROKE);c.drawCircle(x,y,r-8,paint);paint.setStyle(Paint.Style.FILL);
        for(int i=0;i<COUNT;i++){paint.setColor(tint(i));paint.setAlpha(230);float a=r+extent*levels[i];c.drawLine(x+r*xs[i],y+r*ys[i],x+a*xs[i],y+a*ys[i],paint);}
        paint.setColor(tint(0));paint.setAlpha(35);c.drawCircle(x,y,r*.54f*(1+levels[3]*.28f),paint);
    }
    void scope(Canvas c,float w,float h){
        paint.setColor(tint(25));paint.setAlpha(230);paint.setStrokeWidth(3);paint.setStyle(Paint.Style.STROKE);path.reset();
        for(int i=0;i<512;i++){float l=buffer.getFloat(i*8),r=buffer.getFloat(i*8+4);float v=(l+r)*.5f;if(!Float.isFinite(v))v=0;float x=w*.05f+w*.9f*i/511f,y=h*.5f-Math.max(-1,Math.min(1,v*sensitivity/100f))*h*.37f;if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
        c.drawPath(path,paint);paint.setStyle(Paint.Style.FILL);
    }
    void landscape(Canvas c,float w,float h){
        float pad=w*.08f;paint.setStrokeWidth(2);paint.setStyle(Paint.Style.STROKE);
        for(int row=0;row<48;row+=2){int idx=(historyRow+1+row)%48;float p=row/47f,depth=.35f+.65f*p,span=(w-2*pad)*depth;float y=h*.14f+h*.73f*p;
            path.reset();for(int i=0;i<COUNT;i++){float x=(w-span)/2+span*i/(COUNT-1),v=y-history[idx*COUNT+i]*h*.22f*depth;if(i==0)path.moveTo(x,v);else path.lineTo(x,v);}
            paint.setColor(tint(row));paint.setAlpha(20+(int)(p*210));c.drawPath(path,paint);}
        paint.setStyle(Paint.Style.FILL);
    }
    void stereo(Canvas c,float w,float h){
        float r=Math.min(w,h)*.42f,midX=w*.5f,midY=h*.5f;paint.setColor(tint(25));paint.setAlpha(45);paint.setStrokeWidth(1);c.drawLine(midX-r,midY,midX+r,midY,paint);c.drawLine(midX,midY-r,midX,midY+r,paint);paint.setStyle(Paint.Style.STROKE);c.drawCircle(midX,midY,r,paint);path.reset();
        for(int i=0;i<512;i++){float l=buffer.getFloat(i*8),rr=buffer.getFloat(i*8+4);if(!Float.isFinite(l))l=0;if(!Float.isFinite(rr))rr=0;float g=sensitivity/100f;float x=midX+r*Math.max(-1,Math.min(1,(l-rr)*.7071f*g)),y=midY-r*Math.max(-1,Math.min(1,(l+rr)*.7071f*g));if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
        paint.setAlpha(210);paint.setStrokeWidth(2.4f);c.drawPath(path,paint);paint.setStyle(Paint.Style.FILL);paint.setAlpha(255);
    }
    void ribbons(Canvas c,float w,float h){
        float pad=w*.045f,span=w-2*pad;paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(Math.max(1,w/500f));
        for(int row=0;row<8;row++){float base=h*(.18f+row*.085f);path.reset();for(int i=0;i<COUNT;i++){float x=pad+span*i/(COUNT-1),value=levels[Math.min(COUNT-1,(i+row*2)%COUNT)],y=base-value*h*.13f*(.65f+row*.06f);if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}paint.setColor(tint(row*8));paint.setAlpha(65+row*23);c.drawPath(path,paint);}
        paint.setStyle(Paint.Style.FILL);paint.setAlpha(255);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float w=getWidth(),h=getHeight();c.drawColor(0xff080a10);read();paint.setStyle(Paint.Style.FILL);paint.setStrokeWidth(1);
        paint.setColor(0xff202532);for(int i=1;i<5;i++)c.drawLine(w*.055f,h*i/5,w*.945f,h*i/5,paint);
        switch(mode){case 7:stereo(c,w,h);break;case 8:ribbons(c,w,h);break;case 5:case 6:shader.draw(c,w,h,(android.os.SystemClock.uptimeMillis()-startedAt)/1000f,levels[5],levels[22],levels[45],preset,mode==6);break;case 1:bars(c,w,h,true);break;case 2:ring(c,w,h);break;case 3:scope(c,w,h);break;case 4:landscape(c,w,h);break;default:bars(c,w,h,false);}
        if(!available){paint.setColor(0xffbec6d5);paint.setTextSize(13*getResources().getDisplayMetrics().scaledDensity);paint.setTextAlign(Paint.Align.CENTER);c.drawText("Запусти воспроизведение через BASS",w/2,h*.95f,paint);paint.setTextAlign(Paint.Align.LEFT);}
        if(running&&isShown()&&getWindowVisibility()==VISIBLE)postInvalidateDelayed(Math.max(16,1000/fps));
    }
    android.content.SharedPreferences profiles(){return host.getSharedPreferences("visualizer-profiles",0);}
    void saveProfile(String name){
        try{org.json.JSONObject j=new org.json.JSONObject();j.put("mode",mode);j.put("fps",fps);j.put("gain",sensitivity);j.put("color",colorMode);j.put("milkStatic",preferences.getString("milkStatic",""));profiles().edit().putString(name,j.toString()).apply();}catch(Exception ignored){}
    }
    void loadProfile(String name){
        try{org.json.JSONObject j=new org.json.JSONObject(profiles().getString(name,"{}"));fps=validFps(j.optInt("fps",30));sensitivity=clamp(j.optInt("gain",100),30,200);colorMode=clamp(j.optInt("color",0),0,2);String raw=j.optString("milkStatic","");preset=MusePreset.parse(raw);preferences.edit().putInt("fps",fps).putInt("gain",sensitivity).putInt("color",colorMode).putString("milkStatic",raw).apply();select(j.optInt("mode",0));}catch(Exception ignored){}
    }
    void profileMenu(Runnable update){
        java.util.ArrayList<String> names=new java.util.ArrayList<>(profiles().getAll().keySet());java.util.Collections.sort(names,String.CASE_INSENSITIVE_ORDER);
        java.util.ArrayList<String> options=new java.util.ArrayList<>();options.add("Сохранить текущий профиль");options.addAll(names);new android.app.AlertDialog.Builder(host).setTitle("Профили визуализации").setItems(options.toArray(new String[0]),(d,n)->{
            if(n==0){EditText input=new EditText(host);input.setSingleLine(true);input.setHint("Название профиля");new android.app.AlertDialog.Builder(host).setTitle("Сохранить профиль").setView(input).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(x,y)->{String name=input.getText().toString().trim();if(!name.isEmpty()&&name.length()<=80)saveProfile(name);}).show();}
            else{String name=names.get(n-1);new android.app.AlertDialog.Builder(host).setTitle(name).setItems(new String[]{"Применить","Удалить"},(x,y)->{if(y==0){loadProfile(name);update.run();}else new android.app.AlertDialog.Builder(host).setTitle("Удалить профиль?").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(f,k)->profiles().edit().remove(name).apply()).show();}).show();}
        }).show();
    }
    static void open(MainActivity a){
        Dialog d=new Dialog(a,android.R.style.Theme_Material_NoActionBar);LinearLayout root=a.vertical();root.setBackgroundColor(a.bg);root.setPadding(a.dp(12),a.dp(8),a.dp(12),a.dp(12));MuseVisualizer view=new MuseVisualizer(a);
        LinearLayout head=a.horizontal();head.setGravity(Gravity.CENTER_VERTICAL);a.weighted(head,a.text("Визуализация",22,a.fg));head.addView(a.glyph("close",a.muted,23,()->d.dismiss()),new LinearLayout.LayoutParams(a.dp(44),a.dp(44)));a.add(root,head);
        TextView track=a.text("",12,a.muted);track.setSingleLine(true);track.setEllipsize(android.text.TextUtils.TruncateAt.END);a.add(root,track);
        root.addView(view,new LinearLayout.LayoutParams(-1,0,1));LinearLayout controls=a.vertical();a.add(root,controls);
        LinearLayout top=a.horizontal();top.setGravity(Gravity.CENTER_VERTICAL);TextView mode=a.button(MODES[view.mode],()->new android.app.AlertDialog.Builder(a).setTitle("Режим визуализации").setSingleChoiceItems(MODES,view.mode,(x,i)->{view.select(i);x.dismiss();}).show());a.weighted(top,mode);a.gap(top,6);
        TextView frames=a.button(view.fps+" FPS",()->{int n=view.fps==24?30:view.fps==30?45:view.fps==45?60:24;view.fps=n;view.preferences.edit().putInt("fps",n).apply();});top.addView(frames,new LinearLayout.LayoutParams(a.dp(84),a.dp(44)));a.add(controls,top);a.gap(controls,6);
        LinearLayout bar=a.horizontal();TextView colors=a.button("Палитра",()->{view.colorMode=(view.colorMode+1)%3;view.preferences.edit().putInt("color",view.colorMode).apply();view.invalidate();});a.weighted(bar,colors);a.gap(bar,6);TextView play=a.button("Play / Pause",()->{if(a.service!=null)a.service.toggle();});a.weighted(bar,play);a.add(controls,bar);
        TextView gain=a.text("Чувствительность: "+view.sensitivity+"%",13,a.muted);a.add(controls,gain);SeekBar slider=new MuseSettingSlider(a,a.accent,a.panel,a.fg);slider.setMax(170);slider.setProgress(view.sensitivity-30);slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){view.preferences.edit().putInt("gain",view.sensitivity).apply();}public void onProgressChanged(SeekBar s,int n,boolean user){if(user)view.sensitivity=n+30;gain.setText("Чувствительность: "+view.sensitivity+"%");}});controls.addView(slider,new LinearLayout.LayoutParams(-1,a.dp(38)));
        Runnable update=()->{mode.setText(MODES[view.mode]);frames.setText(view.fps+" FPS");slider.setProgress(view.sensitivity-30);gain.setText("Чувствительность: "+view.sensitivity+"%");};
        LinearLayout files=a.horizontal();a.weighted(files,a.button("Профили",()->view.profileMenu(update)));a.gap(files,6);a.weighted(files,a.button("Импорт .milk",()->{a.pendingMilkView=view;android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);intent.setType("*/*");intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);try{a.startActivityForResult(intent,74);}catch(Exception e){a.pendingMilkView=null;Toast.makeText(a,"Файловый менеджер недоступен",0).show();}}));a.add(controls,files);
        view.setOnClickListener(x->{boolean show=controls.getVisibility()!=View.VISIBLE;controls.setVisibility(show?View.VISIBLE:View.GONE);head.setVisibility(show?View.VISIBLE:View.GONE);track.setVisibility(show?View.VISIBLE:View.GONE);});
        final Runnable refresh=new Runnable(){public void run(){if(!d.isShowing())return;Track t=a.service==null?null:a.service.current();String label=t==null?"BASS · Ожидание сигнала":t.artist+" — "+t.title;if(!android.text.TextUtils.equals(track.getText(),label))track.setText(label);if(!android.text.TextUtils.equals(mode.getText(),MODES[view.mode]))mode.setText(MODES[view.mode]);String f=view.fps+" FPS";if(!android.text.TextUtils.equals(frames.getText(),f))frames.setText(f);view.postDelayed(this,250);}};
        d.setContentView(root);d.setOnDismissListener(x->{view.stop();view.removeCallbacks(refresh);if(a.pendingMilkView==view)a.pendingMilkView=null;});d.show();if(d.getWindow()!=null){d.getWindow().setLayout(-1,-1);d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}view.start();view.post(refresh);
    }
}
