package com.tarjamp.music;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.util.*;
/** Battery-aware periodic polling, only for artists explicitly followed. */
public final class TsunaReleaseJob extends JobService {
 static final int ID=84321;
 static void schedule(Context context){
   JobScheduler scheduler=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);if(scheduler==null)return;
   if(!TsunaCatalog.enabled(context)||TsunaCatalog.followed(context).isEmpty()){scheduler.cancel(ID);return;}
   if(scheduler.getPendingJob(ID)!=null)return;
   JobInfo info=new JobInfo.Builder(ID,new ComponentName(context,TsunaReleaseJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setRequiresBatteryNotLow(true).setPeriodic(8*60*60*1000L).setPersisted(true).build();scheduler.schedule(info);
 }
 volatile Thread worker;
 @Override public boolean onStartJob(JobParameters params){worker=new Thread(()->{try{check(this);}finally{if(!Thread.currentThread().isInterrupted())jobFinished(params,false);}},"Tsuna-Releases");worker.start();return true;}
 @Override public boolean onStopJob(JobParameters params){Thread t=worker;if(t!=null)t.interrupt();return true;}
 static synchronized void check(Context c){if(!TsunaCatalog.enabled(c))return;
   ArrayList<String> artists=new ArrayList<>(TsunaCatalog.followed(c));Collections.sort(artists);if(artists.isEmpty())return;
   SharedPreferences p=TsunaCatalog.prefs(c);long now=System.currentTimeMillis();int start=Math.floorMod(p.getInt("releaseCursor",0),artists.size());ArrayList<JSONObject> latest=new ArrayList<>(),news=new ArrayList<>();
   int checked=0;for(int i=0;i<Math.min(10,artists.size());i++){if(Thread.currentThread().isInterrupted()||!TsunaCatalog.enabled(c))break;String artist=artists.get((start+i)%artists.size());String key="seen:"+TsunaCatalog.normalize(artist);
     try{JSONArray data=TsunaCatalog.search(artist,true);if(data==null)continue;Set<String> seen=new HashSet<>(p.getStringSet(key,Collections.emptySet()));boolean baseline=p.contains(key);Set<String> current=new HashSet<>(seen);
       for(int n=0;n<data.length();n++){JSONObject item=data.optJSONObject(n);if(item==null||!TsunaCatalog.normalize(artist).equals(TsunaCatalog.normalize(item.optString("artistName"))))continue;String id=item.optString("collectionId");long date=TsunaCatalog.releaseTime(item);if(id.isEmpty()||date<=0)continue;boolean newRelease=baseline&&!seen.contains(id)&&date<=now&&date>=now-30L*86400000;if(date>=now-180L*86400000)latest.add(item);if(newRelease)news.add(item);if(date<=now)current.add(id);}
       p.edit().putStringSet(key,current).apply();checked++;Thread.sleep(1200);
     }catch(InterruptedException e){Thread.currentThread().interrupt();break;}catch(Exception ignored){}
   }
   TsunaCatalog.mergeReleases(c,latest);p.edit().putInt("releaseCursor",(start+Math.min(10,artists.size()))%artists.size()).putLong("releaseChecked",checked>0?now:p.getLong("releaseChecked",0)).apply();
   if(!news.isEmpty()&&TsunaCatalog.enabled(c))notify(c,news);
 }
 static void notify(Context c,List<JSONObject> news){
   if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
   NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(nm==null)return;
   nm.createNotificationChannel(new NotificationChannel("tsuna-releases","Новые релизы",NotificationManager.IMPORTANCE_DEFAULT));
   JSONObject first=news.get(0);Intent open=new Intent(c,MainActivity.class).putExtra("tsunaReleases",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   PendingIntent pending=PendingIntent.getActivity(c,ID,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   String message=first.optString("artistName")+" — "+first.optString("collectionName")+(news.size()>1?" · ещё "+(news.size()-1):"");
   nm.notify(ID,new Notification.Builder(c,"tsuna-releases").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Tsuna · новые релизы").setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(pending).setAutoCancel(true).build());
 }
}
