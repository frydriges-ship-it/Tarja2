package com.tarjamp.music;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
/** Persist subscriptions independently of the scheduler. First refresh is immediate;
 * periodic jobs are a separate battery-aware source of updates. */
public final class TsunaReleaseJob extends JobService {
 static final int ID=84321;
 static final ExecutorService FIRST=Executors.newSingleThreadExecutor();
 static final Set<String> ACTIVE=ConcurrentHashMap.newKeySet(),QUEUED=ConcurrentHashMap.newKeySet();
 static void schedule(Context context){
   JobScheduler scheduler=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);if(scheduler==null)return;
   try{if(!TsunaCatalog.enabled(context)||TsunaCatalog.followed(context).isEmpty()){scheduler.cancel(ID);return;}
     if(scheduler.getPendingJob(ID)!=null)return;
     JobInfo info=new JobInfo.Builder(ID,new ComponentName(context,TsunaReleaseJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setRequiresBatteryNotLow(true).setPeriodic(8*60*60*1000L).setPersisted(true).build();
     if(scheduler.schedule(info)!=JobScheduler.RESULT_SUCCESS)android.util.Log.w("TsunaReleases","Periodic job rejected");
   }catch(RuntimeException e){android.util.Log.e("TsunaReleases","Unable to schedule release checks",e);}
 }
 static void refreshArtist(Context c,String artist){Context app=c.getApplicationContext();if(!TsunaCatalog.enabled(app)||artist==null||artist.trim().isEmpty())return;String key=TsunaCatalog.normalize(artist);if(ACTIVE.contains(key)||!QUEUED.add(key))return;TsunaCatalog.prefs(app).edit().putString("releaseStatus:"+key,"В очереди на проверку").apply();FIRST.execute(()->{try{if(TsunaCatalog.enabled(app))checkArtist(app,artist);else TsunaCatalog.prefs(app).edit().putString("releaseStatus:"+key,"Проверка отложена · сеть отключена").apply();}finally{QUEUED.remove(key);}});}
 volatile Thread worker;
 @Override public boolean onStartJob(JobParameters params){worker=new Thread(()->{try{check(this);}finally{if(!Thread.currentThread().isInterrupted())jobFinished(params,false);}},"Tsuna-Releases");worker.start();return true;}
 @Override public boolean onStopJob(JobParameters params){Thread t=worker;if(t!=null)t.interrupt();return true;}
 static void check(Context c){if(!TsunaCatalog.enabled(c))return;
   ArrayList<String> artists=new ArrayList<>(TsunaCatalog.followed(c));Collections.sort(artists);if(artists.isEmpty())return;
   SharedPreferences p=TsunaCatalog.prefs(c);int start=Math.floorMod(p.getInt("releaseCursor",0),artists.size());
   int count=Math.min(10,artists.size());for(int i=0;i<count;i++){if(Thread.currentThread().isInterrupted()||!TsunaCatalog.enabled(c))break;checkArtist(c,artists.get((start+i)%artists.size()));try{Thread.sleep(1100);}catch(InterruptedException e){Thread.currentThread().interrupt();break;}}
   p.edit().putInt("releaseCursor",(start+count)%artists.size()).apply();
 }
 static ArrayList<JSONObject> matches(JSONArray data,String name){ArrayList<JSONObject> result=new ArrayList<>();if(data!=null)for(int i=0;i<data.length();i++){JSONObject x=data.optJSONObject(i);if(x!=null&&WaveSelection.sameArtist(name,x.optString("artistName"))&&!x.optString("collectionId").isEmpty()&&TsunaCatalog.releaseTime(x)>0)result.add(x);}return result;}
 static void checkArtist(Context c,String artist){
   if(!TsunaCatalog.enabled(c))return;
   String normalized=TsunaCatalog.normalize(artist),key="seen:"+normalized,status="releaseStatus:"+normalized;if(!ACTIVE.add(normalized))return;
   SharedPreferences p=TsunaCatalog.prefs(c);p.edit().putString(status,"Проверяем каталог…").apply();
   try{
     ArrayList<JSONObject> found=matches(TsunaCatalog.search(artist,true),artist);
     if(!TsunaCatalog.country().equals("us")){try{Thread.sleep(350);found.addAll(matches(TsunaCatalog.search(artist,true,"us"),artist));}catch(java.io.IOException ignored){}}
     LinkedHashSet<Long> artistIds=new LinkedHashSet<>();for(JSONObject item:found){long id=item.optLong("artistId");if(id>0)artistIds.add(id);}
     int checked=0;for(long id:artistIds){if(checked++>=2||Thread.currentThread().isInterrupted())break;try{found.addAll(matches(TsunaCatalog.fetch("https://itunes.apple.com/lookup?id="+id+"&entity=album&limit=200&country="+TsunaCatalog.country()),artist));}catch(java.io.IOException ignored){}}
     if(Thread.currentThread().isInterrupted()||!TsunaCatalog.enabled(c))return;
     if(found.isEmpty()){p.edit().putString(status,"Артист не найден в iTunes · проверь написание имени").apply();return;}
     long now=System.currentTimeMillis();Set<String> seen=new HashSet<>(p.getStringSet(key,Collections.emptySet()));boolean baseline=p.contains(key);Set<String> current=new HashSet<>(seen);ArrayList<JSONObject> news=new ArrayList<>(),latest=new ArrayList<>();
     found.sort((a,b)->Long.compare(TsunaCatalog.releaseTime(b),TsunaCatalog.releaseTime(a)));Set<String> unique=new HashSet<>();int past=0;
     for(JSONObject x:found){String id=x.optString("collectionId");long date=TsunaCatalog.releaseTime(x);if(!unique.add(id))continue;
       if(date<=now){if(baseline&&!seen.contains(id)&&date>=now-30L*86400000)news.add(x);current.add(id);if(past++<8||date>=now-180L*86400000)latest.add(x);}else if(date<=now+365L*86400000)latest.add(x);
     }
     TsunaCatalog.mergeReleases(c,latest);p.edit().putStringSet(key,current).putLong("releaseChecked",now).putLong("checked:"+normalized,now).putString(status,"Найдено релизов: "+latest.size()).apply();
     if(!news.isEmpty()&&TsunaCatalog.enabled(c)&&TsunaCatalog.isFollowing(c,artist))notify(c,news);
   }catch(InterruptedException e){Thread.currentThread().interrupt();p.edit().putString(status,"Проверка прервана · можно повторить").apply();}
   catch(Exception e){android.util.Log.w("TsunaReleases","Catalog request failed",e);p.edit().putString(status,"Не удалось проверить · "+(e instanceof java.net.SocketTimeoutException?"тайм-аут":e instanceof java.io.IOException?"ошибка сети или каталога":"ошибка запроса")).apply();}
   finally{ACTIVE.remove(normalized);}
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
