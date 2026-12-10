package com.tarjamp.music;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.os.*;
import androidx.annotation.NonNull;
import io.flutter.embedding.android.FlutterActivity;
import io.flutter.embedding.engine.FlutterEngine;
import io.flutter.plugin.common.MethodChannel;
import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.concurrent.*;

public final class MuseFlutterActivity extends FlutterActivity {
    private PlayerService service;
    private boolean bound;
    private MethodChannel.Result pendingPermission;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ExecutorService artWorker=Executors.newFixedThreadPool(2);
    private final Map<String,Track> catalog=new ConcurrentHashMap<>();
    private final ServiceConnection connection=new ServiceConnection(){
        public void onServiceConnected(ComponentName n,IBinder b){service=((PlayerService.LocalBinder)b).service();}
        public void onServiceDisconnected(ComponentName n){service=null;}
    };
    @Override public void onCreate(Bundle b){super.onCreate(b);bound=bindService(new Intent(this,PlayerService.class),connection,BIND_AUTO_CREATE);}
    @Override public void configureFlutterEngine(@NonNull FlutterEngine engine){super.configureFlutterEngine(engine);new MethodChannel(engine.getDartExecutor().getBinaryMessenger(),"tarja.muse/audio").setMethodCallHandler((call,result)->{
        try{
            switch(call.method){
            case "permission": {
                String p=Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_AUDIO:Manifest.permission.READ_EXTERNAL_STORAGE;
                if(checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED){result.success(true);break;}
                if(pendingPermission!=null){result.error("BUSY","Permission request already active",null);break;}
                pendingPermission=result;requestPermissions(new String[]{p},42);break;
            }
            case "library": worker.execute(()->{try{
                LibraryScanner.Result scan=LibraryScanner.scan(getApplicationContext(),"","",true,(f,t)->{});
                List<Map<String,Object>> rows=new ArrayList<>();Map<String,Track> fresh=new HashMap<>();
                for(Track t:scan.tracks){fresh.put(Long.toString(t.id),t);rows.add(row(t));}
                catalog.clear();catalog.putAll(fresh);
                runOnUiThread(()->result.success(rows));
            }catch(Exception e){runOnUiThread(()->result.error("SCAN",e.toString(),null));}});break;
            case "art": {
                String id=call.argument("id");Track t=catalog.get(id);
                if(t==null&&service!=null&&service.current()!=null&&Long.toString(service.current().id).equals(id))t=service.current();
                final Track artTrack=t;
                if(t==null){result.success(null);break;}
                Integer requested=call.argument("pixels");final int pixels=Math.max(96,Math.min(1536,requested==null?768:requested));
                artWorker.execute(()->{byte[] bytes=art(artTrack,pixels);runOnUiThread(()->result.success(bytes));});break;
            }
            case "state": {
                Map<String,Object> state=new HashMap<>();
                if(service!=null){Track t=service.current();if(t!=null)state.putAll(row(t));state.put("playing",service.isPlaying());state.put("position",service.position());state.put("duration",service.duration());state.put("engine",service.engineStatus);state.put("index",service.index);state.put("count",service.queue.size());state.put("shuffle",service.shuffle);state.put("repeat",service.repeat);state.put("repeatAll",service.repeatAll);}
                result.success(state);break;
            }
            case "favorites":result.success(new ArrayList<>(getSharedPreferences("design",0).getStringSet("favorites",Collections.emptySet())));break;
            case "favoriteSet":{
                String id=call.argument("id");Boolean enabled=call.argument("enabled");
                if(id==null||enabled==null){result.error("FAVORITE","Invalid track",null);break;}
                android.content.SharedPreferences prefs=getSharedPreferences("design",0);
                Set<String> ids=new HashSet<>(prefs.getStringSet("favorites",Collections.emptySet()));
                if(enabled)ids.add(id);else ids.remove(id);
                prefs.edit().putStringSet("favorites",ids).apply();result.success(true);break;
            }
            case "getDesign": result.success(new HashMap<>(getSharedPreferences("flutter-design",0).getAll()));break;
            case "setDesign": {
                String key=call.argument("key");Integer value=call.argument("value");
                if(key!=null&&value!=null)getSharedPreferences("flutter-design",0).edit().putInt(key,value).apply();
                result.success(null);break;
            }
            case "queue": {
                List<Map<String,Object>> rows=new ArrayList<>();
                if(service!=null)for(Track t:service.queue)rows.add(row(t));
                result.success(rows);break;
            }
            case "queuePlay": {
                Integer at=call.argument("index");
                if(service!=null&&at!=null&&at>=0&&at<service.queue.size())service.manualSwitch(at);
                result.success(null);break;
            }
            case "setIcon": {
                Integer value=call.argument("value");
                if(value==null||value<0||value>=16){result.error("ICON","Invalid icon",null);break;}
                PackageManager pm=getPackageManager();
                String[] names={"com.tarjamp.music.MuseDefaultIcon","com.tarjamp.music.MuseAltIcon","com.tarjamp.music.MuseIcon2","com.tarjamp.music.MuseIcon3","com.tarjamp.music.MuseIcon4","com.tarjamp.music.MuseIcon5","com.tarjamp.music.MuseIcon6","com.tarjamp.music.MuseIcon7","com.tarjamp.music.MuseIcon8","com.tarjamp.music.MuseIcon9","com.tarjamp.music.MuseIcon10","com.tarjamp.music.MuseIcon11","com.tarjamp.music.MuseIcon12","com.tarjamp.music.MuseIcon13","com.tarjamp.music.MuseIcon14","com.tarjamp.music.MuseIcon15"};
                ComponentName selected=new ComponentName(getPackageName(),names[value]);
                if(Build.VERSION.SDK_INT>=33){
                    List<PackageManager.ComponentEnabledSetting> changes=new ArrayList<>();
                    for(int i=0;i<names.length;i++)changes.add(new PackageManager.ComponentEnabledSetting(new ComponentName(getPackageName(),names[i]),i==value?PackageManager.COMPONENT_ENABLED_STATE_ENABLED:PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP));
                    pm.setComponentEnabledSettings(changes);
                }else{
                    pm.setComponentEnabledSetting(selected,PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
                    for(int i=0;i<names.length;i++)if(i!=value)pm.setComponentEnabledSetting(new ComponentName(getPackageName(),names[i]),PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
                }
                getSharedPreferences("flutter-design",0).edit().putInt("icon",value).apply();
                result.success(true);break;
            }
            case "sound": {
                if(service==null){result.error("NOT_READY","Audio service is connecting",null);break;}
                Map<String,Object> m=new HashMap<>();
                m.put("enabled",service.tuning.enabled);m.put("preamp",service.tuning.preamp);m.put("limiter",service.tuning.limiter);m.put("headroom",service.tuning.headroom);
                m.put("hz",service.tuning.hz);m.put("gain",service.tuning.gain);m.put("width",service.tuning.width);
                m.put("replayGain",service.replayGain);m.put("transition",service.transitionMode);m.put("crossfade",service.crossfadeSeconds);m.put("balance",service.balance);m.put("engine",service.engineStatus);
                result.success(m);break;
            }
            case "soundSet": {
                if(service==null){result.error("NOT_READY","Audio service is connecting",null);break;}
                String key=call.argument("key");Integer v=call.argument("value"),band=call.argument("band");
                if(key==null||v==null){result.error("SOUND","Invalid parameter",null);break;}
                switch(key){
                    case "enabled":service.tuning.enabled=v!=0;service.applyTuning();break;
                    case "limiter":service.tuning.limiter=v!=0;service.applyTuning();break;
                    case "headroom":service.tuning.headroom=v!=0;service.applyTuning();break;
                    case "preamp":service.tuning.preamp=AudioTuning.clamp(v,-240,120);service.applyTuning();break;
                    case "gain":case "hz":case "width":
                        if(band==null||band<0||band>=10)throw new IllegalArgumentException("Invalid EQ band");
                        if(key.equals("gain"))service.tuning.gain[band]=AudioTuning.clamp(v,-150,150);
                        if(key.equals("hz"))service.tuning.hz[band]=AudioTuning.clamp(v,20,20000);
                        if(key.equals("width"))service.tuning.width[band]=AudioTuning.clamp(v,1,36);
                        service.applyTuning();break;
                    case "replayGain":service.setReplayGain(v!=0);break;
                    case "transition":service.setTransition(Math.max(0,Math.min(2,v)));break;
                    case "crossfade":service.setCrossfade(v);break;
                    case "balance":service.setBalance(v);break;
                    default:throw new IllegalArgumentException("Unknown sound parameter");
                }result.success(true);break;
            }
            case "shuffle":case "repeat":{
                if(service==null){result.error("NOT_READY","Audio service is connecting",null);break;}
                if(call.method.equals("shuffle"))service.setShuffle(!service.shuffle);else service.cycleRepeat();
                result.success(null);break;
            }
            case "play": {
                if(service==null){result.error("NOT_READY","Audio service is connecting",null);break;}
                List<String> ids=call.argument("ids");Integer index=call.argument("index");
                List<Track> queue=new ArrayList<>();if(ids!=null)for(String id:ids){Track item=catalog.get(id);if(item!=null)queue.add(item);}
                if(index==null||index<0||index>=queue.size()||ids==null||queue.size()!=ids.size()){result.error("QUEUE","Track list changed; refresh",null);break;}
                startService(new Intent(this,PlayerService.class));service.setQueue(queue,index);result.success(null);break;
            }
            case "toggle":case "next":case "previous":case "seek":{
                if(service==null){result.error("NOT_READY","Audio service is connecting",null);break;}
                switch(call.method){case "toggle":service.toggle();break;case "next":service.next();break;case "previous":service.previous();break;default:Integer ms=call.argument("ms");if(ms!=null)service.seek(ms);}
                result.success(null);break;
            }
            default:result.notImplemented();
            }
        }catch(Exception e){result.error("AUDIO",e.toString(),null);}
    });}
    private static Map<String,Object> row(Track t){Map<String,Object> m=new HashMap<>();m.put("id",Long.toString(t.id));m.put("title",t.title);m.put("artist",t.artist);m.put("album",t.album);m.put("folder",t.folder);m.put("duration",t.duration);m.put("addedAt",t.addedAt);return m;}
    private byte[] art(Track t,int pixels){MediaMetadataRetriever r=new MediaMetadataRetriever();try{r.setDataSource(getApplicationContext(),t.uri);byte[] data=r.getEmbeddedPicture();if(data==null)return null;BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,o);o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>pixels*2)o.inSampleSize*=2;o.inJustDecodeBounds=false;Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length,o);if(b==null)return null;ByteArrayOutputStream out=new ByteArrayOutputStream();if(Math.max(b.getWidth(),b.getHeight())>pixels){float scale=(float)pixels/Math.max(b.getWidth(),b.getHeight());Bitmap scaled=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*scale)),Math.max(1,Math.round(b.getHeight()*scale)),true);if(scaled!=b){b.recycle();b=scaled;}}b.compress(Bitmap.CompressFormat.JPEG,92,out);b.recycle();return out.toByteArray();}catch(Exception e){return null;}finally{try{r.release();}catch(Exception ignored){}}}
    @Override public void onRequestPermissionsResult(int code,@NonNull String[] permissions,@NonNull int[] grants){super.onRequestPermissionsResult(code,permissions,grants);if(code==42&&pendingPermission!=null){pendingPermission.success(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED);pendingPermission=null;}}
    @Override public void onDestroy(){if(bound)unbindService(connection);worker.shutdownNow();artWorker.shutdownNow();super.onDestroy();}
}
