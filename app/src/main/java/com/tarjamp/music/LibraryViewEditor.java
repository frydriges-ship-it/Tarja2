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
 final int[] style=new int[LibraryStyle.KEYS.length];
 LibraryGeometry draft;boolean applying;int heightScale,dirArt,dirColumns;boolean folders;boolean heightEdited;
 LibraryViewEditor(MainActivity host){
  h=host;folders=h.filter.equals("Папки");dirArt=LibraryAppearance.folderSize(h,false);dirColumns=LibraryAppearance.folderSize(h,true);heightScale=LibraryStyle.height(h);for(int i=0;i<style.length;i++)style[i]=LibraryStyle.get(h,i);draft=LibraryAppearance.read(h);dialog=new Dialog(h);root=h.vertical();root.setPadding(h.dp(16),h.dp(10),h.dp(16),h.dp(12));root.setBackground(h.skin.sheet());
  View handle=new View(h);handle.setBackground(h.shape(h.muted,3));LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(h.dp(32),h.dp(4));hp.gravity=Gravity.CENTER;root.addView(handle,hp);h.gap(root,10);
  LinearLayout header=h.horizontal();h.weighted(header,h.text("Вид: "+h.libraryTitle(),21,h.fg));header.addView(h.glyph("close",h.muted,22,()->dialog.dismiss()),new LinearLayout.LayoutParams(h.dp(44),h.dp(44)));h.add(root,header);
  modeLabel=h.text("",12,h.muted);h.add(root,modeLabel);h.gap(root,8);
  preview=new Preview();root.addView(preview,new LinearLayout.LayoutParams(-1,h.dp(140)));h.gap(root,8);
  ScrollView scroll=new ScrollView(h);scroll.setFillViewport(false);LinearLayout content=h.vertical();scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  presets=h.vertical();h.add(content,presets);controls=h.vertical();h.add(content,controls);rebuild();
  LinearLayout bottom=h.horizontal();h.weighted(bottom,h.button("Применить здесь",()->apply(false)));h.gap(bottom,8);h.weighted(bottom,h.button("Вся категория",()->new MuseDialogs.Builder(h).setTitle("Применить ко всей категории?").setMessage("Индивидуальные виды папок и разделов этой категории будут заменены. Сортировка и музыка не изменятся.").setNegativeButton("Отмена",null).setPositiveButton("Применить",(d,k)->apply(true)).show()));h.add(root,bottom);
  TextView reset=h.text("Сбросить индивидуальный вид",13,h.accent);reset.setGravity(Gravity.CENTER);reset.setPadding(0,h.dp(10),0,0);reset.setOnClickListener(v->{h.rememberLibraryPosition();LibraryStyle.setHeight(h,LibraryStyle.headerKind(h),-1,false);LibraryStyle.store(h,null,false);if(folders)LibraryAppearance.folders(h,-1,-1,false);LibraryAppearance.reset(h,false);dialog.dismiss();h.build();});h.add(root,reset);
 }
 void show(){dialog.setContentView(root);Window w=dialog.getWindow();if(w!=null)w.setWindowAnimations(h.motionFor("sheetMotion")?R.style.TarjaSheetMotion:0);dialog.show();w=dialog.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setGravity(Gravity.BOTTOM);w.setLayout(-1,(int)(h.getResources().getDisplayMetrics().heightPixels*.83f));}}
 void apply(boolean category){if(applying)return;applying=true;h.rememberLibraryPosition();if(heightEdited)LibraryStyle.setHeight(h,LibraryStyle.headerKind(h),heightScale,category);LibraryStyle.store(h,style,category);if(folders)LibraryAppearance.folders(h,dirArt,dirColumns,category);LibraryAppearance.save(h,draft.free(),category);dialog.dismiss();h.build();}
 void select(int mode){draft=new LibraryGeometry(mode,h.skin.rowArt,100,h.skin.rowGap,3,0,h.skin.listMetadata?2:1,h.listRadius);rebuild();}
 void update(){modeLabel.setText(LibraryGeometry.NAMES[draft.mode]+(draft.grid()?" · "+draft.count()+" столбцов":" · "+(draft.cover()?draft.artSize(true)+" dp":"без обложек")));preview.invalidate();}
 void options(String label,int key,String... names){
  h.gap(controls,10);h.add(controls,h.label(label));
  LinearLayout row=h.horizontal();
  for(int n=0;n<names.length;n++){
   int choice=n;TextView v=h.text(names[n],13,h.fg);v.setGravity(Gravity.CENTER);
   v.setSelected(style[key]==n);v.setBackground(h.shape(style[key]==n?h.blend(h.panel,h.accent,.24f):h.bg,14));
   v.setOnClickListener(x->{style[key]=choice;
    for(int j=0;j<row.getChildCount();j++){
     View cell=row.getChildAt(j);cell.setSelected(j==choice);
     cell.setBackground(h.shape(j==choice?h.blend(h.panel,h.accent,.24f):h.bg,14));
    }
    preview.invalidate();
   });
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,h.dp(46),1);lp.setMargins(h.dp(2),0,h.dp(2),0);row.addView(v,lp);
  }
  h.add(controls,row);
 }
 void rebuild(){
  presets.removeAllViews();controls.removeAllViews();
  String[] names={"Плотный","Список","Крупный","Галерея","Портреты","Мозаика"};
  int[][] specs={{9,34,90,4,2,0,1,7},{9,56,100,7,2,0,2,12},{9,84,108,8,2,0,2,18},
   {10,60,100,9,2,0,1,16},{10,60,95,8,3,0,1,40},{10,60,90,3,4,0,0,6}};
  for(int start=0;start<6;start+=3){
   LinearLayout row=h.horizontal();
   for(int n=start;n<start+3;n++){
    int choice=n;TextView b=h.text(names[n],14,h.fg);b.setGravity(Gravity.CENTER);
    boolean match=java.util.Arrays.equals(draft.free().values(),specs[n])&&(n!=4||style[2]==1);
    b.setBackground(h.shape(match?h.blend(h.panel,h.accent,.25f):h.bg,12));
    b.setOnClickListener(v->{draft=LibraryGeometry.from(specs[choice]);style[2]=choice==4?1:0;style[1]=choice==4?1:0;style[0]=choice==2?1:0;rebuild();});
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,h.dp(44),1);lp.setMargins(h.dp(2),h.dp(2),h.dp(2),h.dp(2));row.addView(b,lp);
   }
   h.add(presets,row);
  }
  if(LibraryStyle.headerKind(h)!=null)h.audioValueSlider(controls,"Высота шапки",50,135,heightScale,n->n+"%",n->{heightScale=n;heightEdited=true;});
  options("ОФОРМЛЕНИЕ",0,"Чистый","Карточки","Контур");
  if(h.artistProfileRoute()&&h.artistAlbumFilter==null)options("ПРОФИЛЬ АРТИСТА",3,"Портрет","Панорама","Мини");
  if(h.filter.equals("Папки")&&!h.rootFolders())options("ВНУТРИ ПАПКИ",3,"Обложка","Панорама","Мини");
  if(draft.grid())options("ПОДПИСИ",1,"Слева","По центру");
  options("ФОРМА ОБЛОЖКИ",2,"По радиусу","Круг");
  options("ПЕРЕХОД",4,"Зум и затухание","Сдвиг","Шторка");
  options("СКОРОСТЬ",5,"Плавно","Обычно","Быстро");
  h.gap(controls,14);h.add(controls,h.label("РАЗМЕРЫ И ДЕТАЛИ"));
  draft=draft.free();
  if(folders){
   if(draft.grid())h.audioValueSlider(controls,"Папки · столбцы",1,8,dirColumns,n->""+n,n->{dirColumns=n;preview.invalidate();});
   else h.audioValueSlider(controls,"Размер папок",0,180,dirArt,n->n==0?"Без обложек":Math.max(24,n)+" dp",n->{dirArt=n;preview.invalidate();});
  }
  if(draft.grid()){slider(folders?"Треки · столбцы":"Столбцы",4,1,8,"");slider("Пропорции карточек",5,0,2,"");}
  else slider(folders?"Размер треков":"Размер обложки",1,0,180," dp");
  slider("Размер текста",2,70,150,"%");slider("Интервал",3,0,24," dp");slider("Скругление",7,0,40," dp");slider("Информация",6,0,2,"");update();
 }
 String formatted(int key,int v,String unit){if(key==5)return new String[]{"Квадрат","Широкая","Вертикальная"}[v];if(key==6)return new String[]{draft.grid()?"Только обложка":"Только название","Название + артист","Все данные"}[v];if(key==1&&v==0)return "Без обложек";return v+unit;}
 void slider(String label,int key,int min,int max,String unit){LinearLayout row=h.horizontal();h.weighted(row,h.text(label,14,h.fg));TextView value=h.text(formatted(key,draft.values()[key],unit),13,h.accent);row.addView(value);h.add(controls,row);MuseSettingSlider bar=new MuseSettingSlider(h,h.accent,h.blend(h.panel,h.muted,.25f),h.fg);bar.setMax(max-min);bar.setProgress(draft.values()[key]-min);bar.setContentDescription(label);controls.addView(bar,new LinearLayout.LayoutParams(-1,h.dp(40)));bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int n,boolean user){if(user){draft=draft.edit(key,n+min);value.setText(formatted(key,draft.values()[key],unit));update();}}});}
 final class Preview extends View{
  final Paint p=new Paint(3);Preview(){super(h);setContentDescription("Предпросмотр размеров списка");}
  void rect(Canvas c,float x,float y,float w,float ht,float radius,int color){p.setColor(color);if(w>0&&ht>0)c.drawRoundRect(x,y,x+w,y+ht,radius,radius,p);}
  protected void onDraw(Canvas c){float w=getWidth(),ht=getHeight(),pad=h.dp(10)*.65f;rect(c,0,0,w,ht,h.dp(12),h.bg);c.save();c.clipRect(pad,pad,w-pad,ht-pad);float gap=h.dp(draft.custom()?draft.gap:h.skin.rowGap)*.48f,round=h.dp(draft.radius)*.5f;int labelColor=h.blend(h.bg,h.fg,.7f);if(draft.grid()){float rowTop=pad;for(int y=0;y<4;y++){int count=folders&&y==0?dirColumns:draft.count();int labels=draft.custom()?draft.labels:1;float width=Math.max(1,(w-2*pad-gap*(count-1))/count),height=width/draft.aspect(),row=height+(labels>0?h.dp(15):0)+gap;if(folders)height=Math.min(height,ht*.31f);row=height+(labels>0?h.dp(15):0)+gap;for(int x=0;x<count;x++){float l=pad+x*(width+gap),t=rowTop;if(t>ht)continue;rect(c,l,t,width,height,style[2]==1?Math.min(width,height)/2:Math.min(round,width*.5f),h.blend(h.panel,h.accent,.30f));if(labels>0)rect(c,l+(style[1]==1?width*.11f:0),t+height+3,width*.78f,Math.max(2,3*draft.text/100f),2,labelColor);}rowTop+=row;}}
   else{float y=pad;for(int i=0;i<8;i++){float side=folders&&i==0?h.dp(dirArt)*.54f:draft.cover()?h.dp(draft.artSize(true))*.54f:0,line=h.dp(4)*draft.text/100f;float rh=Math.max(side,h.dp(draft.labels==0?22:36)*.65f)+gap*2;if(y>ht)break;float x=pad+side+(side>0?h.dp(9):0);if(style[0]!=0)rect(c,pad,y,w-2*pad,rh-2,round,h.panel);if(side>0)rect(c,pad,y+gap,side,side,style[2]==1?side/2:Math.min(round,side*.5f),h.blend(h.panel,h.accent,.30f));rect(c,x,y+rh*.27f,Math.max(0,(w-pad-x)*.85f),line,2,labelColor);if(draft.labels>0)rect(c,x,y+rh*.52f,Math.max(0,(w-pad-x)*.56f),line*.75f,2,h.muted);if(draft.labels==2)rect(c,x,y+rh*.72f,Math.max(0,(w-pad-x)*.32f),line*.6f,2,h.muted);y+=rh;}}c.restore();}
 }
}
