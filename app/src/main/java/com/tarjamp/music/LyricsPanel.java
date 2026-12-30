package com.tarjamp.music;
import android.content.*;import android.widget.*;import android.view.*;import org.json.*;import java.io.*;import java.util.*;import java.util.concurrent.*;import java.util.regex.*;
final class LyricsPanel extends LinearLayout{
 final MainActivity host;final Track track;final int fg,muted,accent;final ExecutorService net;final RevealScrollView scroll;final LinearLayout rows;final TextView status;final ArrayList<Line> lines=new ArrayList<>();final ArrayList<TextView> views=new ArrayList<>();int active=-1;boolean synced=false,loading=false;long manualUntil;NativeMotion.Handle scrollAnimator;long loopStart=-1,loopEnd=-1;TextView loopLabel;SeekBar syncSeek;boolean seekingSync;
 static class Line{final long time;final String text;Line(long t,String s){time=t;text=s;}}
 LyricsPanel(MainActivity a,Track t,int f,int m,int ac,ExecutorService executor){super(a);host=a;track=t;fg=f;muted=m;accent=ac;net=executor;setOrientation(VERTICAL);status=a.text("",12,m);addView(status,new LayoutParams(-1,-2));scroll=new RevealScrollView(a,true);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);rows=a.vertical();rows.setPadding(a.dp(14),a.dp(24),a.dp(14),a.dp(60));scroll.addView(rows);addView(scroll,new LayoutParams(-1,0,1));scroll.setOnTouchListener((v,e)->{manualUntil=android.os.SystemClock.elapsedRealtime()+3500;if(scrollAnimator!=null)scrollAnimator.cancel();return false;});loading=true;status.setText("Загрузка текста…");LYRICS.execute(()->{String saved=local(a,t);String embedded=saved==null?EmbeddedLyrics.read(a,t.uri):null;String raw=saved!=null?saved:embedded;a.runOnUiThread(()->{if(a.destroyed||a.lyricsPanel!=this)return;loading=false;if(raw!=null){render(raw);if(saved==null&&embedded!=null)status.setText((synced?"Синхронизированный текст":"Обычный текст")+" · теги файла");}else{empty("Текст не загружен");if(host.designFlag("lyricsAuto",true))fetch();}});});}
 void empty(String message){status.setText(message);rows.removeAllViews();scroll.resetReveal();lines.clear();views.clear();synced=false;active=-1;rows.addView(host.button("Ввести или вставить текст",()->editText()));host.gap(rows,8);rows.addView(host.button("Найти текст онлайн",()->fetch()));host.gap(rows,8);rows.addView(host.button("Импортировать LRC / TXT",()->{host.lyricsImportTrack=track;Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.setType("*/*");intent.addCategory(Intent.CATEGORY_OPENABLE);host.startActivityForResult(intent,33);}));}
 static File file(Context c,Track t){return new File(c.getFilesDir(),"lyrics-"+UUID.nameUUIDFromBytes((t.artist+"\n"+t.title+"\n"+t.duration).getBytes(java.nio.charset.StandardCharsets.UTF_8))+".txt");}
 static String readText(InputStream in)throws Exception{if(in==null)throw new IOException();ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>1000000)throw new IOException("Слишком большой файл");out.write(b,0,n);}return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8).replace("\uFEFF","");}
 static void save(Context c,Track t,String raw)throws Exception{if(raw.trim().isEmpty()||raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>1000000)throw new IOException("Пустой или слишком большой текст");android.util.AtomicFile f=new android.util.AtomicFile(file(c,t));FileOutputStream o=null;try{o=f.startWrite();o.write(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));f.finishWrite(o);}catch(Exception e){if(o!=null)f.failWrite(o);throw e;}}
 static String local(Context c,Track t){try{if(file(c,t).exists())try(InputStream in=new FileInputStream(file(c,t))){return readText(in);}}catch(Exception ignored){}try{String path=t.folder;String name=null;try(android.database.Cursor cur=c.getContentResolver().query(t.uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(cur!=null&&cur.moveToFirst())name=cur.getString(0);}if(name!=null&&name.contains(".")){String stem=name.substring(0,name.lastIndexOf('.'));for(String ext:new String[]{".lrc",".txt"}){File f=new File(path,stem+ext);if(f.isFile())try(InputStream in=new FileInputStream(f)){return readText(in);}}}}catch(Exception ignored){}return null;}
 static String lyricsOf(JSONObject j){String raw=j.isNull("syncedLyrics")?"":j.optString("syncedLyrics","");return raw.trim().isEmpty()?(j.isNull("plainLyrics")?"":j.optString("plainLyrics","")):raw;}
 static String normalized(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 static String cleanTitle(String input){
   return input.replaceAll("(?iu)\\s*[\\[(](?:feat\\.?|ft\\.?|official|remaster|audio|lyrics|explicit|radio edit|video)[^\\])]*[\\])]","").replaceAll("(?iu)\\s+(?:feat\\.|ft\\.|- remaster).*","").trim();
 }
 static final ExecutorService LOOKUP=Executors.newFixedThreadPool(3);
 static final ExecutorService LYRICS=Executors.newFixedThreadPool(2);
 static String searchLyrics(Track t)throws Exception{
   String artist=t.artist.split("(?iu)\\s+(?:feat\\.?|ft\\.?)\\s+|;")[0].trim();
   String title=cleanTitle(t.title);
   String exact="track_name="+OnlineArt.encode(t.title)+"&artist_name="+OnlineArt.encode(t.artist);
   String[] paths={"get?"+exact+"&album_name="+OnlineArt.encode(t.album)+"&duration="+Math.round(t.duration/1000.0),
       "search?"+exact,"search?q="+OnlineArt.encode(artist+" "+title),"search?track_name="+OnlineArt.encode(title)};
   CompletionService<JSONArray> queue=new ExecutorCompletionService<>(LOOKUP);
   ArrayList<Future<JSONArray>> jobs=new ArrayList<>();
   long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(7);
   String best="";double score=-1;boolean answered=false;
   try{
   for(String path:paths)jobs.add(queue.submit(()->{
       if(path.equals(paths[2]))Thread.sleep(320);
       if(path.equals(paths[3]))Thread.sleep(650);
       if(Thread.interrupted())throw new InterruptedException();
       String raw=new String(OnlineArt.read("https://lrclib.net/api/"+path,1500000,2500,3500),java.nio.charset.StandardCharsets.UTF_8);
       return path.startsWith("get?")?new JSONArray().put(new JSONObject(raw)):new JSONArray(raw);
   }));
   for(int step=0;step<paths.length;step++){
     Future<JSONArray> ready=queue.poll(Math.max(0,until-System.nanoTime()),TimeUnit.NANOSECONDS);
     if(ready==null)break;
     JSONArray a;
     try{a=ready.get();answered=true;}catch(ExecutionException unavailable){continue;}
     for(int i=0;i<a.length();i++){
       JSONObject j=a.optJSONObject(i);if(j==null||j.optBoolean("instrumental"))continue;
       String other=j.optString("artistName").split("(?iu)\\s+(?:feat\\.?|ft\\.?)\\s+|;")[0];
       if(!normalized(cleanTitle(j.optString("trackName"))).equals(normalized(title))||!normalized(other).equals(normalized(artist)))continue;
       double duration=j.optDouble("duration",0);
       double delta=duration>0&&t.duration>0?Math.abs(duration-t.duration/1000.0):0;
       if(delta>25)continue;
       String text=lyricsOf(j);if(text.trim().isEmpty())continue;
       boolean timed=!j.isNull("syncedLyrics")&&!j.optString("syncedLyrics").trim().isEmpty();
       if(delta>8&&timed){
         text=j.isNull("plainLyrics")?"":j.optString("plainLyrics");timed=false;
         if(text.trim().isEmpty())continue;
       }
       double rank=100-delta+(timed?15:0)+(normalized(j.optString("albumName")).equals(normalized(t.album))?5:0);
       if(rank>score){score=rank;best=text;}
     }
     if(score>=112)break;
     if(!best.isEmpty())until=Math.min(until,System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(450));
   }
   }finally{for(Future<?> job:jobs)job.cancel(true);}
   if(!answered)throw new IOException("Сервис текстов не отвечает");
   return best;
 }
 void fetch(){if(!TsunaCatalog.enabled(host)){status.setText("Сетевой поиск отключён");return;}if(loading||syncControls!=null)return;loading=true;status.setOnClickListener(null);status.setText("Поиск текста…");LYRICS.execute(()->{try{String raw=searchLyrics(track);if(raw.trim().isEmpty())throw new IOException("Текст отсутствует");String localText=local(host,track);
 if(localText!=null&&!localText.trim().isEmpty()&&!raw.equals(localText)&&!LyricsPolicy.upgrade(localText,raw))raw=localText;
 save(host,track,raw);final String text=raw;
 host.runOnUiThread(()->{loading=false;if(host.destroyed)return;
 if(host.lyricsPanel==this&&syncControls==null){render(text);status.setText((synced?"Синхронизированный текст":"Текст без синхронизации")+" · LRCLIB · локальная копия");}
 if(host.designFlag("lyricsWriteTags",true)&&!MurglarFeed.remote(track))host.tagEditor.saveLyrics(track,text);
 });}catch(Exception e){host.runOnUiThread(()->{loading=false;if(!host.destroyed&&host.lyricsPanel==this){
 status.setText("Текст отсутствует".equals(e.getMessage())?"В LRCLIB нет подходящей версии. Нажми для поиска в браузере.":"Не удалось подключиться. Нажми для поиска в браузере.");
 status.setOnClickListener(v->{try{host.startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://www.google.com/search?q="+android.net.Uri.encode(track.artist+" "+track.title+" текст песни"))));}catch(Exception ignored){}});
 }});}});}
 void render(String raw){if(scrollAnimator!=null)scrollAnimator.cancel();rows.removeAllViews();scroll.resetReveal();lines.clear();views.clear();active=-1;Pattern pattern=Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]");long offset=0;Matcher off=Pattern.compile("\\[offset:([+-]?\\d+)\\]",Pattern.CASE_INSENSITIVE).matcher(raw);if(off.find())try{offset=Long.parseLong(off.group(1));}catch(Exception ignored){}for(String row:raw.split("\\r?\\n")){Matcher m=pattern.matcher(row);ArrayList<Long> times=new ArrayList<>();int end=0;while(m.find()){try{String fraction=m.group(3);long ms=Long.parseLong(m.group(1))*60000+Long.parseLong(m.group(2))*1000+(fraction==null?0:Integer.parseInt((fraction+"000").substring(0,3)));times.add(Math.max(0,ms+offset));end=m.end();}catch(Exception ignored){}}if(!times.isEmpty()){String content=row.substring(end).trim();for(long time:times)lines.add(new Line(time,content));}}synced=!lines.isEmpty();if(synced)lines.sort(Comparator.comparingLong(l->l.time));else for(String line:raw.split("\\r?\\n")){lines.add(new Line(-1,line));}if(lines.isEmpty()){empty("Текст пуст");return;}status.setText(synced?"Синхронизированный текст · сохранено":"Обычный текст · сохранено");for(Line line:lines){TextView v=host.styledLyric(line.text.isEmpty()?(synced?"♪":" "):line.text,synced?stamp(line.time):"",synced,false,fg,muted,accent);if(synced)v.setOnClickListener(w->{if(validTrack())host.service.seek((int)Math.max(0,Math.min(host.service.duration(),line.time-host.designInt("lyricsOffset",0))));manualUntil=0;});rows.addView(v,new LayoutParams(-1,-2));views.add(v);scroll.emphasis(v,synced?host.designInt("lyricsFade",55)/100f:1f);}if(host.service!=null)update(host.service.position());}
 LinearLayout syncControls;TextView syncClock,seekMinus,seekPlus,syncPlay,syncStepButton;int syncStep=1;long[] syncTimes;int syncIndex;String original;boolean savingSync;final ArrayDeque<SyncState> syncUndo=new ArrayDeque<>(),syncRedo=new ArrayDeque<>();String lastClock="";TextView undoMark,redoMark;final ArrayList<TextView> syncViews=new ArrayList<>(),syncStamps=new ArrayList<>();long[] displayedTimes;int displayedIndex=-1;int displayedMarked=-1;long lastMarkerPosition=-1;
 static String stamp(long ms){long cs=Math.max(0,ms)/10;return String.format(Locale.ROOT,"%02d:%02d.%02d",cs/6000,cs/100%60,cs%100);}
 boolean validTrack(){return host.service!=null&&host.service.current()!=null&&host.service.current().id==track.id;}
 private TextView syncAction(String label,String description,boolean primary,Runnable action){
     TextView v=host.text(label,primary?13:12,primary?host.readable(accent):fg);v.setGravity(Gravity.CENTER);v.setSingleLine(true);v.setEllipsize(android.text.TextUtils.TruncateAt.END);v.setIncludeFontPadding(false);v.setPadding(host.dp(7),0,host.dp(7),0);
     v.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff),host.shape(primary?accent:host.blend(host.panel,fg,.035f),12),host.shape(-1,12)));
     v.setContentDescription(description);v.setOnClickListener(w->action.run());host.press(v);return v;
 }
 private void syncCell(LinearLayout row,View v,int width,int height,float weight){
     LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(width==0?0:host.dp(width),host.dp(height),weight);
     if(row.getChildCount()>0)lp.leftMargin=host.dp(5);row.addView(v,lp);
 }
 void beginSync(){
     if(syncControls!=null||loading||lines.isEmpty()){if(lines.isEmpty())status.setText("Сначала загрузи или импортируй текст");return;}if(!validTrack())return;
     host.service.beginLyricsHold(track.id);host.lyricsSyncDock(true);
     rows.setPadding(host.dp(12),host.dp(10),host.dp(12),host.dp(18));syncStep=host.prefs.getInt("lyricsSyncStep",1);if(syncStep!=1&&syncStep!=3&&syncStep!=5)syncStep=1;
     if(scrollAnimator!=null)scrollAnimator.cancel();for(TextView v:views)NativeMotion.cancelView(v);syncViews.clear();syncStamps.clear();displayedTimes=null;displayedIndex=displayedMarked=-1;lastMarkerPosition=-1;
     StringBuilder raw=new StringBuilder();syncTimes=new long[lines.size()];
     for(int i=0;i<lines.size();i++){Line line=lines.get(i);syncTimes[i]=line.time;if(synced)raw.append("[").append(stamp(line.time)).append("]");raw.append(line.text).append('\n');}
     original=raw.toString();syncIndex=LyricsPolicy.editIndex(syncTimes,host.service.position());syncUndo.clear();syncRedo.clear();
     syncControls=host.vertical();syncControls.setPadding(host.dp(12),host.dp(7),host.dp(12),host.dp(8));
     View separator=new View(host);separator.setBackgroundColor(host.blend(host.bg,fg,.13f));syncControls.addView(separator,new LayoutParams(-1,host.dp(1)));host.gap(syncControls,7);
     LinearLayout toolbar=host.horizontal();toolbar.setGravity(Gravity.CENTER_VERTICAL);
     syncPlay=syncAction(host.service.isPlaying()?"Ⅱ":"▶","Воспроизведение / пауза",false,()->{if(validTrack())host.service.toggle();});syncCell(toolbar,syncPlay,39,39,0);
     syncClock=host.text(stamp(host.service.position()),15,fg);syncClock.setGravity(Gravity.CENTER);syncClock.setSingleLine(true);syncClock.setTypeface(android.graphics.Typeface.MONOSPACE);syncCell(toolbar,syncClock,0,39,1);
     syncStepButton=syncAction(syncStep+" с","Шаг перемотки: "+syncStep+" секунд",false,()->{syncStep=syncStep==1?3:syncStep==3?5:1;host.prefs.edit().putInt("lyricsSyncStep",syncStep).apply();syncStepButton.setText(syncStep+" с");syncStepButton.setContentDescription("Шаг перемотки: "+syncStep+" секунд");seekMinus.setText("−"+syncStep+" с");seekPlus.setText("+"+syncStep+" с");});syncCell(toolbar,syncStepButton,48,39,0);
     TextView more=syncAction("···","Инструменты синхронизации",false,this::syncOptions);syncCell(toolbar,more,37,39,0);
     TextView save=syncAction("Сохранить","Сохранить LRC",false,this::saveSync);syncCell(toolbar,save,86,39,0);
     syncControls.addView(toolbar,new LayoutParams(-1,-2));host.gap(syncControls,4);
     syncSeek=new SeekBar(host);syncSeek.setContentDescription("Позиция в треке");syncSeek.setMax(Math.max(1,host.service.duration()));syncSeek.setProgress(host.service.position());
     syncSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));syncSeek.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(host.blend(host.panel,fg,.16f)));syncSeek.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));syncSeek.setPadding(host.dp(6),0,host.dp(6),0);
     syncSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){seekingSync=true;}public void onStopTrackingTouch(SeekBar b){seekingSync=false;if(validTrack())host.service.seek(b.getProgress());}public void onProgressChanged(SeekBar b,int v,boolean user){if(user){syncClock.setText(stamp(v));if(!seekingSync&&validTrack())host.service.seek(v);}}});
     syncControls.addView(syncSeek,new LayoutParams(-1,host.dp(30)));host.gap(syncControls,5);
     LinearLayout stampRow=host.horizontal();stampRow.setGravity(Gravity.CENTER_VERTICAL);
     seekMinus=syncAction("−"+syncStep+" с","Перемотка назад",false,()->adjust(-1000*syncStep));syncCell(stampRow,seekMinus,58,47,0);
     TextView mark=syncAction("Таймкод →","Поставить таймкод →",true,this::mark);syncCell(stampRow,mark,0,47,1);
     seekPlus=syncAction("+"+syncStep+" с","Перемотка вперёд",false,()->adjust(1000*syncStep));syncCell(stampRow,seekPlus,58,47,0);
     syncControls.addView(stampRow,new LayoutParams(-1,-2));addView(syncControls,new LayoutParams(-1,-2));syncRows();
 }
 void syncOptions(){
     if(syncControls==null||savingSync)return;
     String loop=loopStart<0?"Установить A":loopEnd<=loopStart?"Установить B":"Снять A–B";
     String[] options={"Отменить последнее действие","Повторить действие","Удалить строку","Точный таймкод строки","Сдвинуть метку −50 мс","Сдвинуть метку +50 мс","Снять метку",loop,"Перемотать −0,01 с","Перемотать +0,01 с","Компенсация реакции: "+host.designInt("lyricsReaction",0)+" мс","Закрыть синхронизацию"};
     new MuseDialogs.Builder(host).setTitle("Инструменты синхронизации").setItems(options,(dialog,i)->{
         switch(i){case 0:restoreMark(true);break;case 1:restoreMark(false);break;case 2:deleteLine();break;case 3:setExactMark(syncIndex);break;case 4:shiftMark(-50);break;case 5:shiftMark(50);break;case 6:clearMark();break;case 7:
             if(validTrack()){if(loopStart<0)loopStart=host.service.position();else if(loopEnd<=loopStart){if(host.service.position()>loopStart+200)loopEnd=host.service.position();else status.setText("B должен быть после A");}else loopStart=loopEnd=-1;}break;
         case 8:adjust(-10);break;case 9:adjust(10);break;case 10:
             String[] labels={"0 мс","50 мс","100 мс","200 мс","350 мс","500 мс","750 мс","1000 мс"};int[] values={0,50,100,200,350,500,750,1000};
             new MuseDialogs.Builder(host).setTitle("Компенсация реакции").setItems(labels,(d,j)->host.prefs.edit().putInt("lyricsReaction",values[j]).apply()).show();break;
         case 11:closeSync();break;}
     }).show();
 }
 void updateLoopLabel(){if(loopLabel!=null)loopLabel.setText(loopStart<0?"A–B":stamp(loopStart)+(loopEnd>loopStart?"–"+stamp(loopEnd):"–…"));}
 void editText(){if(loading||syncControls!=null){status.setText("Сначала заверши загрузку или синхронизацию");return;}EditText input=host.museField();input.setMinLines(6);input.setMaxLines(12);input.setGravity(Gravity.TOP|Gravity.START);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);StringBuilder raw=new StringBuilder();for(Line line:lines){if(synced)raw.append("[").append(stamp(line.time)).append("]");raw.append(line.text).append("\n");}input.setText(raw.toString());new MuseDialogs.Builder(host).setTitle("Текст песни · TXT / LRC").setView(input).setPositiveButton("Сохранить",(d,i)->{String result=input.getText().toString();if(result.trim().isEmpty()){status.setText("Текст пуст");return;}loading=true;net.execute(()->{try{save(host,track,result);host.runOnUiThread(()->{loading=false;if(!host.destroyed){if(host.lyricsPanel==this)render(result);if(host.designFlag("lyricsWriteTags",true)&&!MurglarFeed.remote(track))host.tagEditor.saveLyrics(track,result,true);}});}catch(Exception e){host.runOnUiThread(()->{loading=false;if(!host.destroyed&&host.lyricsPanel==this)status.setText("Не удалось сохранить текст");});}});}).setNegativeButton("Отмена",null).show();}
 void writeToTags(){
 if(loading||syncControls!=null||lines.isEmpty())return;
 if(MurglarFeed.remote(track)){status.setText("Для онлайн-трека нет доступного локального файла");return;}
 StringBuilder raw=new StringBuilder();for(Line line:lines){if(synced)raw.append("[").append(stamp(line.time)).append("]");raw.append(line.text).append('\n');}
 new MuseDialogs.Builder(host).setTitle("Записать текст в аудиофайл?").setMessage("Прежний текст в тегах будет заменён. Аудиоданные проверяются перед записью.").setNegativeButton("Отмена",null).setPositiveButton("Записать",(d,i)->host.tagEditor.saveLyrics(track,raw.toString(),true)).show();
 }
 void tagStatus(Track t,String message){if(t.id==track.id)status.setText(message);}
 void export(){if(!synced||syncControls!=null){status.setText("Сначала сохрани синхронизированный текст");return;}StringBuilder raw=new StringBuilder();for(Line line:lines)raw.append("[").append(stamp(line.time)).append("]").append(line.text).append('\n');host.exportLyrics(track,raw.toString());}
 void adjust(int delta){if(validTrack())host.service.seek(Math.max(0,Math.min(host.service.duration(),host.service.position()+delta)));}
 static final class SyncState{
   int index;long[] times;ArrayList<Line> text;
 }
 SyncState snapshotMark(){SyncState state=new SyncState();state.index=syncIndex;state.times=syncTimes.clone();state.text=new ArrayList<>(lines);return state;}
 void checkpointMark(){syncUndo.push(snapshotMark());if(syncUndo.size()>100)syncUndo.removeLast();syncRedo.clear();}
 void restoreMark(boolean back){
   if(savingSync)return;
   ArrayDeque<SyncState> from=back?syncUndo:syncRedo,to=back?syncRedo:syncUndo;
   if(from.isEmpty())return;
   to.push(snapshotMark());SyncState state=from.pop();
   lines.clear();lines.addAll(state.text);syncIndex=state.index;syncTimes=state.times;displayedTimes=null;syncRows();
 }
 void deleteLine(){
   if(savingSync||lines.size()<=1)return;
   checkpointMark();lines.remove(syncIndex);
   long[] reduced=new long[lines.size()];
   System.arraycopy(syncTimes,0,reduced,0,syncIndex);
   System.arraycopy(syncTimes,syncIndex+1,reduced,syncIndex,reduced.length-syncIndex);
   syncTimes=reduced;syncIndex=Math.min(syncIndex,reduced.length-1);displayedTimes=null;syncRows();
 }
 void shiftMark(int delta){if(savingSync||!validTrack()||syncTimes[syncIndex]<0)return;checkpointMark();syncTimes[syncIndex]=Math.max(0,Math.min(host.service.duration(),syncTimes[syncIndex]+delta));syncRows();}
 void clearMark(){if(savingSync||syncTimes[syncIndex]<0)return;checkpointMark();syncTimes[syncIndex]=-1;syncRows();}
 void closeSync(){if(savingSync)return;if(syncUndo.isEmpty()){finishSync(original);return;}new MuseDialogs.Builder(host).setTitle("Закрыть синхронизацию?").setMessage("Несохранённые таймкоды будут потеряны.").setPositiveButton("Закрыть",(d,i)->finishSync(original)).setNegativeButton("Продолжить",null).show();}
 void mark(){if(!validTrack()||savingSync)return;checkpointMark();syncTimes[syncIndex]=Math.max(0,(host.service.position()-host.designInt("lyricsReaction",0))/10*10);if(syncIndex<syncTimes.length-1)syncIndex++;host.haptic(this,"seek");syncRows();}
 void setExactMark(int index){if(savingSync||!validTrack())return;EditText input=host.museField();input.setSingleLine(true);input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);input.setText(Long.toString(syncTimes[index]>=0?syncTimes[index]:host.service.position()));input.selectAll();new MuseDialogs.Builder(host).setTitle("Таймкод строки, мс").setView(input).setPositiveButton("Применить",(d,i)->{try{long t=Long.parseLong(input.getText().toString().trim());if(!validTrack()||syncControls==null||savingSync||t<0||t>host.service.duration())throw new IllegalArgumentException();checkpointMark();syncIndex=index;syncTimes[index]=t/10*10;syncRows();}catch(IllegalArgumentException ex){status.setText("Время должно находиться в пределах трека");}}).setNegativeButton("Отмена",null).show();}
 void syncRows(){
     if(syncControls==null)return;boolean first=syncViews.size()!=lines.size()||displayedTimes==null;
     if(first){rows.removeAllViews();scroll.resetReveal();syncViews.clear();syncStamps.clear();displayedTimes=new long[lines.size()];
         for(int i=0;i<lines.size();i++){final int index=i;
             LinearLayout row=host.horizontal();row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(host.dp(10),host.dp(7),host.dp(10),host.dp(7));row.setMinimumHeight(host.dp(43));
             TextView stamp=host.text("",11,muted);stamp.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);stamp.setSingleLine(true);stamp.setTypeface(android.graphics.Typeface.MONOSPACE);row.addView(stamp,new LayoutParams(host.dp(76),-2));
             TextView line=host.text("",15,fg);line.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);line.setIncludeFontPadding(false);row.addView(line,new LayoutParams(0,-2,1));
             row.setOnClickListener(w->{if(savingSync)return;syncIndex=index;if(validTrack()&&syncTimes[index]>=0)host.service.seek((int)Math.min(host.service.duration(),syncTimes[index]));syncRows();});
             row.setOnLongClickListener(w->{setExactMark(index);return true;});
             LayoutParams lp=new LayoutParams(-1,-2);lp.bottomMargin=host.dp(2);rows.addView(row,lp);syncViews.add(line);syncStamps.add(stamp);line.setText(lines.get(i).text.isEmpty()?"·":lines.get(i).text);
         }
     }
     int marked=0;
     for(int i=0;i<lines.size();i++){if(syncTimes[i]>=0)marked++;TextView line=syncViews.get(i),time=syncStamps.get(i);View row=rows.getChildAt(i);
         if(first||displayedTimes[i]!=syncTimes[i]){time.setText(syncTimes[i]<0?"—":stamp(syncTimes[i]));displayedTimes[i]=syncTimes[i];}
         if(first||i==displayedIndex||i==syncIndex){boolean selected=i==syncIndex;line.setTextColor(selected?accent:fg);time.setTextColor(selected?accent:muted);row.setBackground(selected?host.shape(host.blend(host.panel,accent,.13f),12):null);scroll.emphasis(row,selected?1f:.86f);}
     }
     if(first||displayedMarked!=marked){displayedMarked=marked;status.setText("Muse Lyrics Sync   ·   "+marked+" / "+lines.size());}
     boolean changed=first||displayedIndex!=syncIndex;displayedIndex=syncIndex;final int at=syncIndex;if(changed)scroll.post(()->{if(syncControls!=null&&at==syncIndex&&at<rows.getChildCount())scrollToRow(rows.getChildAt(at));});
 }
 void finishSync(String raw){host.lyricsSyncDock(false);if(host.service!=null)host.service.endLyricsHold(track.id);rows.setPadding(host.dp(14),host.dp(24),host.dp(14),host.dp(60));if(syncControls!=null)removeView(syncControls);syncControls=null;syncClock=null;syncSeek=null;syncPlay=null;syncStepButton=null;seekingSync=false;loopStart=loopEnd=-1;loopLabel=null;savingSync=false;syncUndo.clear();syncRedo.clear();undoMark=redoMark=null;syncViews.clear();syncStamps.clear();displayedTimes=null;lastMarkerPosition=-1;lastClock="";render(raw);}
 void saveSync(){if(savingSync)return;StringBuilder raw=new StringBuilder();long previous=-1;for(int i=0;i<syncTimes.length;i++){long t=syncTimes[i];if(t<0||t<previous||t>track.duration&&track.duration>0){syncIndex=i;syncRows();status.setText("Исправь время строки "+(i+1)+" · отметки должны идти по порядку и находиться в пределах трека");return;}previous=t;raw.append("[").append(stamp(t)).append("]").append(lines.get(i).text).append('\n');}final String result=raw.toString();savingSync=true;net.execute(()->{try{save(host,track,result);host.runOnUiThread(()->{if(!host.destroyed&&host.lyricsPanel==this){finishSync(result);status.setText("LRC сохранён локально");if(host.designFlag("lyricsWriteTags",true)&&!MurglarFeed.remote(track))host.tagEditor.saveLyrics(track,result,true);}});}catch(Exception e){host.runOnUiThread(()->{savingSync=false;if(!host.destroyed&&host.lyricsPanel==this)status.setText("Не удалось сохранить LRC");});}});}
 void tint(TextView view,boolean selected){
     view.setTextColor(selected?(host.designFlag("lyricsAccent",true)?accent:fg):muted);
     scroll.emphasis(view,selected?1f:host.designInt("lyricsFade",55)/100f);
 }
 void scrollToRow(View row){
     if(row==null||!isAttachedToWindow())return;int dest=Math.max(0,Math.min(rows.getHeight()-scroll.getHeight(),row.getTop()-scroll.getHeight()/3));
     if(scrollAnimator!=null)scrollAnimator.cancel();if(!host.motionFor("trackTextMotion")){scroll.scrollTo(0,dest);return;}
     final int from=scroll.getScrollY();scrollAnimator=NativeMotion.settleGesture(0f,1f,0f,v->scroll.scrollTo(0,Math.round(from+(dest-from)*v)),null);
 }
 void scrollToLine(int index){if(index>=0&&index<views.size())scrollToRow(views.get(index));}
 void update(long pos){if(syncControls!=null){if(!validTrack())return;if(syncSeek!=null&&!seekingSync){if(syncSeek.getMax()!=Math.max(1,host.service.duration()))syncSeek.setMax(Math.max(1,host.service.duration()));syncSeek.setProgress((int)Math.max(0,Math.min(syncSeek.getMax(),pos)));}if(syncPlay!=null){String icon=host.service.isPlaying()?"Ⅱ":"▶";if(!android.text.TextUtils.equals(syncPlay.getText(),icon))syncPlay.setText(icon);}if(syncClock!=null&&!seekingSync){String clock=stamp(pos);if(!clock.equals(lastClock)){lastClock=clock;syncClock.setText(clock);}}if(validTrack()&&loopStart>=0&&loopEnd>loopStart&&pos>=loopEnd&&host.service.isPlaying())host.service.seek((int)loopStart);return;}if(!synced||lines.isEmpty())return;pos+=host.designInt("lyricsOffset",0);int lo=0,hi=lines.size()-1,idx=-1;while(lo<=hi){int mid=(lo+hi)/2;if(lines.get(mid).time<=pos){idx=mid;lo=mid+1;}else hi=mid-1;}if(idx==active){if(active>=0&&manualUntil>0&&android.os.SystemClock.elapsedRealtime()>=manualUntil){manualUntil=0;scrollToLine(active);}return;}if(active>=0)tint(views.get(active),false);active=idx;if(active>=0){tint(views.get(active),true);if(android.os.SystemClock.elapsedRealtime()>=manualUntil){final int selected=active;scroll.post(()->{if(active==selected&&android.os.SystemClock.elapsedRealtime()>=manualUntil)scrollToLine(selected);});}}}
 @Override protected void onDetachedFromWindow(){if(syncControls!=null&&host.service!=null)host.service.endLyricsHold(track.id);if(scrollAnimator!=null)scrollAnimator.cancel();for(TextView v:views)NativeMotion.cancelView(v);super.onDetachedFromWindow();}
}