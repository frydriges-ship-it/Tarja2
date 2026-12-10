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
    private static final String[] MODES={"Спектр","Зеркальный спектр","Кольцо","Осциллограф","Частотный ландшафт","Жидкий свет","Тоннель"};
    final MainActivity host;
    final SharedPreferences preferences;
    final ByteBuffer buffer=ByteBuffer.allocateDirect(SIZE).order(ByteOrder.nativeOrder());
    final float[] levels=new float[COUNT],peaks=new float[COUNT],history=new float[COUNT*48];
    final float[] xs=new float[COUNT],ys=new float[COUNT];
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path=new Path();final MuseShader shader=new MuseShader();MusePreset preset=MusePreset.defaults();long startedAt=android.os.SystemClock.uptimeMillis();
    int mode, fps, sensitivity, colorMode, historyRow=0;
    boolean available=false, running=false;
    MuseVisualizer(MainActivity a){
        super(a);host=a;preferences=a.getSharedPreferences("visualizer",0);
        mode=clamp(preferences.getInt("mode",0),0,MODES.length-1);preset=MusePreset.parse(preferences.getString("milkStatic",""));
        fps=preferences.getInt("fps",30)==60?60:30;sensitivity=clamp(preferences.getInt("gain",100),30,200);
        colorMode=clamp(preferences.getInt("color",0),0,2);
        setContentDescription("Визуализация аудиосигнала BASS");
        setLayerType(View.LAYER_TYPE_HARDWARE,null);
        for(int i=0;i<COUNT;i++){double angle=i*Math.PI*2/COUNT-Math.PI/2;xs[i]=(float)Math.cos(angle);ys[i]=(float)Math.sin(angle);}
    }
    static int clamp(int x,int a,int b){return Math.max(a,Math.min(b,x));}
    static float limit(float x){return Float.isFinite(x)?Math.max(0,Math.min(1,x)):0;}
    void select(int next){mode=clamp(next,0,MODES.length-1);Arrays.fill(levels,0);Arrays.fill(peaks,0);Arrays.fill(history,0);preferences.edit().putInt("mode",mode).apply();invalidate();}
    void start(){running=true;invalidate();}
    void stop(){running=false;}
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
    int tint(int i){if(colorMode==1)return 0xffe6edf7;if(colorMode==2){float p=i/(float)COUNT;return SkinUi.mix(0xff9d82ff,0xff51d9ef,p);}return host.accent;}
    void read(){
        BassEngine e=host.service==null?null:host.service.bassEngine;
        available=e!=null&&e.visualData(buffer,mode!=3);
        if(mode==3){if(!available)for(int i=0;i<SIZE;i+=4)buffer.putFloat(i,0);return;}
        for(int i=0;i<COUNT;i++){
            int low=Math.max(1,(int)Math.pow(FFT-1,i/(double)COUNT));
            int high=Math.max(low+1,Math.min(FFT,(int)Math.pow(FFT-1,(i+1d)/COUNT)));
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
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float w=getWidth(),h=getHeight();c.drawColor(0xff080a10);read();paint.setStyle(Paint.Style.FILL);paint.setStrokeWidth(1);
        paint.setColor(0xff202532);for(int i=1;i<5;i++)c.drawLine(w*.055f,h*i/5,w*.945f,h*i/5,paint);
        switch(mode){case 5:case 6:shader.draw(c,w,h,(android.os.SystemClock.uptimeMillis()-startedAt)/1000f,levels[5],levels[22],levels[45],preset,mode==6);break;case 1:bars(c,w,h,true);break;case 2:ring(c,w,h);break;case 3:scope(c,w,h);break;case 4:landscape(c,w,h);break;default:bars(c,w,h,false);}
        if(!available){paint.setColor(0xffbec6d5);paint.setTextSize(13*getResources().getDisplayMetrics().scaledDensity);paint.setTextAlign(Paint.Align.CENTER);c.drawText("Запусти воспроизведение через BASS",w/2,h*.95f,paint);paint.setTextAlign(Paint.Align.LEFT);}
        if(running&&isShown()&&getWindowVisibility()==VISIBLE)postInvalidateDelayed(1000/fps);
    }
    static void open(MainActivity a){
        Dialog d=new Dialog(a,android.R.style.Theme_Material_NoActionBar);LinearLayout root=new LinearLayout(a);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff101116);
        MuseVisualizer view=new MuseVisualizer(a);
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);TextView title=new TextView(a);title.setText("MUSE  /  ВИЗУАЛИЗАЦИЯ");title.setTextSize(15);title.setTextColor(Color.WHITE);title.setPadding(a.dp(12),0,0,0);head.addView(title,new LinearLayout.LayoutParams(0,a.dp(48),1));
        Button close=new Button(a);close.setText("Закрыть");close.setOnClickListener(v->d.dismiss());head.addView(close);root.addView(head);
        TextView track=new TextView(a);track.setTextColor(0xffb5c1d5);track.setPadding(a.dp(12),0,a.dp(12),0);track.setSingleLine(true);track.setEllipsize(android.text.TextUtils.TruncateAt.END);Track t=a.service==null?null:a.service.current();track.setText(t==null?"BASS • Ожидание аудиосигнала":t.artist+" — "+t.title);root.addView(track);
        root.addView(view,new LinearLayout.LayoutParams(-1,0,1));
        Spinner modes=new Spinner(a);ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,MODES);modes.setAdapter(adapter);modes.setSelection(view.mode);modes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(pos!=view.mode)view.select(pos);}public void onNothingSelected(AdapterView<?> p){}});root.addView(modes,new LinearLayout.LayoutParams(-1,a.dp(48)));
        LinearLayout bar=new LinearLayout(a);Button colors=new Button(a);colors.setText("Палитра");colors.setOnClickListener(v->{view.colorMode=(view.colorMode+1)%3;view.preferences.edit().putInt("color",view.colorMode).apply();view.invalidate();});bar.addView(colors,new LinearLayout.LayoutParams(0,a.dp(48),1));
        Button frames=new Button(a);frames.setText(view.fps+" FPS");frames.setOnClickListener(v->{view.fps=view.fps==30?60:30;view.preferences.edit().putInt("fps",view.fps).apply();frames.setText(view.fps+" FPS");view.invalidate();});bar.addView(frames,new LinearLayout.LayoutParams(0,a.dp(48),1));
        Button play=new Button(a);play.setText("Play / Pause");play.setOnClickListener(v->{if(a.service!=null)a.service.toggle();});bar.addView(play,new LinearLayout.LayoutParams(0,a.dp(48),1));root.addView(bar);
        Button importPreset=new Button(a);importPreset.setText("Импорт цветов и геометрии .milk");importPreset.setOnClickListener(x->{a.pendingMilkView=view;android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);intent.setType("*/*");intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);try{a.startActivityForResult(intent,74);}catch(Exception e){a.pendingMilkView=null;Toast.makeText(a,"Файловый менеджер недоступен",0).show();}});root.addView(importPreset);TextView gain=new TextView(a);gain.setTextColor(Color.WHITE);gain.setText("Чувствительность: "+view.sensitivity+"%");gain.setPadding(a.dp(12),0,0,0);root.addView(gain);SeekBar slider=new MuseSettingSlider(a,a.accent,0xff353640,Color.WHITE);slider.setMax(170);slider.setProgress(view.sensitivity-30);slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){view.preferences.edit().putInt("gain",view.sensitivity).apply();}public void onProgressChanged(SeekBar s,int n,boolean user){view.sensitivity=n+30;gain.setText("Чувствительность: "+view.sensitivity+"%");}});root.addView(slider);
        d.setContentView(root);d.setOnDismissListener(x->view.stop());d.show();if(d.getWindow()!=null){d.getWindow().setLayout(-1,-1);d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}view.start();
    }
}
