package com.tarjamp.music;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.RemoteViews;
/** Standard Android app widgets, independent of the Activity. */
public class MuseWidget extends AppWidgetProvider{
 public static final class Square extends MuseWidget{}
 public static final class Wide extends MuseWidget{}
 static Bitmap art;static String title="TARJA MUSE",artist="Выбери музыку";static boolean playing;
 static void publish(Context context,Track t,Bitmap b,boolean p){
  String name=t==null?"TARJA MUSE":t.title,sub=t==null?"Выбери музыку":t.artist;
  if(name.equals(title)&&sub.equals(artist)&&art==b&&playing==p)return;
  title=name;artist=sub;art=b;playing=p;
  context.getSharedPreferences("widget-muse",0).edit().putString("title",title).putString("artist",artist).apply();
  AppWidgetManager manager=AppWidgetManager.getInstance(context);update(context,manager,Square.class);update(context,manager,Wide.class);
 }
 static PendingIntent control(Context c,String action,int code){return PendingIntent.getService(c,code,new Intent(c,PlayerService.class).setAction(action),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
 static void update(Context c,AppWidgetManager manager,Class<?> type){int[] ids=manager.getAppWidgetIds(new ComponentName(c,type));for(int id:ids)render(c,manager,id,type==Square.class);}
 static void render(Context c,AppWidgetManager manager,int id,boolean square){
  if(android.os.Build.VERSION.SDK_INT>=31&&WidgetStudio.configured(c,id)){try{manager.updateAppWidget(id,WidgetStudio.remote(c,manager,id,square));return;}catch(RuntimeException e){android.util.Log.w("WidgetStudio","Using compatible widget",e);}}
  RemoteViews v=new RemoteViews(c.getPackageName(),square?R.layout.muse_widget_square:R.layout.muse_widget_wide);
  v.setTextViewText(R.id.muse_widget_title,title);v.setTextViewText(R.id.muse_widget_artist,artist);
  if(art!=null)v.setImageViewBitmap(R.id.muse_widget_art,art);else v.setImageViewResource(R.id.muse_widget_art,R.mipmap.tm_launcher_0);
  v.setImageViewResource(R.id.muse_widget_play,playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play);
  v.setOnClickPendingIntent(R.id.muse_widget_play,control(c,PlayerService.TOGGLE,201));v.setOnClickPendingIntent(R.id.muse_widget_next,control(c,PlayerService.NEXT,202));
  PendingIntent open=PendingIntent.getActivity(c,203,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("notificationPage","player"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);v.setOnClickPendingIntent(R.id.muse_widget_root,open);manager.updateAppWidget(id,v);
 }
 @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager manager,int id,android.os.Bundle options){render(c,manager,id,this instanceof Square);}
 @Override public void onDeleted(Context c,int[] ids){for(int id:ids)WidgetStudio.remove(c,id);}
 @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids){if(art==null&&title.equals("TARJA MUSE")){SharedPreferences p=c.getSharedPreferences("widget-muse",0);title=p.getString("title",title);artist=p.getString("artist",artist);}for(int id:ids)render(c,manager,id,this instanceof Square);}
}
