package com.tarjamp.music;
import android.app.Dialog;
import android.app.AlertDialog;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
/** Same geometry model as the RecyclerView. All changes remain draft until Apply. */
final class LibraryViewEditor {
 final MainActivity h;final Dialog dialog;final LinearLayout root,controls,presets;final Preview preview;final TextView modeLabel;
 LibraryGeometry draft;boolean applying;
 LibraryViewEditor(MainActivity host){
  h=host;draft=LibraryAppearance.read(h);dialog=new Dialog(h);root=h.vertical();root.setPadding(h.dp(16),h.dp(10),h.dp(16),h.dp(12));root.setBackground(h.skin.sheet());
  View handle=new View(h);handle.setBackground(h.shape(h.muted,3));LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(h.dp(32),h.dp(4));hp.gravity=Gravity.CENTER;root.addView(handle,hp);h.gap(root,10);
  LinearLayout header=h.horizontal();h.weighted(header,h.text("Вид: "+h.libraryTitle(),21,h.fg));header.addView(h.glyph("close",h.muted,22,()->dialog.dismiss()),new LinearLayout.LayoutParams(h.dp(44),h.dp(44)));h.add(root,header);
  modeLabel=h.text("",12,h.muted);h.add(root,modeLabel);h.gap(root,8);
  preview=new Preview();root.addView(preview,new LinearLayout.LayoutParams(-1,h.dp(140)));h.gap(root,8);
  ScrollView scroll=new ScrollView(h);scroll.setFillViewport(false);LinearLayout content=h.vertical();scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  presets=h.vertical();h.add(content,presets);controls=h.vertical();h.add(content,controls);rebuild();
  LinearLayout bottom=h.horizontal();h.weighted(bottom,h.button("Применить здесь",()->apply(false)));h.gap(bottom,8);h.weighted(bottom,h.button("Вся категория",()->new AlertDialog.Builder(h).setTitle("Применить ко всей категории?").setMessage("Индивидуальные виды папок и разделов этой категории будут заменены. Сортировка и музыка не изменятся.").setNegativeButton("Отмена",null).setPositiveButton("Применить",(d,k)->apply(true)).show()));h.add(root,bottom);
  TextView reset=h.text("Сбросить индивидуальный вид",13,h.accent);reset.setGravity(Gravity.CENTER);reset.setPadding(0,h.dp(10),0,0);reset.setOnClickListener(v->{LibraryAppearance.reset(h,false);dialog.dismiss();h.build();});h.add(root,reset);
 }
 void show(){dialog.setContentView(root);Window w=dialog.getWindow();if(w!=null)w.setWindowAnimations(h.motionFor("sheetMotion")?R.style.TarjaSheetMotion:0);dialog.show();w=dialog.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setGravity(Gravity.BOTTOM);w.setLayout(-1,(int)(h.getResources().getDisplayMetrics().heightPixels*.83f));}}
 void apply(boolean category){if(applying)return;applying=true;LibraryAppearance.save(h,draft,category);dialog.dismiss();h.build();}
 void select(int mode){draft=new LibraryGeometry(mode,h.skin.rowArt,100,h.skin.rowGap,3,0,h.skin.listMetadata?2:1,h.listRadius);rebuild();}
 void update(){modeLabel.setText(LibraryGeometry.NAMES[draft.mode]+(draft.grid()?" · "+draft.count()+" столбцов":" · "+(draft.cover()?draft.artSize(true)+" dp":"без обложек")));preview.invalidate();}
 void rebuild(){presets.removeAllViews();controls.removeAllViews();h.add(presets,h.label("ГОТОВЫЕ ВИДЫ"));for(int start=0;start<9;start+=3){LinearLayout row=h.horizontal();for(int k=start;k<start+3;k++){final int mode=k;TextView v=h.text(LibraryGeometry.NAMES[k],13,k==draft.mode?h.accent:h.fg);v.setGravity(Gravity.CENTER);v.setMaxLines(2);GradientDrawable plate=h.shape(k==draft.mode?h.blend(h.panel,h.accent,.18f):h.bg,10);if(k==draft.mode)plate.setStroke(h.dp(1),h.accent);v.setBackground(plate);v.setOnClickListener(x->select(mode));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,h.dp(44),1);lp.setMargins(h.dp(2),h.dp(2),h.dp(2),h.dp(2));row.addView(v,lp);}h.add(presets,row);}
  h.gap(controls,12);h.add(controls,h.label("СВОБОДНЫЙ ВИД"));h.add(controls,h.text("Масштаб можно менять и двумя пальцами в самой медиатеке.",12,h.muted));LinearLayout modes=h.horizontal();for(int mode:new int[]{9,10}){TextView b=h.button(LibraryGeometry.NAMES[mode],()->{draft=draft.free().preset(mode);rebuild();});b.setBackground(h.shape(draft.mode==mode?h.blend(h.panel,h.accent,.23f):h.bg,12));h.weighted(modes,b);}h.add(controls,modes);
  if(!draft.custom()){h.add(controls,h.text("Выбери свободный список или сетку, чтобы настроить размеры вручную.",13,h.muted));update();return;}
  if(draft.grid()){slider("Столбцы",4,1,8,"");slider("Пропорции карточек",5,0,2,"");}
  else slider("Размер обложки",1,0,180," dp");
  slider("Размер текста",2,70,150,"%");slider("Интервал",3,0,24," dp");slider("Скругление",7,0,40," dp");slider("Информация",6,0,2,"");update();
 }
 String formatted(int key,int v,String unit){if(key==5)return new String[]{"Квадрат","Широкая","Вертикальная"}[v];if(key==6)return new String[]{draft.grid()?"Только обложка":"Только название","Название + артист","Все данные"}[v];if(key==1&&v==0)return "Без обложек";return v+unit;}
 void slider(String label,int key,int min,int max,String unit){LinearLayout row=h.horizontal();h.weighted(row,h.text(label,14,h.fg));TextView value=h.text(formatted(key,draft.values()[key],unit),13,h.accent);row.addView(value);h.add(controls,row);MuseSettingSlider bar=new MuseSettingSlider(h,h.accent,h.blend(h.panel,h.muted,.25f),h.fg);bar.setMax(max-min);bar.setProgress(draft.values()[key]-min);bar.setContentDescription(label);controls.addView(bar,new LinearLayout.LayoutParams(-1,h.dp(40)));bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int n,boolean user){if(user){draft=draft.edit(key,n+min);value.setText(formatted(key,draft.values()[key],unit));update();}}});}
 final class Preview extends View{
  final Paint p=new Paint(3);Preview(){super(h);setContentDescription("Предпросмотр размеров списка");}
  void rect(Canvas c,float x,float y,float w,float ht,float radius,int color){p.setColor(color);if(w>0&&ht>0)c.drawRoundRect(x,y,x+w,y+ht,radius,radius,p);}
  protected void onDraw(Canvas c){float w=getWidth(),ht=getHeight(),pad=h.dp(10)*.65f;rect(c,0,0,w,ht,h.dp(12),h.bg);c.save();c.clipRect(pad,pad,w-pad,ht-pad);float gap=h.dp(draft.custom()?draft.gap:h.skin.rowGap)*.48f,round=h.dp(draft.radius)*.5f;int labelColor=h.blend(h.bg,h.fg,.7f);if(draft.grid()){int count=draft.count();int labels=draft.custom()?draft.labels:1;float width=Math.max(1,(w-2*pad-gap*(count-1))/count),height=width/draft.aspect(),row=height+(labels>0?h.dp(15):0)+gap;for(int y=0;y<4;y++)for(int x=0;x<count;x++){float l=pad+x*(width+gap),t=pad+y*row;if(t>ht)continue;rect(c,l,t,width,height,Math.min(round,width*.3f),h.blend(h.panel,h.accent,.30f));if(labels>0)rect(c,l,t+height+3,width*.78f,Math.max(2,3*draft.text/100f),2,labelColor);}}
   else{float side=draft.cover()?h.dp(draft.artSize(true))*.54f:0,line=h.dp(4)*draft.text/100f;float rh=Math.max(side,h.dp(draft.labels==0?22:36)*.65f)+gap*2;for(int i=0;i<8;i++){float y=pad+i*rh;if(y>ht)break;float x=pad+side+(side>0?h.dp(9):0);if(side>0)rect(c,pad,y+gap,side,side,Math.min(round,side*.4f),h.blend(h.panel,h.accent,.30f));rect(c,x,y+rh*.27f,Math.max(0,(w-pad-x)*.85f),line,2,labelColor);if(draft.labels>0)rect(c,x,y+rh*.52f,Math.max(0,(w-pad-x)*.56f),line*.75f,2,h.muted);if(draft.labels==2)rect(c,x,y+rh*.72f,Math.max(0,(w-pad-x)*.32f),line*.6f,2,h.muted);}}c.restore();}
 }
}
