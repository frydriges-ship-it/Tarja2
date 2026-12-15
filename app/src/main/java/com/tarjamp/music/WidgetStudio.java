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
 static final String[] NAMES={"Обложка","Название и артист","Предыдущий","Play / Pause","Следующий","Характеристики аудио","Время и прогресс","Следующая композиция","Свой текст","Избранное","Текст 2","Текст 3","Текст 4","Фигура 1","Фигура 2","Фигура 3"};
 static final int[] BUTTON_IDS={R.id.studio_widget_prev,R.id.studio_widget_play,R.id.studio_widget_next,R.id.studio_widget_favorite};
 static final String[] ACTIONS={PlayerService.PREV,PlayerService.TOGGLE,PlayerService.NEXT,PlayerService.FAVORITE};
 static final int[] ACTION_LAYERS={2,3,4,9};
 static final int[][] PALETTES={{0xff213630,0xff55756a,0xffc2e8d4},{0xff362536,0xff815870,0xfff0c4dd},{0xff1d283b,0xff516c90,0xffd0e0ff},{0xffe6dfd3,0xffb5c3a9,0xff375643}};
 static final class Part {float x,y,s=1,sx=1,sy=1;int color=0,font=0,align=1,shape=0,group=0,customColor=0xffFFFFFF,opacity=100;boolean customInk=false;String label="";boolean visible=true,locked=false;Part(float x,float y,float s,boolean v){this.x=x;this.y=y;this.s=s;visible=v;}}
 static final class Config {
  final Part[] parts=new Part[NAMES.length];final ArrayList<Integer> order=new ArrayList<>();int palette=0,opacity=100,radius=16,artDim=55;boolean vinyl=false,gradient=true,dynamic=true,artBackground=false,snap=false;String label="TSUNA",photoKey="",wallpaperKey="";
  Config(float w,float h){for(int i=0;i<parts.length;i++)order.add(i);boolean tiny=w<100&&h<100,wide=w/h>2.2f;
   if(tiny){parts[0]=new Part(.5f,.5f,.7f,false);parts[1]=new Part(.5f,.2f,.6f,false);parts[2]=new Part(.2f,.5f,.6f,false);parts[3]=new Part(.5f,.5f,1.35f,true);parts[4]=new Part(.8f,.5f,.6f,false);}
   else if(wide){parts[0]=new Part(.12f,.5f,1,true);parts[1]=new Part(.43f,.32f,.92f,true);parts[2]=new Part(.57f,.77f,.8f,w>=250);parts[3]=new Part(.75f,.77f,1,true);parts[4]=new Part(.93f,.77f,.8f,w>=250);}
   else{parts[0]=new Part(.5f,.32f,1.10f,true);parts[1]=new Part(.5f,.68f,1,true);parts[2]=new Part(.20f,.88f,.78f,w>=150);parts[3]=new Part(.5f,.88f,1,true);parts[4]=new Part(.80f,.88f,.78f,w>=150);}
   parts[5]=new Part(.5f,.07f,.8f,false);parts[6]=new Part(.5f,.78f,1,false);parts[7]=new Part(.5f,.95f,1,false);parts[8]=new Part(.5f,.10f,1,false);parts[9]=new Part(.9f,.12f,.8f,false);for(int i=10;i<parts.length;i++){parts[i]=new Part(.5f,.5f,1,false);parts[i].label=i<13?"Текст "+(i-8):"";if(i>=13)parts[i].opacity=45;}if(w>=200&&h>=300){parts[0]=new Part(.5f,.30f,1.35f,true);parts[1]=new Part(.5f,.58f,1.15f,true);parts[2]=new Part(.24f,.82f,1,true);parts[3]=new Part(.5f,.82f,1.25f,true);parts[4]=new Part(.76f,.82f,1,true);parts[5].visible=true;parts[6].visible=true;parts[6].y=.71f;parts[7].visible=true;parts[7].y=.94f;}
  }
  String encode(){try{JSONObject j=new JSONObject();j.put("palette",palette);j.put("opacity",opacity);j.put("radius",radius);j.put("vinyl",vinyl);j.put("gradient",gradient);j.put("dynamic",dynamic);j.put("artBackground",artBackground);j.put("artDim",artDim);j.put("snap",snap);j.put("label",label);j.put("photo",photoKey);j.put("wallpaper",wallpaperKey);j.put("order",new JSONArray(order));JSONArray a=new JSONArray();for(Part p:parts){JSONArray n=new JSONArray();n.put((double)p.x);n.put((double)p.y);n.put((double)p.s);n.put(p.visible);n.put(p.locked);n.put(p.color);n.put(p.font);n.put(p.align);n.put(p.shape);n.put((double)p.sx);n.put((double)p.sy);n.put(p.group);n.put(p.label);n.put(p.customInk);n.put(p.customColor);n.put(p.opacity);a.put(n);}j.put("parts",a);return j.toString();}catch(JSONException e){throw new IllegalStateException(e);}}
  static Config decode(String raw,float w,float h){Config c=new Config(w,h);if(raw==null)return c;try{JSONObject j=new JSONObject(raw);c.palette=Math.max(0,Math.min(3,j.optInt("palette",0)));c.opacity=Math.max(0,Math.min(100,j.optInt("opacity",100)));c.radius=Math.max(0,Math.min(36,j.optInt("radius",16)));c.vinyl=j.optBoolean("vinyl",false);c.gradient=j.optBoolean("gradient",true);c.dynamic=j.optBoolean("dynamic",true);c.artBackground=j.optBoolean("artBackground",false);c.artDim=Math.max(0,Math.min(100,j.optInt("artDim",55)));c.snap=j.optBoolean("snap",false);c.photoKey=WidgetPhotos.valid(j.optString("photo",""));c.wallpaperKey=WidgetPhotos.valid(j.optString("wallpaper",""));String label=j.optString("label","TSUNA");c.label=label.substring(0,Math.min(100,label.length()));JSONArray z=j.optJSONArray("order");if(z!=null){c.order.clear();for(int i=0;i<z.length();i++){int index=z.optInt(i,-1);if(index>=0&&index<c.parts.length&&!c.order.contains(index))c.order.add(index);}for(int i=0;i<c.parts.length;i++)if(!c.order.contains(i))c.order.add(i);}JSONArray a=j.optJSONArray("parts");if(a!=null)for(int i=0;i<c.parts.length;i++){JSONArray p=a.optJSONArray(i);if(p!=null)c.parts[i]=new Part(clamp((float)p.optDouble(0,.5),0,1),clamp((float)p.optDouble(1,.5),0,1),clamp((float)p.optDouble(2,1),.3f,2),p.optBoolean(3,true));if(p!=null){Part part=c.parts[i];part.locked=p.optBoolean(4,false);part.color=Math.max(0,Math.min(4,p.optInt(5,0)));part.font=Math.max(0,Math.min(3,p.optInt(6,0)));part.align=Math.max(0,Math.min(2,p.optInt(7,1)));part.shape=Math.max(0,Math.min(2,p.optInt(8,0)));part.sx=clamp((float)p.optDouble(9,1),.3f,2);part.sy=clamp((float)p.optDouble(10,1),.3f,2);part.group=Math.max(0,Math.min(3,p.optInt(11,0)));String layerLabel=p.optString(12,i>=10&&i<13?"Текст "+(i-8):"");part.label=layerLabel.substring(0,Math.min(100,layerLabel.length()));part.customInk=p.optBoolean(13,false);part.customColor=p.optInt(14,0xffFFFFFF)|0xff000000;part.opacity=Math.max(0,Math.min(100,p.optInt(15,i>=13?45:100)));}else if(i>=5)c.parts[i].visible=false;}}catch(JSONException ignored){}return c;}
 }
 static float clamp(float a,float lo,float hi){return Float.isNaN(a)?lo:Math.max(lo,Math.min(hi,a));}
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("widget-layouts",0);}
 static String key(int id){return "layout:"+id;}
 static boolean configured(Context c,int id){return prefs(c).contains(key(id));}
 static void remove(Context c,int id){prefs(c).edit().remove(key(id)).apply();}
 static ArrayList<SizeF> sizes(AppWidgetManager manager,int id,boolean square){
  if(id==-1)return new ArrayList<>(Arrays.asList(new SizeF(320,78),new SizeF(158,158),new SizeF(320,158),new SizeF(320,320),new SizeF(340,540),new SizeF(76,76)));
  Bundle b=manager.getAppWidgetOptions(id);ArrayList<SizeF> out=new ArrayList<>();
  if(Build.VERSION.SDK_INT>=31){ArrayList<SizeF> provided=b.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);if(provided!=null)for(SizeF s:provided){if(s!=null&&s.getWidth()>0&&s.getHeight()>0&&!out.contains(s))out.add(s);if(out.size()>=4)break;}}
  if(out.isEmpty()){int w=b.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,square?150:260),h=b.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,square?150:60);out.add(new SizeF(Math.max(40,w),Math.max(40,h)));}
  return out;
 }
 static RectF bounds(Config c,int i,float w,float h){Part p=c.parts[i];float shortSide=Math.min(w,h),bw,bh;boolean wide=w/h>2.2f;
  if(i==0){bw=bh=shortSide*(wide?.85f:.66f);}else if(i==1){bw=w*(wide?.44f:.84f);bh=Math.min(56,h*.36f);}else if(i>=13){bw=w*.45f;bh=h*.24f;}else if(i>=5&&i!=9){bw=w*.84f;bh=Math.min(i==6?36: i==7?44:24,h*.28f);}else{bw=bh=Math.min(48,Math.max(20,shortSide*.50f));}
  bw=Math.min(w,bw*p.s*p.sx);bh=Math.min(h,bh*p.s*p.sy);if(i==0){bw=bh=Math.min(bw,bh);}float cx=clamp(p.x*w,bw/2,w-bw/2),cy=clamp(p.y*h,bh/2,h-bh/2);return new RectF(cx-bw/2,cy-bh/2,cx+bw/2,cy+bh/2);
 }
 static RectF touchBounds(Config c,int i,float w,float h){RectF b=bounds(c,i,w,h);float bw=Math.min(w,Math.max(40,b.width())),bh=Math.min(h,Math.max(40,b.height()));float x=clamp(b.centerX(),bw/2,w-bw/2),y=clamp(b.centerY(),bh/2,h-bh/2);return new RectF(x-bw/2,y-bh/2,x+bw/2,y+bh/2);}
 static int mix(int a,int b,float f){return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),(int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));}
 static int alpha(int c,int a){return (c&0xffffff)|(a<<24);}
 static int[] colors(Config c,Bitmap art){int[] colors=PALETTES[c.palette].clone();if(c.dynamic&&art!=null&&!art.isRecycled()){int ink=art.getPixel(art.getWidth()/2,art.getHeight()/2);colors[0]=mix(0xff14151a,ink,.25f);colors[1]=mix(0xff25272c,ink,.60f);colors[2]=mix(ink,Color.WHITE,.68f);}return colors;}
 static int ink(Part part,int fallback){return part.customInk?part.customColor:part.color==1?Color.WHITE:part.color==2?0xff15191d:part.color==3?0xfff0c99a:part.color==4?0xffb7e5d0:fallback;}
 static Typeface face(Part p,boolean strong){return Typeface.create(p.font==1?"serif":p.font==2?"monospace":p.font==3?"sans-serif-light":strong?"sans-serif-medium":"sans-serif",Typeface.NORMAL);}
 static void line(Canvas cv,Paint p,Part part,RectF box,String text,float y,float fs,int color,boolean strong){p.setTypeface(face(part,strong));p.setTextSize(Math.max(6,fs));p.setColor(ink(part,color));p.setTextAlign(part.align==0?Paint.Align.LEFT:part.align==2?Paint.Align.RIGHT:Paint.Align.CENTER);float x=part.align==0?box.left:part.align==2?box.right:box.centerX();cv.drawText(TextUtils.ellipsize(text,new android.text.TextPaint(p),box.width(),TextUtils.TruncateAt.END).toString(),x,y,p);}
 static void draw(Canvas cv,float w,float h,Config c,Bitmap art,Bitmap photo,String title,String artist,boolean playing,int selection){
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);int[] colors=colors(c,art);int a=Math.round(c.opacity*2.55f);
  RectF area=new RectF(0,0,w,h);float radius=Math.min(c.radius,Math.min(w,h)/2);
  if(c.gradient)p.setShader(new LinearGradient(0,0,w,h,alpha(colors[1],a),alpha(colors[0],a),Shader.TileMode.CLAMP));else p.setColor(alpha(colors[0],a));
  cv.drawRoundRect(area,radius,radius,p);p.setShader(null);Bitmap background=photo!=null?photo:c.artBackground?art:null;if(background!=null&&!background.isRecycled()&&a>0){int saved=cv.save();Path clip=new Path();clip.addRoundRect(area,radius,radius,Path.Direction.CW);cv.clipPath(clip);float z=Math.max(w/background.getWidth(),h/background.getHeight());RectF dst=new RectF((w-background.getWidth()*z)/2,(h-background.getHeight()*z)/2,(w+background.getWidth()*z)/2,(h+background.getHeight()*z)/2);p.setAlpha(a);cv.drawBitmap(background,null,dst,p);p.setColor(alpha(colors[0],Math.round(a*c.artDim/100f)));cv.drawRect(area,p);cv.restoreToCount(saved);}p.setAlpha(255);
  for(int i:c.order){if(!c.parts[i].visible)continue;Part part=c.parts[i];RectF b=bounds(c,i,w,h);float cx=b.centerX(),cy=b.centerY(),r=Math.min(b.width(),b.height())/2;
   if(i==0){int saved=cv.save();Path path=new Path();if(c.vinyl){p.setColor(0xff141518);cv.drawCircle(cx,cy,r,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);p.setColor(0xff46464c);for(int k=0;k<8;k++)cv.drawCircle(cx,cy,r*(.42f+k*.075f),p);p.setStyle(Paint.Style.FILL);float rr=r*.36f;path.addCircle(cx,cy,rr,Path.Direction.CW);b.set(cx-rr,cy-rr,cx+rr,cy+rr);}else if(part.shape==2)path.addCircle(cx,cy,r,Path.Direction.CW);else path.addRoundRect(b,part.shape==1?0:Math.min(8,r),part.shape==1?0:Math.min(8,r),Path.Direction.CW);
    cv.clipPath(path);p.setColor(colors[1]);cv.drawRect(b,p);if(art!=null&&!art.isRecycled()){float z=Math.max(b.width()/art.getWidth(),b.height()/art.getHeight());RectF dst=new RectF(cx-art.getWidth()*z/2,cy-art.getHeight()*z/2,cx+art.getWidth()*z/2,cy+art.getHeight()*z/2);cv.drawBitmap(art,null,dst,p);}cv.restoreToCount(saved);if(c.vinyl){p.setColor(0xff17171a);cv.drawCircle(cx,cy,r*.065f,p);}
   }else if(i==1){int saved=cv.save();cv.clipRect(b);float fs=Math.min(32,b.height()*.48f);line(cv,p,part,b,title,cy-1,fs,c.palette==3&&!c.dynamic?0xff26392c:Color.WHITE,true);line(cv,p,part,b,artist,cy+fs*.85f,fs*.72f,colors[2],false);cv.restoreToCount(saved);
   }else if(i==9){p.setColor(ink(part,MuseWidget.favorite?0xfff0a3ae:colors[2]));float g=r*.62f;Path heart=new Path();heart.moveTo(cx,cy+g*.86f);heart.cubicTo(cx-g*1.6f,cy-g*.2f,cx-g*.75f,cy-g*1.5f,cx,cy-g*.45f);heart.cubicTo(cx+g*.75f,cy-g*1.5f,cx+g*1.6f,cy-g*.2f,cx,cy+g*.86f);heart.close();p.setStyle(MuseWidget.favorite?Paint.Style.FILL:Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,g*.12f));cv.drawPath(heart,p);p.setStyle(Paint.Style.FILL);
   }else if(i>=13){p.setColor(alpha(ink(part,colors[2]),Math.round(part.opacity*2.55f)));if(part.shape==2)cv.drawOval(b,p);else cv.drawRoundRect(b,part.shape==1?0:Math.min(12,r),part.shape==1?0:Math.min(12,r),p);}else if(i>=5){int saved=cv.save();cv.clipRect(b);float fs=Math.min(22,b.height()*.60f);if(i==5){line(cv,p,part,b,MuseWidget.quality.isEmpty()?"Формат не определён":MuseWidget.quality,cy+fs*.33f,fs,colors[2],false);}else if(i==6){float barY=b.top+b.height()*.32f;p.setColor(alpha(colors[2],60));cv.drawRoundRect(b.left,barY,b.right,barY+3,1.5f,1.5f,p);p.setColor(ink(part,colors[2]));float progress=MuseWidget.duration>0?clamp(MuseWidget.position/(float)MuseWidget.duration,0,1):0;cv.drawRoundRect(b.left,barY,b.left+b.width()*progress,barY+3,1.5f,1.5f,p);line(cv,p,part,b,MuseWidget.clock(MuseWidget.position)+" / "+MuseWidget.clock(MuseWidget.duration),b.bottom-2,Math.min(12,b.height()*.42f),colors[2],false);}else if(i==7){line(cv,p,part,b,"ДАЛЕЕ",b.top+Math.min(10,b.height()*.32f),Math.min(10,b.height()*.3f),colors[2],false);line(cv,p,part,b,MuseWidget.next.isEmpty()?"Конец очереди":MuseWidget.next,b.bottom-3,Math.min(16,b.height()*.46f),c.palette==3&&!c.dynamic?0xff26392c:Color.WHITE,true);}else line(cv,p,part,b,i==8?c.label:part.label,cy+fs*.33f,fs,colors[2],true);cv.restoreToCount(saved);
   }else{boolean main=i==3;p.setColor(main?ink(part,colors[2]):alpha(ink(part,colors[2]),36));if(part.shape==1)cv.drawRoundRect(b,Math.min(10,r),Math.min(10,r),p);else if(part.shape!=2)cv.drawCircle(cx,cy,r,p);p.setColor(main&&part.shape!=2?colors[0]:ink(part,colors[2]));float g=r*.42f;if(main&&playing){cv.drawRoundRect(cx-g,cy-g,cx-g*.27f,cy+g,1,1,p);cv.drawRoundRect(cx+g*.27f,cy-g,cx+g,cy+g,1,1,p);}else{float sign=i==2?-1:1;Path icon=new Path();icon.moveTo(cx-g*.7f*sign,cy-g);icon.lineTo(cx+g*sign,cy);icon.lineTo(cx-g*.7f*sign,cy+g);icon.close();cv.drawPath(icon,p);if(!main){float x=cx+sign*g*1.14f;cv.drawRect(x-1,cy-g,x+1,cy+g,p);}}}
  }
  if(selection>=0&&c.parts[selection].visible){RectF b=bounds(c,selection,w,h);p.setColor(Color.WHITE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.2f);p.setPathEffect(new DashPathEffect(new float[]{4,3},0));cv.drawRoundRect(b,4,4,p);p.setPathEffect(null);p.setStyle(Paint.Style.FILL);float handle=4;cv.drawCircle(b.right,b.bottom,handle,p);if(c.parts[selection].group>0){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);for(int i=0;i<c.parts.length;i++)if(i!=selection&&c.parts[i].visible&&c.parts[i].group==c.parts[selection].group)cv.drawRect(bounds(c,i,w,h),p);}}
 }
 static RemoteViews remote(Context c,AppWidgetManager manager,int id,boolean square){ArrayList<SizeF> sizes=sizes(manager,id,square);SizeF first=sizes.get(0);Config cfg=Config.decode(prefs(c).getString(key(id),null),first.getWidth(),first.getHeight());Map<SizeF,RemoteViews> result=new LinkedHashMap<>();Bitmap photo=WidgetPhotos.cachedOrLoad(c,cfg.photoKey,()->MuseWidget.render(c,manager,id,square));
  // Limit bitmap memory across responsive variants. The same renderer draws the editor.
  for(SizeF size:sizes){float w=clamp(size.getWidth(),40,900),h=clamp(size.getHeight(),40,900);float density=c.getResources().getDisplayMetrics().density,scale=Math.min(density,(sizes.size()==1?720:480)/Math.max(w,h));Bitmap b=Bitmap.createBitmap(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),Bitmap.Config.ARGB_8888);Canvas cv=new Canvas(b);cv.scale(scale,scale);draw(cv,w,h,cfg,MuseWidget.art,photo,MuseWidget.title,MuseWidget.artist,MuseWidget.playing,-1);
   RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.muse_widget_studio);v.setImageViewBitmap(R.id.studio_widget_image,b);v.setContentDescription(R.id.studio_widget_image,MuseWidget.title+" · "+MuseWidget.artist);PendingIntent open=PendingIntent.getActivity(c,203,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("notificationPage","player"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);v.setOnClickPendingIntent(R.id.studio_widget_image,open);
   for(int j=0;j<ACTION_LAYERS.length;j++){int i=ACTION_LAYERS[j],button=BUTTON_IDS[j];boolean on=cfg.parts[i].visible;v.setViewVisibility(button,on?View.VISIBLE:View.GONE);if(!on)continue;RectF rect=touchBounds(cfg,i,w,h);v.setViewLayoutWidth(button,rect.width(),TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutHeight(button,rect.height(),TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutMargin(button,RemoteViews.MARGIN_LEFT,rect.left,TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutMargin(button,RemoteViews.MARGIN_TOP,rect.top,TypedValue.COMPLEX_UNIT_DIP);v.setContentDescription(button,NAMES[i]);v.setOnClickPendingIntent(button,MuseWidget.control(c,ACTIONS[j],220+i));}
   result.put(size,v);
  }return result.size()==1?result.values().iterator().next():new RemoteViews(result);
 }
 static void open(MainActivity host){
  if(Build.VERSION.SDK_INT<31){Toast.makeText(host,"Свободная компоновка доступна с Android 12. Обычные виджеты сохранены.",Toast.LENGTH_LONG).show();return;}
  AppWidgetManager manager=AppWidgetManager.getInstance(host);ArrayList<Integer> ids=new ArrayList<>();ArrayList<Boolean> square=new ArrayList<>();for(int id:manager.getAppWidgetIds(new ComponentName(host,MuseWidget.Square.class))){ids.add(id);square.add(true);}for(int id:manager.getAppWidgetIds(new ComponentName(host,MuseWidget.Wide.class))){ids.add(id);square.add(false);}
  ids.add(-1);square.add(false);
  String[] names=new String[ids.size()],icons=new String[ids.size()];for(int i=0;i<ids.size();i++){SizeF size=sizes(manager,ids.get(i),square.get(i)).get(0);names[i]=ids.get(i)==-1?"Создать или открыть черновик":"Виджет "+ids.get(i)+" · "+Math.round(size.getWidth())+" × "+Math.round(size.getHeight())+" dp";icons[i]="player";}
  host.actionSheet("Конструктор Tsuna","Создай макет или измени установленный виджет",names,icons,i->new Editor(host,manager,ids.get(i),square.get(i)).show());
 }
 static final class Editor{
  final MainActivity host;final AppWidgetManager manager;final int id;final boolean square;float w,h;Config config;int selected=0;boolean binding=false;Dialog dialog;Preview preview;TextView selectedLabel,warning;SeekBar sx,sy,ss,sw,sh;Switch visible,locked;TextView undoButton,redoButton;final Map<Integer,TextView> layerLabels=new HashMap<>();final ArrayDeque<String> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
  Editor(MainActivity hst,AppWidgetManager m,int id,boolean square){host=hst;manager=m;this.id=id;this.square=square;SizeF s=sizes(m,id,square).get(0);w=clamp(s.getWidth(),40,900);h=clamp(s.getHeight(),40,900);config=Config.decode(prefs(host).getString(key(id),null),w,h);}
  void checkpoint(){String raw=config.encode();if(!undo.isEmpty()&&raw.equals(undo.peek()))return;undo.push(raw);if(undo.size()>60)undo.removeLast();redo.clear();updateHistory();}
  void updateHistory(){if(undoButton!=null)undoButton.setEnabled(!undo.isEmpty());if(redoButton!=null)redoButton.setEnabled(!redo.isEmpty());}
  void history(boolean back){ArrayDeque<String> from=back?undo:redo,to=back?redo:undo;if(from.isEmpty())return;to.push(config.encode());config=Config.decode(from.pop(),w,h);dialog.dismiss();show();}
  int tab=0;
  boolean clean=false,zones=false;
  LinearLayout[] panels;
  TextView[] tabs;
  ScrollView inspector;
  void panel(int index){
    tab=index;
    for(int i=0;i<tabs.length;i++){
      tabs[i].setTextColor(index==i?host.accent:host.muted);
      panels[i].setVisibility(index==i?View.VISIBLE:View.GONE);
    }
    inspector.scrollTo(0,0);
  }
  void startInspector(LinearLayout root){
    HorizontalScrollView bar=new HorizontalScrollView(host);bar.setHorizontalScrollBarEnabled(false);
    LinearLayout row=host.horizontal();bar.addView(row);host.add(root,bar);
    inspector=new ScrollView(host);root.addView(inspector,new LinearLayout.LayoutParams(-1,0,1));
    LinearLayout stack=host.vertical();inspector.addView(stack);
    String[] titles={"Макеты","Слои","Элемент","Фон","Файлы"};
    tabs=new TextView[titles.length];panels=new LinearLayout[titles.length];
    for(int i=0;i<titles.length;i++){
      int j=i;tabs[i]=host.button(titles[i],()->panel(j));
      row.addView(tabs[i]);panels[i]=host.vertical();host.add(stack,panels[i]);
    }
    panel(tab);
    LinearLayout home=panels[0];
    host.add(home,host.text("Выбери макет или коснись элемента на холсте. Два пальца меняют масштаб.",13,host.muted));
    String[] names={"Обложка","Панорама","Контур","Пластинка","Пульт","Эфир"};
    for(int i=0;i<names.length;i+=2){
      LinearLayout pair=host.horizontal();host.add(home,pair);
      for(int j=i;j<i+2;j++){
        int style=j;Config sample=template(style);
        LinearLayout cell=host.vertical();cell.setPadding(host.dp(5),host.dp(8),host.dp(5),0);
        pair.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
        View tile=new View(host){
          protected void onDraw(Canvas canvas){
            float z=Math.min(getWidth()/w,getHeight()/h);
            canvas.translate((getWidth()-w*z)/2,(getHeight()-h*z)/2);canvas.scale(z,z);
            WidgetStudio.draw(canvas,w,h,sample,MuseWidget.art,null,MuseWidget.title,MuseWidget.artist,true,-1);
          }
        };
        cell.addView(tile,new LinearLayout.LayoutParams(-1,host.dp(92)));
        TextView caption=host.text(names[j],13,host.fg);caption.setGravity(Gravity.CENTER);host.add(cell,caption);
        cell.setContentDescription(names[j]);cell.setOnClickListener(v->{checkpoint();config=template(style);selected=config.parts[0].visible?0:3;dialog.dismiss();show();});
      }
    }
    if(id>0&&prefs(host).contains(key(-1)))host.add(home,host.button("Открыть черновик",()->{
       checkpoint();config=Config.decode(prefs(host).getString(key(-1),null),w,h);dialog.dismiss();show();
    }));
    host.add(home,host.button("Распределить кнопки по ширине",this::redistribute));
    host.add(panels[1],host.text("Нажми на слой, чтобы настроить его. Стрелки меняют порядок.",12,host.muted));
  }
  void redistribute(){
    ArrayList<Integer> ids=new ArrayList<>();
    for(int i:ACTION_LAYERS)if(config.parts[i].visible)ids.add(i);
    if(ids.isEmpty())return;
    for(int i:ids)if(config.parts[i].locked){Toast.makeText(host,"Сначала разблокируй кнопки",0).show();return;}
    checkpoint();
    for(int j=0;j<ids.size();j++){
      Part p=config.parts[ids.get(j)];p.x=(j+.5f)/ids.size();p.y=h<100?.5f:1-Math.min(.28f,32/h);
      p.sx=p.sy=1;p.s=Math.min(ids.get(j)==3?1f:.82f,w/(ids.size()*50f));
    }
    syncControls();
  }
  Config template(int style){
    Config c=new Config(w,h);c.label="TSUNA";c.radius=style==2?0:style==4?36:20;
    c.palette=style%3;c.dynamic=style==0||style==1;c.artBackground=style==1||style==5;
    c.artDim=style==5?76:60;c.opacity=style==2?0:100;c.vinyl=style==3;
    boolean wide=w/h>2.2f,tall=h>=245&&!wide,remote=style==4,poster=style==1||style==5;
    for(Part p:c.parts)p.visible=false;
    boolean trio=w>=154&&(!wide||w>=280||remote);
    float y=remote?.5f:wide?.5f:tall?.86f:.82f;
    float x=remote||!wide?.5f:trio?.74f:.88f;
    float step=wide&&!remote?.18f:.31f;
    c.parts[2]=new Part(x-step,y,.76f,trio);
    c.parts[3]=new Part(x,y,remote?1.06f:.94f,true);
    c.parts[4]=new Part(x+step,y,.76f,trio);
    if(remote||w<100||h<48)return c;
    boolean picture=!poster&&style!=2;
    if(wide&&trio&&w<335)picture=false;
    c.parts[0]=new Part(wide?.105f:.5f,wide?.5f:tall?.28f:.235f,wide?Math.min(.93f,w/h*.21f):tall?1.17f:.65f,picture);
    if(style==0)c.parts[0].shape=2;
    float left=wide&&picture?.21f:.04f,right=trio?.47f:.73f;
    Part title=c.parts[1]=new Part(wide?(left+right)/2:.5f,wide?.5f:picture?tall?.55f:.54f:.36f,wide?1.18f:tall?1:.73f,true);
    if(wide){title.sx=(right-left)/(.44f*title.s);title.align=0;}
    if(tall||poster&&!wide&&h>=150)c.parts[6]=new Part(.5f,tall?.685f:.57f,.83f,true);
    if(style==5&&!wide&&h>=195)c.parts[7]=new Part(.5f,.14f,.85f,true);
    if(style==2&&!wide&&h>130)c.parts[5]=new Part(.5f,.14f,.7f,true);
    return c;
  }
  void guides(Canvas canvas){
    Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStrokeWidth(1/preview.scale);
    if(config.snap&&!clean){
      p.setStyle(Paint.Style.STROKE);
      for(int i=1;i<20;i++){p.setColor(i==10?0x99ffffff:0x26ffffff);canvas.drawLine(i*w/20,0,i*w/20,h,p);canvas.drawLine(0,i*h/20,w,i*h/20,p);}
    }
    if(zones)for(int i:ACTION_LAYERS)if(config.parts[i].visible){
      RectF rect=touchBounds(config,i,w,h);boolean clash=false;
      for(int j:ACTION_LAYERS)if(j!=i&&config.parts[j].visible&&RectF.intersects(rect,touchBounds(config,j,w,h)))clash=true;
      p.setStyle(Paint.Style.FILL);p.setColor(clash?0x88ff4055:0x553bf8ca);canvas.drawRoundRect(rect,5,5,p);
      p.setStyle(Paint.Style.STROKE);p.setColor(clash?0xffff4055:0xff3bf8ca);canvas.drawRoundRect(rect,5,5,p);
    }
  }
  void show(){dialog=new Dialog(host);LinearLayout root=host.vertical();root.setPadding(host.dp(14),host.dp(12),host.dp(14),host.dp(12));root.setBackgroundColor(host.bg);LinearLayout top=host.horizontal();host.weighted(top,host.text("Конструктор",21,host.fg));top.addView(host.button("Закрыть",()->dialog.dismiss()));host.add(root,top);host.add(root,host.button(Math.round(w)+" × "+Math.round(h)+" dp · варианты размера",this::chooseSize));host.gap(root,8);preview=new Preview(host);root.addView(preview,new LinearLayout.LayoutParams(-1,host.dp(Math.max(110,Math.min(235,260*h/w)))));LinearLayout history=host.horizontal();undoButton=host.button("↶ Отмена",()->history(true));redoButton=host.button("↷ Повтор",()->history(false));host.weighted(history,undoButton);host.weighted(history,redoButton);host.weighted(history,host.button("Вид",()->{clean=!clean;if(clean)zones=false;preview.invalidate();}));host.weighted(history,host.button("Зоны",()->{zones=!zones;clean=false;preview.invalidate();}));host.add(root,history);updateHistory();
   startInspector(root);LinearLayout controls=panels[2];
   layerLabels.clear();for(int i:config.order){final int index=i;LinearLayout layer=host.horizontal();TextView name=host.button((config.parts[i].visible?"● ":"○ ")+NAMES[i],()->{selected=index;clean=false;panel(2);syncControls();});layerLabels.put(i,name);host.weighted(layer,name);layer.addView(host.button("↑",()->moveLayer(index,1)));layer.addView(host.button("↓",()->moveLayer(index,-1)));host.add(panels[1],layer);}
   selectedLabel=host.text("",18,host.fg);host.add(controls,selectedLabel);visible=host.museSwitch();visible.setText("Показывать элемент");visible.setTextColor(host.fg);host.add(controls,visible);visible.setOnCheckedChangeListener((b,on)->{if(!binding){checkpoint();config.parts[selected].visible=on;syncControls();}});
   locked=host.museSwitch();locked.setText("Зафиксировать положение слоя");locked.setTextColor(host.fg);host.add(controls,locked);locked.setOnCheckedChangeListener((b,on)->{if(!binding){checkpoint();config.parts[selected].locked=on;syncControls();}});
   sx=slider(controls,"Положение X",100,n->{moveTo(n/100f,config.parts[selected].y);refresh();});sy=slider(controls,"Положение Y",100,n->{moveTo(config.parts[selected].x,n/100f);refresh();});ss=slider(controls,"Масштаб 30–200%",170,n->{config.parts[selected].s=(n+30)/100f;refresh();});sw=slider(controls,"Ширина 30–200%",170,n->{config.parts[selected].sx=(n+30)/100f;refresh();});sh=slider(controls,"Высота 30–200%",170,n->{config.parts[selected].sy=(n+30)/100f;refresh();});host.add(controls,host.button("Группа / выравнивание",this::groupMenu));
   host.add(controls,host.button("Стиль выбранного слоя",()->style()));Switch snap=host.museSwitch();snap.setText("Привязка к сетке 5%");snap.setChecked(config.snap);snap.setOnCheckedChangeListener((b,on)->{checkpoint();config.snap=on;refresh();});host.add(controls,snap);host.add(panels[3],host.text("Материал",18,host.fg));LinearLayout palette=host.horizontal();for(int i=0;i<4;i++){final int color=i;TextView sw=host.button(new String[]{"Analog","Chromatic","Reference","Editorial"}[i],()->{checkpoint();config.palette=color;config.dynamic=false;dynamicToggle(false);refresh();});sw.setTextSize(10);host.weighted(palette,sw);}host.add(panels[3],palette);
   Switch dynamic=host.museSwitch();dynamicSwitch=dynamic;dynamic.setText("Цвета из обложки");dynamic.setTextColor(host.fg);dynamic.setChecked(config.dynamic);dynamic.setOnCheckedChangeListener((b,on)->{if(!binding){checkpoint();config.dynamic=on;refresh();}});host.add(panels[3],dynamic);
   Switch vinyl=host.museSwitch();vinyl.setText("Виниловая обложка");vinyl.setTextColor(host.fg);vinyl.setChecked(config.vinyl);vinyl.setOnCheckedChangeListener((b,on)->{checkpoint();config.vinyl=on;refresh();});host.add(panels[3],vinyl);
   Switch gradient=host.museSwitch();gradient.setText("Градиентный фон");gradient.setTextColor(host.fg);gradient.setChecked(config.gradient);gradient.setOnCheckedChangeListener((b,on)->{checkpoint();config.gradient=on;refresh();});host.add(panels[3],gradient);
   Switch photo=host.museSwitch();photo.setText("Обложка на фоне");photo.setChecked(config.artBackground);photo.setOnCheckedChangeListener((b,on)->{checkpoint();config.artBackground=on;refresh();});host.add(panels[3],photo);host.add(panels[3],host.button("Своё изображение фона",()->pickPhoto(false)));host.add(panels[3],host.button("Убрать своё изображение",()->{checkpoint();config.photoKey="";refresh();}));host.add(panels[3],host.button("Изображение обоев для предпросмотра",()->pickPhoto(true)));host.add(panels[3],host.button("Убрать обои предпросмотра",()->{checkpoint();config.wallpaperKey="";refresh();}));SeekBar shade=slider(panels[3],"Затемнение обложки",100,n->{config.artDim=n;refresh();});shade.setProgress(config.artDim);SeekBar opacity=slider(panels[3],"Непрозрачность фона",100,n->{config.opacity=n;refresh();});opacity.setProgress(config.opacity);SeekBar radius=slider(panels[3],"Скругление",36,n->{config.radius=n;refresh();});radius.setProgress(config.radius);
   host.add(panels[4],host.button("Экспорт макета с изображениями",()->packagePicker(true)));host.add(panels[4],host.button("Импорт макета с изображениями",()->packagePicker(false)));host.add(panels[4],host.button("Сохранить шаблон",()->savePreset()));host.add(panels[4],host.button("Загрузить шаблон",()->loadPreset()));warning=host.text("",12,host.muted);host.add(root,warning);host.add(panels[4],host.button("Скопировать конфигурацию",()->{android.content.ClipboardManager cm=(android.content.ClipboardManager)host.getSystemService(Context.CLIPBOARD_SERVICE);if(cm!=null)cm.setPrimaryClip(ClipData.newPlainText("Widget Studio",config.encode()));}));
   host.add(panels[4],host.button("Импорт конфигурации из буфера",()->{try{android.content.ClipboardManager cm=(android.content.ClipboardManager)host.getSystemService(Context.CLIPBOARD_SERVICE);if(cm==null||!cm.hasPrimaryClip())throw new IllegalArgumentException();String raw=cm.getPrimaryClip().getItemAt(0).coerceToText(host).toString();if(raw.length()>65536||new JSONObject(raw).optJSONArray("parts")==null)throw new IllegalArgumentException();checkpoint();config=Config.decode(raw,w,h);selected=0;dialog.dismiss();show();}catch(Exception e){Toast.makeText(host,"Некорректная конфигурация виджета",0).show();}}));
   LinearLayout actions=host.horizontal();host.weighted(actions,host.button("Сброс",()->{checkpoint();config=new Config(w,h);dialog.dismiss();show();}));host.weighted(actions,host.button(id==-1?"Сохранить эскиз":"Применить",()->{if(id!=-1&&overlap()){Toast.makeText(host,"Раздвинь пересекающиеся кнопки",Toast.LENGTH_LONG).show();return;}prefs(host).edit().putString(key(id),config.encode()).apply();if(id==-1){
      dialog.dismiss();host.actionSheet("Черновик сохранён","После установки открой виджет в конструкторе и выбери «Макеты → Открыть черновик»",new String[]{"Добавить 2×2","Добавить 4×1","Готово"},new String[]{"album","player","check"},j->{if(j<2)host.pinMuseWidget(j==0?MuseWidget.Square.class:MuseWidget.Wide.class);});return;
    }MuseWidget.render(host,manager,id,square);dialog.dismiss();Toast.makeText(host,"Оформление сохранено",Toast.LENGTH_SHORT).show();}));host.add(root,actions);dialog.setContentView(root);dialog.show();Window window=dialog.getWindow();if(window!=null){window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(host.bg));window.setLayout(-1,-1);}syncControls();}
  void chooseSize(){ArrayList<SizeF> available=sizes(manager,id,square);String[] names=new String[available.size()];for(int i=0;i<names.length;i++){SizeF size=available.get(i);names[i]=Math.round(size.getWidth())+" × "+Math.round(size.getHeight())+" dp";}host.actionSheet("Размер предпросмотра","Один макет для всех размеров лаунчера",names,null,i->{SizeF size=available.get(i);w=clamp(size.getWidth(),40,900);h=clamp(size.getHeight(),40,900);dialog.dismiss();show();});}
  void packagePicker(boolean export){host.widgetPackageTarget=this;host.widgetPackageExport=export?config.encode():null;Intent intent=new Intent(export?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);intent.setType(export?"application/json":"*/*");intent.addCategory(Intent.CATEGORY_OPENABLE);if(export)intent.putExtra(Intent.EXTRA_TITLE,"Tarja-widget.json");try{host.startActivityForResult(intent,export?185:186);}catch(Exception e){host.widgetPackageTarget=null;host.widgetPackageExport=null;Toast.makeText(host,"Выбор файла недоступен",0).show();}}
  void packageReady(String raw){if(host.destroyed||dialog==null||!dialog.isShowing())return;checkpoint();config=Config.decode(raw,w,h);selected=0;dialog.dismiss();show();Toast.makeText(host,"Макет импортирован. Проверь и примени его.",0).show();}
  void pickPhoto(boolean wallpaper){host.widgetPhotoTarget=this;host.widgetPhotoWallpaper=wallpaper;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);try{host.startActivityForResult(i,84);}catch(Exception e){host.widgetPhotoTarget=null;Toast.makeText(host,"Выбор изображения недоступен",0).show();}}
  void photoReady(String key,boolean wallpaper){if(host.destroyed||dialog==null||!dialog.isShowing())return;checkpoint();if(wallpaper)config.wallpaperKey=key;else config.photoKey=key;refresh();}
  void groupMenu(){Part p=config.parts[selected];host.actionSheet("Группа и выравнивание","Перемещай связанные слои вместе; заблокированные остаются на месте",new String[]{"Без группы","Группа 1","Группа 2","Группа 3","По центру X","По центру Y","Слева","Справа","Сверху","Снизу"},null,i->{if(i>=4&&p.locked)return;checkpoint();if(i<4)p.group=i;else if(i==4)moveTo(.5f,p.y);else if(i==5)moveTo(p.x,.5f);else if(i==6)moveTo(0,p.y);else if(i==7)moveTo(1,p.y);else if(i==8)moveTo(p.x,0);else moveTo(p.x,1);syncControls();});}
  void moveTo(float x,float y){Part p=config.parts[selected];if(p.locked)return;RectF active=bounds(config,selected,w,h);float dx=x-active.centerX()/w,dy=y-active.centerY()/h;for(int i=0;i<config.parts.length;i++){Part q=config.parts[i];if(q.locked||i!=selected&&(p.group==0||q.group!=p.group||!q.visible))continue;RectF b=bounds(config,i,w,h);float cx=b.centerX()/w,cy=b.centerY()/h;dx=Math.max(b.width()/2/w-cx,Math.min(1-b.width()/2/w-cx,dx));dy=Math.max(b.height()/2/h-cy,Math.min(1-b.height()/2/h-cy,dy));}for(int i=0;i<config.parts.length;i++){Part q=config.parts[i];if(q.locked||i!=selected&&(p.group==0||q.group!=p.group||!q.visible))continue;RectF b=bounds(config,i,w,h);q.x=clamp(b.centerX()/w+dx,0,1);q.y=clamp(b.centerY()/h+dy,0,1);}}
  Switch dynamicSwitch;void dynamicToggle(boolean value){binding=true;if(dynamicSwitch!=null)dynamicSwitch.setChecked(value);binding=false;}
  void moveLayer(int index,int delta){int at=config.order.indexOf(index),to=at+delta;if(to<0||to>=config.order.size())return;checkpoint();Collections.swap(config.order,at,to);selected=index;dialog.dismiss();show();}
  void style(){Part p=config.parts[selected];Dialog edit=new Dialog(host);LinearLayout c=host.vertical();c.setBackground(host.skin.sheet());c.setPadding(host.dp(16),host.dp(16),host.dp(16),host.dp(16));host.add(c,host.text(NAMES[selected],22,host.fg));host.add(c,host.button("Цвет",()->host.actionSheet("Цвет слоя","",new String[]{"Автоматический","Белый","Графит","Тёплый","Мятный"},null,i->{checkpoint();p.color=i;p.customInk=false;refresh();})));host.add(c,host.button("Свой цвет HEX",()->{EditText hex=host.museField();hex.setSingleLine(true);hex.setText(String.format(Locale.ROOT,"#%06X",ink(p,host.accent)&0xffffff));new MuseDialogs.Builder(host).setTitle("Цвет слоя").setView(hex).setPositiveButton("Применить",(d,i)->{try{String value=hex.getText().toString().trim();if(!value.startsWith("#"))value="#"+value;if(value.length()!=7)throw new IllegalArgumentException();int color=Color.parseColor(value);checkpoint();p.customColor=color;p.customInk=true;refresh();}catch(IllegalArgumentException ex){Toast.makeText(host,"Введите цвет #RRGGBB",0).show();}}).setNegativeButton("Отмена",null).show();}));host.add(c,host.button("Шрифт",()->host.actionSheet("Шрифт","",new String[]{"Современный","Serif","Моноширинный","Тонкий"},null,i->{checkpoint();p.font=i;refresh();})));host.add(c,host.button("Выравнивание",()->host.actionSheet("Выравнивание","",new String[]{"Слева","По центру","Справа"},null,i->{checkpoint();p.align=i;refresh();})));host.add(c,host.button("Форма обложки / кнопки",()->host.actionSheet("Форма","",new String[]{"Обычная","Прямоугольная","Круг / без подложки"},null,i->{checkpoint();p.shape=i;refresh();})));if(selected>=13){SeekBar opacity=slider(c,"Непрозрачность фигуры",100,n->{p.opacity=n;refresh();});opacity.setProgress(p.opacity);}if(selected==8||(selected>=10&&selected<=12)){final int textLayer=selected;EditText field=host.museField();field.setSingleLine(true);field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});field.setText(textLayer==8?config.label:p.label);host.add(c,field);host.add(c,host.button("Применить текст",()->{checkpoint();if(textLayer==8)config.label=field.getText().toString();else p.label=field.getText().toString();refresh();edit.dismiss();}));}host.add(c,host.button("Готово",edit::dismiss));host.showStyledSheet(edit,c);}
  void savePreset(){Dialog edit=new Dialog(host);LinearLayout c=host.vertical();c.setBackground(host.skin.sheet());c.setPadding(host.dp(16),host.dp(16),host.dp(16),host.dp(16));EditText field=host.museField();field.setHint("Название шаблона");field.setSingleLine(true);host.add(c,field);host.add(c,host.button("Сохранить",()->{String name=field.getText().toString().trim();if(name.isEmpty())return;String key="preset:"+name,raw=config.encode();Runnable save=()->{prefs(host).edit().putString(key,raw).apply();edit.dismiss();Toast.makeText(host,"Шаблон сохранён",0).show();};if(prefs(host).contains(key))new MuseDialogs.Builder(host).setTitle("Заменить шаблон?").setMessage(name).setPositiveButton("Заменить",(d,i)->save.run()).setNegativeButton("Отмена",null).show();else save.run();}));host.showStyledSheet(edit,c);}
  void loadPreset(){ArrayList<String> names=new ArrayList<>();for(String key:prefs(host).getAll().keySet())if(key.startsWith("preset:"))names.add(key.substring(7));Collections.sort(names);if(names.isEmpty()){Toast.makeText(host,"Нет сохранённых шаблонов",0).show();return;}host.actionSheet("Шаблоны виджетов","",names.toArray(new String[0]),null,i->{String name=names.get(i);host.actionSheet(name,"Шаблон виджета",new String[]{"Загрузить","Удалить"},null,j->{if(j==0){checkpoint();config=Config.decode(prefs(host).getString("preset:"+name,null),w,h);dialog.dismiss();show();}else new MuseDialogs.Builder(host).setTitle("Удалить шаблон?").setMessage(name).setPositiveButton("Удалить",(d,k)->prefs(host).edit().remove("preset:"+name).apply()).setNegativeButton("Отмена",null).show();});});}
  interface Change{void set(int n);}
  SeekBar slider(LinearLayout root,String label,int max,Change change){host.add(root,host.text(label,12,host.muted));SeekBar bar=new MuseSettingSlider(host,host.accent,host.panel,host.fg);bar.setMax(max);bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){boolean tracking;public void onStartTrackingTouch(SeekBar s){tracking=true;checkpoint();}public void onStopTrackingTouch(SeekBar s){tracking=false;}public void onProgressChanged(SeekBar s,int n,boolean user){if(user&&!binding){if(!tracking)checkpoint();change.set(n);}}});host.add(root,bar);return bar;}
  void syncControls(){if(sx==null)return;binding=true;Part p=config.parts[selected];selectedLabel.setText("Слой: "+NAMES[selected]+(p.group>0?" · группа "+p.group:""));visible.setChecked(p.visible);locked.setChecked(p.locked);sx.setEnabled(!p.locked);sy.setEnabled(!p.locked);ss.setEnabled(!p.locked);sw.setEnabled(!p.locked);sh.setEnabled(!p.locked);sw.setProgress(Math.round(p.sx*100)-30);sh.setProgress(Math.round(p.sy*100)-30);sx.setProgress(Math.round(p.x*100));sy.setProgress(Math.round(p.y*100));ss.setProgress(Math.round(p.s*100)-30);binding=false;refresh();}
  boolean overlap(){boolean overlap=false;for(SizeF size:(id==-1?Collections.singletonList(new SizeF(w,h)):sizes(manager,id,square))){float width=clamp(size.getWidth(),40,900),height=clamp(size.getHeight(),40,900);for(int q=0;q<ACTION_LAYERS.length;q++)for(int r=q+1;r<ACTION_LAYERS.length;r++){int i=ACTION_LAYERS[q],j=ACTION_LAYERS[r];if(config.parts[i].visible&&config.parts[j].visible&&RectF.intersects(touchBounds(config,i,width,height),touchBounds(config,j,width,height)))overlap=true;}}return overlap;}
  void refresh(){for(Map.Entry<Integer,TextView> entry:layerLabels.entrySet()){int i=entry.getKey();TextView name=entry.getValue();name.setText((config.parts[i].visible?"● ":"○ ")+NAMES[i]+(config.parts[i].locked?" · фикс.":""));name.setTextColor(i==selected?host.accent:host.fg);}if(preview!=null)preview.invalidate();if(warning==null)return;warning.setText(overlap()?"Области нажатия кнопок пересекаются. Раздвинь или отключи лишние.":"Позиции ограничены границами холста.");}
  final class Preview extends View{float scale=1,ox,oy;Preview(Context c){super(c);setContentDescription("Предпросмотр виджета");}protected void onDraw(Canvas canvas){super.onDraw(canvas);scale=Math.min(getWidth()/w,getHeight()/h);if(scale<=0)return;ox=(getWidth()-w*scale)/2;oy=(getHeight()-h*scale)/2;canvas.drawColor(0xff34383e);int save=canvas.save();canvas.translate(ox,oy);canvas.scale(scale,scale);canvas.clipRect(0,0,w,h);Paint checker=new Paint();for(int x=0;x<w;x+=12)for(int y=0;y<h;y+=12){checker.setColor(((x+y)/12)%2==0?0xff42474e:0xff343940);canvas.drawRect(x,y,x+12,y+12,checker);}Bitmap wallpaper=WidgetPhotos.cachedOrLoad(host,config.wallpaperKey,this::invalidate);if(wallpaper!=null){float z=Math.max(w/wallpaper.getWidth(),h/wallpaper.getHeight());checker.setFilterBitmap(true);canvas.drawBitmap(wallpaper,null,new RectF((w-wallpaper.getWidth()*z)/2,(h-wallpaper.getHeight()*z)/2,(w+wallpaper.getWidth()*z)/2,(h+wallpaper.getHeight()*z)/2),checker);}Bitmap photo=WidgetPhotos.cachedOrLoad(host,config.photoKey,this::invalidate);WidgetStudio.draw(canvas,w,h,config,MuseWidget.art,photo,MuseWidget.title,MuseWidget.artist,MuseWidget.playing,clean?-1:selected);guides(canvas);canvas.restoreToCount(save);}
   boolean pinching;float distance,startScale;float dx,dy,initialW,initialH,initialSx,initialSy;boolean dragging,resizing;public boolean onTouchEvent(android.view.MotionEvent e){if(scale<=0)return false;float x=(e.getX()-ox)/scale,y=(e.getY()-oy)/scale;int action=e.getActionMasked();if(clean)return false;
     if(action==MotionEvent.ACTION_POINTER_DOWN&&e.getPointerCount()==2&&dragging){
       pinching=true;resizing=false;distance=Math.max(1,(float)Math.hypot(e.getX(1)-e.getX(0),e.getY(1)-e.getY(0)));startScale=config.parts[selected].s;return true;
     }
     if(pinching&&action==MotionEvent.ACTION_MOVE&&e.getPointerCount()>=2){
       config.parts[selected].s=clamp(startScale*(float)Math.hypot(e.getX(1)-e.getX(0),e.getY(1)-e.getY(0))/distance,.3f,2f);
       syncControls();return true;
     }
     if(pinching&&action==MotionEvent.ACTION_POINTER_UP){pinching=dragging=false;return true;}
     if(action==MotionEvent.ACTION_DOWN){pinching=false;RectF active=bounds(config,selected,w,h);Part chosen=config.parts[selected];resizing=chosen.visible&&!chosen.locked&&Math.hypot(x-active.right,y-active.bottom)<Math.max(9,14/scale);if(resizing){checkpoint();initialW=Math.max(1,active.width());initialH=Math.max(1,active.height());initialSx=chosen.sx;initialSy=chosen.sy;dx=x;dy=y;dragging=true;getParent().requestDisallowInterceptTouchEvent(true);return true;}boolean hit=false;for(int z=config.order.size()-1;z>=0;z--){int i=config.order.get(z);if(config.parts[i].visible&&bounds(config,i,w,h).contains(x,y)){selected=i;hit=true;break;}}if(!hit)return false;if(tab!=2)panel(2);Part p=config.parts[selected];if(!p.locked)checkpoint();RectF actual=bounds(config,selected,w,h);dx=x-actual.centerX();dy=y-actual.centerY();dragging=!p.locked;getParent().requestDisallowInterceptTouchEvent(dragging);syncControls();return true;}if(action==MotionEvent.ACTION_MOVE&&dragging){Part p=config.parts[selected];if(resizing){p.sx=clamp(initialSx*(initialW+2*(x-dx))/initialW,.3f,2);p.sy=clamp(initialSy*(initialH+2*(y-dy))/initialH,.3f,2);if(selected==0){float factor=Math.min(p.sx/initialSx,p.sy/initialSy);p.sx=clamp(initialSx*factor,.3f,2);p.sy=clamp(initialSy*factor,.3f,2);}}else{float nx=clamp((x-dx)/w,0,1),ny=clamp((y-dy)/h,0,1);if(config.snap){nx=Math.round(nx*20)/20f;ny=Math.round(ny*20)/20f;}moveTo(nx,ny);}syncControls();return true;}if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){dragging=resizing=false;getParent().requestDisallowInterceptTouchEvent(false);performClick();return true;}return true;}public boolean performClick(){super.performClick();return true;}
  }
 }
}
