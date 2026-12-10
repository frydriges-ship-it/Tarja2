package com.tarjamp.music;

import android.app.Dialog;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.graphics.*;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** Shared widget renderer. Normalized coordinates keep each saved layout independent
 * of the launcher's cell count and display density. No playback timer in widgets. */
final class WidgetStudio {
 static final String[] NAMES={"Обложка","Название и артист","Предыдущий","Play / Pause","Следующий"};
 static final int[] BUTTON_IDS={R.id.studio_widget_prev,R.id.studio_widget_play,R.id.studio_widget_next};
 static final String[] ACTIONS={PlayerService.PREV,PlayerService.TOGGLE,PlayerService.NEXT};
 static final int[][] PALETTES={{0xff213630,0xff55756a,0xffc2e8d4},{0xff362536,0xff815870,0xfff0c4dd},{0xff1d283b,0xff516c90,0xffd0e0ff},{0xffe6dfd3,0xffb5c3a9,0xff375643}};
 static final class Part {float x,y,s=1;boolean visible=true,locked=false;Part(float x,float y,float s,boolean v){this.x=x;this.y=y;this.s=s;visible=v;}}
 static final class Config {
  final Part[] parts=new Part[5];int palette=0,opacity=100,radius=16;boolean vinyl=false,gradient=true,dynamic=true;
  Config(float w,float h){boolean tiny=w<100&&h<100,wide=w/h>2.2f;
   if(tiny){parts[0]=new Part(.5f,.5f,.7f,false);parts[1]=new Part(.5f,.2f,.6f,false);parts[2]=new Part(.2f,.5f,.6f,false);parts[3]=new Part(.5f,.5f,1.35f,true);parts[4]=new Part(.8f,.5f,.6f,false);}
   else if(wide){parts[0]=new Part(.12f,.5f,1,true);parts[1]=new Part(.43f,.32f,.92f,true);parts[2]=new Part(.71f,.77f,.8f,true);parts[3]=new Part(.83f,.77f,1,true);parts[4]=new Part(.95f,.77f,.8f,true);}
   else{parts[0]=new Part(.5f,.32f,1.10f,true);parts[1]=new Part(.5f,.68f,1,true);parts[2]=new Part(.22f,.88f,.78f,true);parts[3]=new Part(.5f,.88f,1,true);parts[4]=new Part(.78f,.88f,.78f,true);}
  }
  String encode(){try{JSONObject j=new JSONObject();j.put("palette",palette);j.put("opacity",opacity);j.put("radius",radius);j.put("vinyl",vinyl);j.put("gradient",gradient);j.put("dynamic",dynamic);JSONArray a=new JSONArray();for(Part p:parts){JSONArray n=new JSONArray();n.put((double)p.x);n.put((double)p.y);n.put((double)p.s);n.put(p.visible);n.put(p.locked);a.put(n);}j.put("parts",a);return j.toString();}catch(JSONException e){throw new IllegalStateException(e);}}
  static Config decode(String raw,float w,float h){Config c=new Config(w,h);if(raw==null)return c;try{JSONObject j=new JSONObject(raw);c.palette=Math.max(0,Math.min(3,j.optInt("palette",0)));c.opacity=Math.max(0,Math.min(100,j.optInt("opacity",100)));c.radius=Math.max(0,Math.min(36,j.optInt("radius",16)));c.vinyl=j.optBoolean("vinyl",false);c.gradient=j.optBoolean("gradient",true);c.dynamic=j.optBoolean("dynamic",true);JSONArray a=j.optJSONArray("parts");if(a!=null)for(int i=0;i<5;i++){JSONArray p=a.optJSONArray(i);if(p!=null)c.parts[i]=new Part(clamp((float)p.optDouble(0,.5),0,1),clamp((float)p.optDouble(1,.5),0,1),clamp((float)p.optDouble(2,1),.3f,2),p.optBoolean(3,true));if(p!=null)c.parts[i].locked=p.optBoolean(4,false);}}catch(JSONException ignored){}return c;}
 }
 static float clamp(float a,float lo,float hi){return Float.isNaN(a)?lo:Math.max(lo,Math.min(hi,a));}
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("widget-layouts",0);}
 static String key(int id){return "layout:"+id;}
 static boolean configured(Context c,int id){return prefs(c).contains(key(id));}
 static void remove(Context c,int id){prefs(c).edit().remove(key(id)).apply();}
 static ArrayList<SizeF> sizes(AppWidgetManager manager,int id,boolean square){
  Bundle b=manager.getAppWidgetOptions(id);ArrayList<SizeF> out=new ArrayList<>();
  if(Build.VERSION.SDK_INT>=31){ArrayList<SizeF> provided=b.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);if(provided!=null)for(SizeF s:provided){if(s!=null&&s.getWidth()>0&&s.getHeight()>0&&!out.contains(s))out.add(s);if(out.size()>=4)break;}}
  if(out.isEmpty()){int w=b.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,square?150:260),h=b.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,square?150:60);out.add(new SizeF(Math.max(40,w),Math.max(40,h)));}
  return out;
 }
 static RectF bounds(Config c,int i,float w,float h){Part p=c.parts[i];float shortSide=Math.min(w,h),bw,bh;boolean wide=w/h>2.2f;
  if(i==0){bw=bh=shortSide*(wide?.85f:.66f);}else if(i==1){bw=w*(wide?.44f:.84f);bh=Math.min(56,h*.36f);}else{bw=bh=Math.min(48,Math.max(20,shortSide*.50f));}
  bw=Math.min(w,bw*p.s);bh=Math.min(h,bh*p.s);float cx=clamp(p.x*w,bw/2,w-bw/2),cy=clamp(p.y*h,bh/2,h-bh/2);return new RectF(cx-bw/2,cy-bh/2,cx+bw/2,cy+bh/2);
 }
 static RectF touchBounds(Config c,int i,float w,float h){RectF b=bounds(c,i,w,h);float bw=Math.min(w,Math.max(40,b.width())),bh=Math.min(h,Math.max(40,b.height()));float x=clamp(b.centerX(),bw/2,w-bw/2),y=clamp(b.centerY(),bh/2,h-bh/2);return new RectF(x-bw/2,y-bh/2,x+bw/2,y+bh/2);}
 static int mix(int a,int b,float f){return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),(int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));}
 static int alpha(int c,int a){return (c&0xffffff)|(a<<24);}
 static int[] colors(Config c,Bitmap art){int[] colors=PALETTES[c.palette].clone();if(c.dynamic&&art!=null&&!art.isRecycled()){int ink=art.getPixel(art.getWidth()/2,art.getHeight()/2);colors[0]=mix(0xff14151a,ink,.25f);colors[1]=mix(0xff25272c,ink,.60f);colors[2]=mix(ink,Color.WHITE,.68f);}return colors;}
 static void draw(Canvas cv,float w,float h,Config c,Bitmap art,String title,String artist,boolean playing,int selection){
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);int[] colors=colors(c,art);int a=Math.round(c.opacity*2.55f);
  RectF area=new RectF(0,0,w,h);float radius=Math.min(c.radius,Math.min(w,h)/2);
  if(c.gradient)p.setShader(new LinearGradient(0,0,w,h,alpha(colors[1],a),alpha(colors[0],a),Shader.TileMode.CLAMP));else p.setColor(alpha(colors[0],a));
  cv.drawRoundRect(area,radius,radius,p);p.setShader(null);
  for(int i=0;i<5;i++){if(!c.parts[i].visible)continue;RectF b=bounds(c,i,w,h);float cx=b.centerX(),cy=b.centerY(),r=Math.min(b.width(),b.height())/2;
   if(i==0){int saved=cv.save();Path path=new Path();if(c.vinyl){p.setColor(0xff141518);cv.drawCircle(cx,cy,r,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);p.setColor(0xff46464c);for(int k=0;k<8;k++)cv.drawCircle(cx,cy,r*(.42f+k*.075f),p);p.setStyle(Paint.Style.FILL);float rr=r*.36f;path.addCircle(cx,cy,rr,Path.Direction.CW);b.set(cx-rr,cy-rr,cx+rr,cy+rr);}else path.addRoundRect(b,Math.min(8,r),Math.min(8,r),Path.Direction.CW);
    cv.clipPath(path);p.setColor(colors[1]);cv.drawRect(b,p);if(art!=null&&!art.isRecycled()){float z=Math.max(b.width()/art.getWidth(),b.height()/art.getHeight());RectF dst=new RectF(cx-art.getWidth()*z/2,cy-art.getHeight()*z/2,cx+art.getWidth()*z/2,cy+art.getHeight()*z/2);cv.drawBitmap(art,null,dst,p);}cv.restoreToCount(saved);if(c.vinyl){p.setColor(0xff17171a);cv.drawCircle(cx,cy,r*.065f,p);}
   }else if(i==1){int saved=cv.save();cv.clipRect(b);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextAlign(Paint.Align.CENTER);float fs=Math.min(22,b.height()*.48f);p.setTextSize(Math.max(9,fs));p.setColor(c.palette==3&&!c.dynamic?0xff26392c:Color.WHITE);cv.drawText(TextUtils.ellipsize(title,new android.text.TextPaint(p),b.width(),TextUtils.TruncateAt.END).toString(),cx,cy-1,p);p.setTypeface(Typeface.DEFAULT);p.setTextSize(Math.max(7,fs*.72f));p.setColor(colors[2]);cv.drawText(TextUtils.ellipsize(artist,new android.text.TextPaint(p),b.width(),TextUtils.TruncateAt.END).toString(),cx,cy+fs*.85f,p);cv.restoreToCount(saved);
   }else{boolean main=i==3;p.setColor(main?colors[2]:alpha(colors[2],36));cv.drawCircle(cx,cy,r,p);p.setColor(main?colors[0]:colors[2]);float g=r*.42f;if(main&&playing){cv.drawRoundRect(cx-g,cy-g,cx-g*.27f,cy+g,1,1,p);cv.drawRoundRect(cx+g*.27f,cy-g,cx+g,cy+g,1,1,p);}else{float sign=i==2?-1:1;Path icon=new Path();icon.moveTo(cx-g*.7f*sign,cy-g);icon.lineTo(cx+g*sign,cy);icon.lineTo(cx-g*.7f*sign,cy+g);icon.close();cv.drawPath(icon,p);if(!main){float x=cx+sign*g*1.14f;cv.drawRect(x-1,cy-g,x+1,cy+g,p);}}}
  }
  if(selection>=0&&c.parts[selection].visible){RectF b=bounds(c,selection,w,h);p.setColor(Color.WHITE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.2f);p.setPathEffect(new DashPathEffect(new float[]{4,3},0));cv.drawRoundRect(b,4,4,p);}
 }
 static RemoteViews remote(Context c,AppWidgetManager manager,int id,boolean square){ArrayList<SizeF> sizes=sizes(manager,id,square);SizeF first=sizes.get(0);Config cfg=Config.decode(prefs(c).getString(key(id),null),first.getWidth(),first.getHeight());Map<SizeF,RemoteViews> result=new LinkedHashMap<>();
  // Limit bitmap memory across responsive variants. The same renderer draws the editor.
  for(SizeF size:sizes){float w=clamp(size.getWidth(),40,900),h=clamp(size.getHeight(),40,900);float density=c.getResources().getDisplayMetrics().density,scale=Math.min(density,480/Math.max(w,h));Bitmap b=Bitmap.createBitmap(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),Bitmap.Config.ARGB_8888);Canvas cv=new Canvas(b);cv.scale(scale,scale);draw(cv,w,h,cfg,MuseWidget.art,MuseWidget.title,MuseWidget.artist,MuseWidget.playing,-1);
   RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.muse_widget_studio);v.setImageViewBitmap(R.id.studio_widget_image,b);v.setContentDescription(R.id.studio_widget_image,MuseWidget.title+" · "+MuseWidget.artist);PendingIntent open=PendingIntent.getActivity(c,203,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("notificationPage","player"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);v.setOnClickPendingIntent(R.id.studio_widget_image,open);
   for(int i=2;i<5;i++){int button=BUTTON_IDS[i-2];boolean on=cfg.parts[i].visible;v.setViewVisibility(button,on?View.VISIBLE:View.GONE);if(!on)continue;RectF rect=touchBounds(cfg,i,w,h);v.setViewLayoutWidth(button,rect.width(),TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutHeight(button,rect.height(),TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutMargin(button,RemoteViews.MARGIN_LEFT,rect.left,TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutMargin(button,RemoteViews.MARGIN_TOP,rect.top,TypedValue.COMPLEX_UNIT_DIP);v.setContentDescription(button,NAMES[i]);v.setOnClickPendingIntent(button,MuseWidget.control(c,ACTIONS[i-2],220+i));}
   result.put(size,v);
  }return result.size()==1?result.values().iterator().next():new RemoteViews(result);
 }
 static void open(MainActivity host){
  if(Build.VERSION.SDK_INT<31){Toast.makeText(host,"Свободная компоновка доступна с Android 12. Обычные виджеты сохранены.",Toast.LENGTH_LONG).show();return;}
  AppWidgetManager manager=AppWidgetManager.getInstance(host);ArrayList<Integer> ids=new ArrayList<>();ArrayList<Boolean> square=new ArrayList<>();for(int id:manager.getAppWidgetIds(new ComponentName(host,MuseWidget.Square.class))){ids.add(id);square.add(true);}for(int id:manager.getAppWidgetIds(new ComponentName(host,MuseWidget.Wide.class))){ids.add(id);square.add(false);}
  if(ids.isEmpty()){host.actionSheet("Muse Widget Studio","Сначала добавь виджет на рабочий стол",new String[]{"Добавить 2×2","Добавить 4×1"},new String[]{"album","player"},i->host.pinMuseWidget(i==0?MuseWidget.Square.class:MuseWidget.Wide.class));return;}
  String[] names=new String[ids.size()],icons=new String[ids.size()];for(int i=0;i<ids.size();i++){SizeF size=sizes(manager,ids.get(i),square.get(i)).get(0);names[i]="Виджет "+ids.get(i)+" · "+Math.round(size.getWidth())+" × "+Math.round(size.getHeight())+" dp";icons[i]="player";}
  host.actionSheet("Muse Widget Studio","Выбери установленный виджет",names,icons,i->new Editor(host,manager,ids.get(i),square.get(i)).show());
 }
 static final class Editor{
  final MainActivity host;final AppWidgetManager manager;final int id;final boolean square;final float w,h;Config config;int selected=0;boolean binding=false;Dialog dialog;Preview preview;TextView selectedLabel,warning;SeekBar sx,sy,ss;Switch visible,locked;
  Editor(MainActivity hst,AppWidgetManager m,int id,boolean square){host=hst;manager=m;this.id=id;this.square=square;SizeF s=sizes(m,id,square).get(0);w=clamp(s.getWidth(),40,900);h=clamp(s.getHeight(),40,900);config=Config.decode(prefs(host).getString(key(id),null),w,h);}
  void show(){dialog=new Dialog(host);LinearLayout root=host.vertical();root.setPadding(host.dp(14),host.dp(12),host.dp(14),host.dp(12));root.setBackgroundColor(host.bg);LinearLayout top=host.horizontal();host.weighted(top,host.text("Widget Studio",24,host.fg));top.addView(host.button("Закрыть",()->dialog.dismiss()));host.add(root,top);host.add(root,host.text(Math.round(w)+" × "+Math.round(h)+" dp · виджет "+id,12,host.muted));host.gap(root,8);preview=new Preview(host);root.addView(preview,new LinearLayout.LayoutParams(-1,host.dp(Math.max(110,Math.min(310,260*h/w)))));
   ScrollView sc=new ScrollView(host);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));LinearLayout controls=host.vertical();sc.addView(controls);host.add(controls,host.text("Выбери слой или перетащи его на холсте",12,host.muted));
   for(int i=0;i<5;i++){final int index=i;host.add(controls,host.button(NAMES[i],()->{selected=index;syncControls();}));}
   selectedLabel=host.text("",18,host.fg);host.add(controls,selectedLabel);visible=host.museSwitch();visible.setText("Показывать элемент");visible.setTextColor(host.fg);host.add(controls,visible);visible.setOnCheckedChangeListener((b,on)->{if(!binding){config.parts[selected].visible=on;refresh();}});
   locked=host.museSwitch();locked.setText("Зафиксировать положение слоя");locked.setTextColor(host.fg);host.add(controls,locked);locked.setOnCheckedChangeListener((b,on)->{if(!binding){config.parts[selected].locked=on;syncControls();}});
   sx=slider(controls,"Положение X",100,n->{config.parts[selected].x=n/100f;refresh();});sy=slider(controls,"Положение Y",100,n->{config.parts[selected].y=n/100f;refresh();});ss=slider(controls,"Масштаб 30–200%",170,n->{config.parts[selected].s=(n+30)/100f;refresh();});
   host.add(controls,host.text("Материал",18,host.fg));LinearLayout palette=host.horizontal();for(int i=0;i<4;i++){final int color=i;TextView sw=host.button(new String[]{"Analog","Chromatic","Reference","Editorial"}[i],()->{config.palette=color;config.dynamic=false;refresh();});sw.setTextSize(10);host.weighted(palette,sw);}host.add(controls,palette);
   Switch dynamic=host.museSwitch();dynamic.setText("Цвета из обложки");dynamic.setTextColor(host.fg);dynamic.setChecked(config.dynamic);dynamic.setOnCheckedChangeListener((b,on)->{config.dynamic=on;refresh();});host.add(controls,dynamic);
   Switch vinyl=host.museSwitch();vinyl.setText("Виниловая обложка");vinyl.setTextColor(host.fg);vinyl.setChecked(config.vinyl);vinyl.setOnCheckedChangeListener((b,on)->{config.vinyl=on;refresh();});host.add(controls,vinyl);
   Switch gradient=host.museSwitch();gradient.setText("Градиентный фон");gradient.setTextColor(host.fg);gradient.setChecked(config.gradient);gradient.setOnCheckedChangeListener((b,on)->{config.gradient=on;refresh();});host.add(controls,gradient);
   SeekBar opacity=slider(controls,"Непрозрачность фона",100,n->{config.opacity=n;refresh();});opacity.setProgress(config.opacity);SeekBar radius=slider(controls,"Скругление",36,n->{config.radius=n;refresh();});radius.setProgress(config.radius);
   warning=host.text("",12,host.muted);host.add(controls,warning);host.add(controls,host.button("Скопировать конфигурацию",()->{android.content.ClipboardManager cm=(android.content.ClipboardManager)host.getSystemService(Context.CLIPBOARD_SERVICE);if(cm!=null)cm.setPrimaryClip(ClipData.newPlainText("Widget Studio",config.encode()));}));
   host.add(controls,host.button("Импорт конфигурации из буфера",()->{try{android.content.ClipboardManager cm=(android.content.ClipboardManager)host.getSystemService(Context.CLIPBOARD_SERVICE);if(cm==null||!cm.hasPrimaryClip())throw new IllegalArgumentException();String raw=cm.getPrimaryClip().getItemAt(0).coerceToText(host).toString();if(raw.length()>65536||new JSONObject(raw).optJSONArray("parts")==null)throw new IllegalArgumentException();config=Config.decode(raw,w,h);selected=0;dialog.dismiss();show();}catch(Exception e){Toast.makeText(host,"Некорректная конфигурация виджета",0).show();}}));
   LinearLayout actions=host.horizontal();host.weighted(actions,host.button("Сброс",()->{config=new Config(w,h);dialog.dismiss();show();}));host.weighted(actions,host.button("Применить к виджету",()->{prefs(host).edit().putString(key(id),config.encode()).apply();MuseWidget.render(host,manager,id,square);dialog.dismiss();Toast.makeText(host,"Оформление сохранено",Toast.LENGTH_SHORT).show();}));host.add(root,actions);dialog.setContentView(root);dialog.show();Window window=dialog.getWindow();if(window!=null){window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(host.bg));window.setLayout(-1,-1);}syncControls();}
  interface Change{void set(int n);}
  SeekBar slider(LinearLayout root,String label,int max,Change change){host.add(root,host.text(label,12,host.muted));SeekBar bar=new MuseSettingSlider(host,host.accent,host.panel,host.fg);bar.setMax(max);bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int n,boolean user){if(user&&!binding)change.set(n);}});host.add(root,bar);return bar;}
  void syncControls(){if(sx==null)return;binding=true;Part p=config.parts[selected];selectedLabel.setText("Слой: "+NAMES[selected]);visible.setChecked(p.visible);locked.setChecked(p.locked);sx.setEnabled(!p.locked);sy.setEnabled(!p.locked);ss.setEnabled(!p.locked);sx.setProgress(Math.round(p.x*100));sy.setProgress(Math.round(p.y*100));ss.setProgress(Math.round(p.s*100)-30);binding=false;refresh();}
  void refresh(){if(preview!=null)preview.invalidate();if(warning==null)return;boolean overlap=false;for(int i=2;i<5;i++)for(int j=i+1;j<5;j++)if(config.parts[i].visible&&config.parts[j].visible&&RectF.intersects(touchBounds(config,i,w,h),touchBounds(config,j,w,h)))overlap=true;warning.setText(overlap?"Области нажатия кнопок пересекаются. Раздвинь или отключи лишние.":"Позиции ограничены границами холста.");}
  final class Preview extends View{float scale=1,ox,oy;Preview(Context c){super(c);setContentDescription("Предпросмотр виджета");}protected void onDraw(Canvas canvas){super.onDraw(canvas);scale=Math.min(getWidth()/w,getHeight()/h);if(scale<=0)return;ox=(getWidth()-w*scale)/2;oy=(getHeight()-h*scale)/2;canvas.drawColor(0xff34383e);int save=canvas.save();canvas.translate(ox,oy);canvas.scale(scale,scale);canvas.clipRect(0,0,w,h);Paint checker=new Paint();for(int x=0;x<w;x+=12)for(int y=0;y<h;y+=12){checker.setColor(((x+y)/12)%2==0?0xff42474e:0xff343940);canvas.drawRect(x,y,x+12,y+12,checker);}WidgetStudio.draw(canvas,w,h,config,MuseWidget.art,MuseWidget.title,MuseWidget.artist,MuseWidget.playing,selected);canvas.restoreToCount(save);}
   float dx,dy;boolean dragging;public boolean onTouchEvent(android.view.MotionEvent e){if(scale<=0)return false;float x=(e.getX()-ox)/scale,y=(e.getY()-oy)/scale;int action=e.getActionMasked();if(action==MotionEvent.ACTION_DOWN){for(int i=4;i>=0;i--)if(config.parts[i].visible&&bounds(config,i,w,h).contains(x,y)){selected=i;break;}Part p=config.parts[selected];dx=x-p.x*w;dy=y-p.y*h;dragging=!p.locked;getParent().requestDisallowInterceptTouchEvent(dragging);syncControls();return true;}if(action==MotionEvent.ACTION_MOVE&&dragging){Part p=config.parts[selected];p.x=clamp((x-dx)/w,0,1);p.y=clamp((y-dy)/h,0,1);syncControls();return true;}if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){dragging=false;getParent().requestDisallowInterceptTouchEvent(false);performClick();return true;}return true;}public boolean performClick(){super.performClick();return true;}
  }
 }
}
