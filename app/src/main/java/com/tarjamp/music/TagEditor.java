package com.tarjamp.music;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/** A staged editor: back up, rewrite metadata only, verify audio, ask OS permission, replace and verify. */
final class TagEditor {
 static final int PERMISSION=74, LEGACY=75, RECOVERY=76, PICK_ART=77;
 final MainActivity host;Pending pending; ArtDraft artDraft;File recovery;String recoveryName="audio-backup";boolean writing;
 static final class Pending {boolean automatic;final Track track;final LinkedHashMap<String,String> edits;final TagFile.Picture picture;Pending(Track t,LinkedHashMap<String,String> e,TagFile.Picture p){track=t;edits=e;picture=p;}}
 TagEditor(MainActivity h){host=h;}
 void checkRecovery(){host.worker.execute(()->{int count=TagRecovery.list(host).size();if(count>0)host.runOnUiThread(()->{if(!host.destroyed)Toast.makeText(host,"Сохранены резервные копии аудио: "+count+". Настройки → Восстановление файлов.",Toast.LENGTH_LONG).show();});});}
 void recoveryMenu(){if(writing)return;host.worker.execute(()->{ArrayList<TagRecovery.Entry> entries=TagRecovery.list(host);host.runOnUiThread(()->{if(host.destroyed)return;if(entries.isEmpty()){host.actionSheet("Восстановление файлов","Нет незавершённых операций записи тегов",new String[]{"Закрыть"},null,i->{});return;}String[] labels=new String[entries.size()];for(int i=0;i<entries.size();i++){TagRecovery.Entry e=entries.get(i);labels[i]=e.name+" · "+Math.round(e.backup.length()/1048576f)+" МБ";}host.actionSheet("Резервные копии","Файлы сохранены локально. Автоматической перезаписи оригиналов нет.",labels,null,i->recoveryDetails(entries.get(i)));});});}
 void recoveryDetails(TagRecovery.Entry entry){host.actionSheet(entry.name,entry.verified?"Копия исходного аудиофайла перед записью. Экспортируй её в отдельный файл.":"Копия без подтверждённого журнала. Перед использованием проверь её воспроизведение.",new String[]{"Экспортировать копию","Удалить резервную копию","Назад"},new String[]{"folder","back","back"},i->{if(i==0){recovery=entry.backup;recoveryName=entry.name;exportRecovery();}else if(i==1){host.actionSheet("Удалить резервную копию?","Это может быть единственная сохранившаяся версия файла.",new String[]{"Удалить","Отмена"},new String[]{"back","check"},x->{if(x==0){host.worker.execute(()->{boolean ok=TagRecovery.clear(entry.backup);host.runOnUiThread(()->{Toast.makeText(host,ok?"Копия удалена":"Не удалось удалить копию",0).show();});});}});}else recoveryMenu();});}
 void exportRecovery(){Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.setType("application/octet-stream");intent.addCategory(Intent.CATEGORY_OPENABLE);intent.putExtra(Intent.EXTRA_TITLE,"backup-"+recoveryName.replace('/','_'));try{host.startActivityForResult(intent,RECOVERY);}catch(Exception e){error("Экспорт недоступен",e.getMessage());}}
 static boolean hasLyrics(TagFile.Info info){
    if(info.values.containsKey("LYRICS"))return true;
    for(TagFile.Frame f:info.frames)if("LYRICS".equals(TagFile.frameKey(f)))return true;
    return false;
 }
 static boolean canWriteLyrics(TagFile.Info info,String text){
    if(!hasLyrics(info))return true;
    for(TagFile.Frame f:info.frames)if("SYLT".equals(f.id))return false;
    return LyricsPolicy.upgrade(info.values.get("LYRICS"),text);
 }
 void lyricStatus(Track track,String message){
    if(host.destroyed)return;if(host.lyricsPanel!=null)host.lyricsPanel.tagStatus(track,message);
    Toast.makeText(host,message,Toast.LENGTH_SHORT).show();
 }
 void saveLyrics(Track track,String text){saveLyrics(track,text,false);}
 void saveLyrics(Track track,String text,boolean replaceConfirmed){
    if(host.isFinishing()||host.destroyed||text.trim().isEmpty()||MurglarFeed.remote(track))return;
    if(writing||pending!=null||total>0){lyricStatus(track,"Локальная копия сохранена · редактор занят. Повтори запись через меню текста.");return;}
    // Avoid permission prompts or a full-file rewrite when nothing changed.
    host.worker.execute(()->{
        String issue=null;try(InputStream in=host.getContentResolver().openInputStream(track.uri)){
            TagFile.Info info=TagFile.inspect(in);
            if(TagFile.clean(text).equals(TagFile.clean(info.values.getOrDefault("LYRICS",""))))issue="Текст уже записан в тег";
            else if(!replaceConfirmed&&!canWriteLyrics(info,text))issue="Встроенный текст сохранён без изменений · можно заменить через меню текста";
        }catch(Exception e){issue="Текст сохранён локально · "+(e.getMessage()==null?"теги недоступны":e.getMessage());}
        final String result=issue;host.runOnUiThread(()->{
            if(host.destroyed||host.isFinishing())return;
            if(result!=null){lyricStatus(track,result);return;}
            if(writing||pending!=null||total>0){lyricStatus(track,"Локальная копия сохранена · редактор занят");return;}
            LinkedHashMap<String,String> edits=new LinkedHashMap<>();edits.put("LYRICS",text);
            Pending job=new Pending(track,edits,null);job.automatic=!replaceConfirmed;authorize(job);
        });
    });
 }
 void open(Track t){if(t==null||writing||total>0)return;Toast.makeText(host,"Чтение тегов…",0).show();host.worker.execute(()->{try(InputStream in=host.getContentResolver().openInputStream(t.uri)){TagFile.Info info=TagFile.inspect(in);String lyric=EmbeddedLyrics.read(host,t.uri);if(lyric!=null)info.values.put("LYRICS",lyric);host.runOnUiThread(()->{if(!host.destroyed)dialog(t,info);});}catch(Exception e){host.runOnUiThread(()->error("Редактор тегов",e.getMessage()));}});}
 static final class ArtDraft{TagFile.Picture picture;ImageView preview;TextView status;boolean loading;Dialog dialog;}
 void chooseArt(ArtDraft a){artDraft=a;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);host.startActivityForResult(i,PICK_ART);}
 void previewArt(ArtDraft a,byte[] bytes){if(bytes==null||bytes.length==0){a.preview.setImageDrawable(null);return;}android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>384)sample*=2;o.inJustDecodeBounds=false;o.inSampleSize=sample;a.preview.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,o));}
 void readArt(ArtDraft a,Uri uri){a.loading=true;a.status.setText("Чтение изображения…");host.worker.execute(()->{try(InputStream in=host.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Нет доступа к изображению");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1){if(out.size()+n>12*1024*1024)throw new IOException("Изображение больше 12 МБ");out.write(buf,0,n);}byte[] b=out.toByteArray();android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(b,0,b.length,o);if(o.outWidth<=0||o.outHeight<=0||o.outWidth>8192||o.outHeight>8192||!Arrays.asList("image/jpeg","image/png").contains(o.outMimeType))throw new IOException("Выбери JPEG или PNG до 8192 px");TagFile.Picture p=new TagFile.Picture(b,o.outMimeType,o.outWidth,o.outHeight,"image/png".equals(o.outMimeType)?32:24);host.runOnUiThread(()->{a.loading=false;if(host.destroyed||a.dialog==null||!a.dialog.isShowing())return;a.picture=p;previewArt(a,b);a.status.setText(p.width+" × "+p.height+" · будет записана в файл");});}catch(Exception e){host.runOnUiThread(()->{a.loading=false;a.status.setText(a.picture==null?"Обложка не изменена":"Изменение обложки подготовлено");error("Обложка не выбрана",e.getMessage());});}});}
 void dialog(Track t,TagFile.Info info){LinearLayout c=host.vertical();c.setPadding(host.dp(18),host.dp(10),host.dp(18),host.dp(16));c.setBackground(host.skin.sheet());host.add(c,host.text("Редактор тегов",25,host.fg));host.add(c,host.text(info.format+" · изменения сохраняются в самом файле",12,host.muted));host.gap(c,10);ScrollView sc=new ScrollView(host);sc.setFillViewport(false);LinearLayout rows=host.vertical();sc.addView(rows);ArtDraft art=new ArtDraft();host.add(rows,host.text("Встроенная обложка",18,host.fg));art.preview=new ImageView(host);art.preview.setScaleType(ImageView.ScaleType.FIT_CENTER);LinearLayout.LayoutParams imageLp=new LinearLayout.LayoutParams(host.dp(132),host.dp(132));imageLp.gravity=Gravity.CENTER;rows.addView(art.preview,imageLp);art.status=host.text("Текущая обложка файла",12,host.muted);host.add(rows,art.status);LinearLayout artActions=host.horizontal();host.weighted(artActions,host.button("Выбрать фото",()->chooseArt(art)));host.gap(artActions,8);host.weighted(artActions,host.button("Удалить",()->{if(art.loading)return;art.picture=new TagFile.Picture(new byte[0],"",0,0,0);previewArt(art,null);art.status.setText("Передняя обложка будет удалена");}));host.add(rows,artActions);host.add(rows,host.button("Вставить ссылку на обложку",()->host.imageLinkDialog(AlbumArtKey.key(t),null,b->stageBitmap(art,b))));if(host.coverFile(AlbumArtKey.key(t)).isFile()){host.add(rows,host.button("Записать обложку из плеера",()->readArt(art,Uri.fromFile(host.coverFile(AlbumArtKey.key(t))))));}host.gap(rows,14);host.worker.execute(()->{byte[] bytes=null;android.media.MediaMetadataRetriever mmr=new android.media.MediaMetadataRetriever();try{mmr.setDataSource(host,t.uri);bytes=mmr.getEmbeddedPicture();}catch(Exception ignored){}finally{try{mmr.release();}catch(Exception ignored){}}final byte[] current=bytes;host.runOnUiThread(()->{if(!host.destroyed&&art.picture==null&&!art.loading&&art.dialog!=null&&art.dialog.isShowing()){previewArt(art,current);art.status.setText(current==null?"Нет встроенной обложки":"Текущая встроенная обложка");}});});final LinkedHashMap<String,EditText> inputs=new LinkedHashMap<>();final LinkedHashMap<String,String> initial=new LinkedHashMap<>();for(int i=0;i<TagFile.KEYS.length;i++){String key=TagFile.KEYS[i];String value=info.values.getOrDefault(key,"");if(value.isEmpty()){if(key.equals("TITLE"))value=t.title;else if(key.equals("ARTIST"))value=t.artist;else if(key.equals("ALBUM"))value=t.album;else if(key.equals("DATE")&&t.year>0)value=""+t.year;else if(key.equals("TRACKNUMBER")&&t.trackNumber>0)value=""+t.trackNumber;}initial.put(key,value);host.add(rows,host.text(TagFile.LABELS[i],13,host.muted));EditText field=new EditText(host);field.setTypeface(FontCatalog.type(host.fontStyle,android.graphics.Typeface.NORMAL));field.setTextColor(host.fg);field.setTextSize(15);field.setHintTextColor(host.muted);field.setText(value);field.setPadding(host.dp(12),host.dp(8),host.dp(12),host.dp(8));field.setBackground(host.shape(host.panel,12));if(key.equals("LYRICS")||key.equals("COMMENT")){field.setSingleLine(false);field.setMinLines(key.equals("LYRICS")?5:2);field.setGravity(Gravity.TOP|Gravity.START);field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);field.setHorizontallyScrolling(false);}else{field.setSingleLine(true);field.setInputType(android.text.InputType.TYPE_CLASS_TEXT);}inputs.put(key,field);host.add(rows,field);host.gap(rows,10);}c.addView(sc,new LinearLayout.LayoutParams(-1,host.dp(Math.max(160,Math.min(520,host.getResources().getConfiguration().screenHeightDp-210)))));host.add(c,host.text("Аудиоданные и неизменённые теги сохраняются. Редактирование текста заменит прежний встроенный текст.",12,host.muted));rows.addView(host.button("Найти обложку в интернете",()->searchArt(t,art,inputs.get("ARTIST"),inputs.get("ALBUM"))),rows.indexOfChild(artActions)+1);
 host.gap(c,8);Dialog d=new Dialog(host);art.dialog=d;d.setOnDismissListener(x->{if(artDraft==art)artDraft=null;});LinearLayout actions=host.horizontal();host.weighted(actions,host.button("Отмена",d::dismiss));host.gap(actions,8);host.weighted(actions,host.button("Сохранить в тег",()->{LinkedHashMap<String,String> edits=new LinkedHashMap<>();for(String key:inputs.keySet()){String v=inputs.get(key).getText().toString().trim();if(!v.equals(initial.get(key).trim()))edits.put(key,v);}if(art.loading){Toast.makeText(host,"Изображение ещё загружается",0).show();return;}if(edits.isEmpty()&&art.picture==null){Toast.makeText(host,"Нет изменений",0).show();return;}if(art.picture!=null&&art.picture.bytes.length>0){albumDialog(t,art.picture,edits,d);return;}d.dismiss();new MuseDialogs.Builder(host).setTitle("Изменить музыкальный файл?").setMessage("Будет создана резервная копия, проверены аудиоданные и записаны только изменённые теги.").setNegativeButton("Отмена",null).setPositiveButton("Записать",(x,y)->authorize(new Pending(t,edits,art.picture))).show();}));host.add(c,actions);host.showStyledSheet(d,c);Window w=d.getWindow();if(w!=null)w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
 final ArrayDeque<Pending> remaining=new ArrayDeque<>();
 int total,done;
 void batch(List<Track> tracks){
    if(writing||pending!=null||tracks.isEmpty())return;
    Dialog dialog=new Dialog(host);LinearLayout root=host.vertical();root.setPadding(host.dp(18),host.dp(16),host.dp(18),host.dp(16));
    host.add(root,host.text("Общие теги · "+tracks.size(),21,host.fg));
    host.add(root,host.text("Пустые поля сохранят прежние значения. Одинаковое имя объединит треки в одной карточке.",13,host.muted));
    ScrollView scroll=new ScrollView(host);LinearLayout rows=host.vertical();scroll.addView(rows);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    Map<String,EditText> fields=new LinkedHashMap<>();
    for(int i:new int[]{1,3,2,4,5,8}){
       EditText field=host.museField();field.setSingleLine(true);field.setTextColor(host.fg);field.setHintTextColor(host.muted);field.setHint(TagFile.LABELS[i]);
       fields.put(TagFile.KEYS[i],field);host.gap(rows,8);host.add(rows,field);
       if(i==1){
           LinkedHashSet<String> names=new LinkedHashSet<>();for(Track t:tracks)names.add(t.artist);
           HorizontalScrollView bar=new HorizontalScrollView(host);LinearLayout variants=host.horizontal();bar.addView(variants);
           for(String name:names){if(variants.getChildCount()>=20)break;variants.addView(host.button(name,()->field.setText(name)));host.gap(variants,6);}
           host.add(rows,bar);
       }
    }
    host.add(root,host.button("Проверить изменения",()->{
       LinkedHashMap<String,String> edits=new LinkedHashMap<>();StringBuilder changes=new StringBuilder();
       for(String key:fields.keySet()){
           String value=fields.get(key).getText().toString().trim();if(value.isEmpty())continue;
           if(key.equals("DATE")&&!value.matches("[0-9]{4}")){fields.get(key).setError("Укажи четыре цифры");return;}
           edits.put(key,value);changes.append(fields.get(key).getHint()).append(" — ").append(value).append("\n");
       }
       if(edits.isEmpty()){Toast.makeText(host,"Заполни хотя бы одно поле",0).show();return;}
       new MuseDialogs.Builder(host).setTitle("Изменить "+host.trackCount(tracks.size())+"?").setMessage(changes+"\nФайлы будут записаны по очереди с проверкой аудио. При ошибке запись остановится. Уже сохранённые изменения останутся.")
         .setNegativeButton("Отмена",null).setPositiveButton("Записать",(d,k)->{
           dialog.dismiss();remaining.clear();done=0;total=tracks.size();
           for(Track t:tracks)remaining.add(new Pending(t,new LinkedHashMap<>(edits),null));
           grantSelection(tracks);
         }).show();
    }));
    host.showStyledSheet(dialog,root);dialog.getWindow().setLayout(-1,(int)(host.getResources().getDisplayMetrics().heightPixels*.82f));
 }
 void grantSelection(List<Track> tracks){
           Pending first=remaining.removeFirst();
           if(Build.VERSION.SDK_INT>=30&&tracks.size()>1&&tracks.size()<=2000){
               ArrayList<Uri> uris=new ArrayList<>();
               for(Track t:tracks)if("media".equals(t.uri.getAuthority()))uris.add(t.uri);
               if(uris.size()==tracks.size())try{
                   PendingIntent grant=MediaStore.createWriteRequest(host.getContentResolver(),uris);
                   pending=first;
                   host.startIntentSenderForResult(grant.getIntentSender(),PERMISSION,null,0,0,0);
                   return;
               }catch(Exception ignored){pending=null;}
           }
           authorize(first);
 }
 void offerAlbum(String key,android.graphics.Bitmap art){
    if(!key.startsWith("album:")||art==null||host.destroyed)return;
    Track first=host.service==null?null:host.service.current();
    if(first==null||!key.equals(AlbumArtKey.key(first))){
       first=null;
       for(Track t:host.tracks)if(key.equals(AlbumArtKey.key(t))){first=t;break;}
    }
    if(first==null||MurglarFeed.remote(first))return;
    Track seed=first;
    host.worker.execute(()->{
       try{
           ByteArrayOutputStream bytes=new ByteArrayOutputStream();
           if(!art.compress(android.graphics.Bitmap.CompressFormat.JPEG,93,bytes)||bytes.size()>12*1024*1024)throw new IOException();
           TagFile.Picture image=new TagFile.Picture(bytes.toByteArray(),"image/jpeg",art.getWidth(),art.getHeight(),24);
           host.runOnUiThread(()->{if(!host.destroyed)albumDialog(seed,image,new LinkedHashMap<>(),null);});
       }catch(Exception e){host.runOnUiThread(()->error("Обложка","Не удалось подготовить изображение для тегов"));}
    });
 }
 void albumDialog(Track seed,TagFile.Picture image,LinkedHashMap<String,String> edits,Dialog editor){
    Dialog sheet=new Dialog(host);
    LinearLayout root=host.vertical();root.setPadding(host.dp(18),host.dp(14),host.dp(18),host.dp(12));
    String album=edits.getOrDefault("ALBUM",seed.album).trim();
    host.add(root,host.text("Обложка в тегах",22,host.fg));
    host.add(root,host.text(album,16,host.accent));
    ImageView cover=new ImageView(host);cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
    root.addView(cover,-1,host.dp(104));previewArtImage(cover,image);
    ArrayList<Track> group=new ArrayList<>();group.add(seed);
    boolean named=!album.isEmpty()&&!album.equalsIgnoreCase("Неизвестный альбом")&&!album.equalsIgnoreCase("<unknown>");
    if(named)for(Track row:host.tracks)if(row.id!=seed.id&&!MurglarFeed.remote(row)&&album.equalsIgnoreCase(row.album.trim()))group.add(row);
    host.add(root,host.text("В остальные файлы запишется только обложка. Проверь одноимённые альбомы.",13,host.muted));
    ScrollView sc=new ScrollView(host);LinearLayout rows=host.vertical();sc.addView(rows);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
    ArrayList<CheckBox> marks=new ArrayList<>();
    TextView all=host.button("Выбрать все",()->{for(CheckBox box:marks)box.setChecked(true);});
    if(group.size()>1)host.add(rows,all);
    LinearLayout actions=host.horizontal();host.weighted(actions,host.button("Отмена",sheet::dismiss));host.gap(actions,8);
    TextView save=host.button("Записать",()->{
       if(writing||pending!=null||total>0){Toast.makeText(host,"Дождись завершения записи",0).show();return;}
       ArrayList<Track> selected=new ArrayList<>();
       for(int i=0;i<marks.size();i++)if(marks.get(i).isChecked())selected.add(group.get(i));
       if(selected.isEmpty())return;
       sheet.dismiss();if(editor!=null)editor.dismiss();
       remaining.clear();done=0;total=selected.size();
       for(Track t:selected)remaining.add(new Pending(t,t==seed?edits:new LinkedHashMap<>(),image));
       grantSelection(selected);
    });
    host.weighted(actions,save);host.add(root,actions);
    Runnable recount=()->{int n=0;for(CheckBox box:marks)if(box.isChecked())n++;save.setText("Записать · "+n);};
    for(Track row:group){
       CheckBox box=new CheckBox(host);box.setText(row.title+"\n"+row.artist);box.setTextColor(host.fg);
       box.setMinimumHeight(host.dp(52));box.setChecked(row==seed||row.artist.trim().equalsIgnoreCase(seed.artist.trim())||
           (seed.albumId>0&&seed.albumId==row.albumId&&album.equalsIgnoreCase(seed.album)));
       if(row==seed)box.setEnabled(false);
       marks.add(box);box.setOnCheckedChangeListener((v,on)->recount.run());host.add(rows,box);
    }
    recount.run();host.showStyledSheet(sheet,root);
    sheet.getWindow().setLayout(-1,(int)(host.getResources().getDisplayMetrics().heightPixels*.83f));
 }
 void previewArtImage(ImageView target,TagFile.Picture picture){
    android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inSampleSize=1;
    while(Math.max(picture.width,picture.height)/o.inSampleSize>512)o.inSampleSize*=2;
    target.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(picture.bytes,0,picture.bytes.length,o));
 }
 void endBatch(){
    if(total==0)return;
    String result="Записано файлов: "+done+" из "+total;
    remaining.clear();total=done=0;host.parkedFolders.clear();host.endSelection();host.build();
    Toast.makeText(host,result,Toast.LENGTH_LONG).show();
 }
 void searchArt(Track t,ArtDraft a,EditText artist,EditText album){
    if(a.loading)return;
    if(!TsunaCatalog.enabled(host)){a.status.setText("Сетевой поиск отключён");return;}
    host.artChooser(AlbumArtKey.key(t),"album",(artist.getText()+" "+album.getText()).trim(),bitmap->stageBitmap(a,bitmap));
 }
 void stageBitmap(ArtDraft a,android.graphics.Bitmap bitmap){
       a.loading=true;a.status.setText("Подготовка обложки…");
       host.worker.execute(()->{
          try{
             ByteArrayOutputStream out=new ByteArrayOutputStream();
             if(!bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,94,out)||out.size()>12*1024*1024)throw new IOException();
             byte[] bytes=out.toByteArray();TagFile.Picture picture=new TagFile.Picture(bytes,"image/jpeg",bitmap.getWidth(),bitmap.getHeight(),24);
             host.runOnUiThread(()->{
                a.loading=false;if(host.destroyed||!a.dialog.isShowing())return;
                a.picture=picture;previewArt(a,bytes);a.status.setText(picture.width+" × "+picture.height+" · нажми «Сохранить в тег»");
             });
          }catch(Exception e){host.runOnUiThread(()->{a.loading=false;a.status.setText("Попробуй другую обложку");});}
       });
 }
 void authorize(Pending p){if(writing)return;try(ParcelFileDescriptor fd=host.getContentResolver().openFileDescriptor(p.track.uri,"rw")){if(fd==null)throw new IOException("Файл недоступен для записи");}catch(android.app.RecoverableSecurityException e){if(Build.VERSION.SDK_INT>=29){pending=p;try{host.startIntentSenderForResult(e.getUserAction().getActionIntent().getIntentSender(),PERMISSION,null,0,0,0);return;}catch(Exception ignored){pending=null;}}endBatch();error("Доступ к файлу","Android не разрешил запись.");return;}catch(SecurityException e){if(Build.VERSION.SDK_INT>=30&&"media".equals(p.track.uri.getAuthority())){pending=p;try{PendingIntent grant=MediaStore.createWriteRequest(host.getContentResolver(),Collections.singletonList(p.track.uri));host.startIntentSenderForResult(grant.getIntentSender(),PERMISSION,null,0,0,0);return;}catch(Exception ignored){pending=null;}}if(Build.VERSION.SDK_INT<=28&&host.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){pending=p;host.requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},LEGACY);return;}endBatch();new MuseDialogs.Builder(host).setTitle("Папка доступна только для чтения").setMessage("Выбери папку музыки заново с разрешением на запись или открой индексированную медиатеку. Файл не изменён.").setPositiveButton("Выбрать папку",(d,i)->host.chooseRoot()).setNegativeButton("Закрыть",null).show();return;}catch(Exception e){endBatch();error("Файл не изменён",e.getMessage());return;}write(p);}
 boolean result(int request,int result,Intent data){if(request==PICK_ART){ArtDraft a=artDraft;artDraft=null;if(a!=null&&result==Activity.RESULT_OK&&data!=null&&data.getData()!=null&&a.dialog.isShowing())readArt(a,data.getData());return true;}if(request==PERMISSION){Pending p=pending;pending=null;if(result==Activity.RESULT_OK&&p!=null)write(p);else{endBatch();Toast.makeText(host,"Запись отменена",0).show();}return true;}if(request==RECOVERY){File f=recovery;recovery=null;if(result==Activity.RESULT_OK&&data!=null&&data.getData()!=null&&f!=null){Uri uri=data.getData();host.worker.execute(()->{try(InputStream in=new FileInputStream(f);OutputStream out=host.getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException();TagFile.copy(in,out);host.runOnUiThread(()->Toast.makeText(host,"Резервная копия экспортирована",0).show());}catch(Exception e){host.runOnUiThread(()->error("Экспорт не удался",e.getMessage()));}});}return true;}return false;}
 boolean permission(int r,int[] grants){if(r!=LEGACY)return false;Pending p=pending;pending=null;if(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED&&p!=null)authorize(p);else{endBatch();Toast.makeText(host,"Запись отменена",0).show();}return true;}
 long size(Uri uri){try(android.database.Cursor c=host.getContentResolver().query(uri,new String[]{OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()&&!c.isNull(0))return c.getLong(0);}catch(Exception ignored){}return -1;}
 String name(Uri uri){try(android.database.Cursor c=host.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()&&!c.isNull(0))return c.getString(0);}catch(Exception ignored){}return "audio-backup";}
 byte[] hash(Uri uri)throws Exception{try(InputStream in=host.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Файл недоступен");return TagFile.hash(in);}}
 void replace(Uri uri,File source)throws Exception{try(InputStream in=new FileInputStream(source);OutputStream out=host.getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Нет доступа к записи");TagFile.copy(in,out);out.flush();}if(!Arrays.equals(TagFile.fileHash(source,0),hash(uri)))throw new IOException("Проверка записанного файла не пройдена");}
 void write(Pending p){if(writing)return;writing=true;PlayerService service=host.service;boolean current=service!=null&&service.current()!=null&&service.current().id==p.track.id;int position=current?service.position():0;boolean wasPlaying=current&&(service.isPlaying()||service.playWhenReady);if(service!=null){service.editingTrackId=p.track.id;service.cancelPrepared();if(current){service.pause();service.releasePlayer();}}Dialog progress=MuseDialogs.progress(host,"Сохранение тегов","Резервная копия, запись тегов и проверка аудио…");
 host.worker.execute(()->{File backup=null,modified=null;boolean touched=false,success=false;String failure="";TagFile.Info info=null;File retained=null;String filename=name(p.track.uri);try{File dir=new File(host.getFilesDir(),"tag-recovery");if(!dir.exists()&&!dir.mkdirs())throw new IOException("Нет папки резервных копий");long bytes=size(p.track.uri);if(bytes>0&&dir.getUsableSpace()<bytes*3+16*1024*1024)throw new IOException("Недостаточно места для двух копий файла");backup=File.createTempFile("audio-", ".backup",dir);modified=File.createTempFile("audio-", ".edited",host.getCacheDir());try(InputStream in=host.getContentResolver().openInputStream(p.track.uri);FileOutputStream out=new FileOutputStream(backup)){if(in==null)throw new IOException("Файл недоступен");TagFile.copy(in,out);out.getFD().sync();}if(bytes>0&&backup.length()!=bytes)throw new IOException("Размер исходного файла изменился");if(p.automatic&&!canWriteLyrics(TagFile.inspect(backup),p.edits.get("LYRICS")))throw new IOException("В файле уже есть текст. Он сохранён без изменений.");
 info=TagFile.rewrite(backup,modified,p.edits,p.picture);if(!Arrays.equals(TagFile.fileHash(backup,0),hash(p.track.uri)))throw new IOException("Исходный файл изменился во время подготовки");if(Thread.currentThread().isInterrupted())throw new IOException("Операция отменена до записи");TagRecovery.begin(backup,filename,p.track.uri.toString());touched=true;replace(p.track.uri,modified);success=true;}catch(Exception e){failure=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();if(touched&&backup!=null){try{replace(p.track.uri,backup);failure+=". Исходный файл восстановлен.";}catch(Exception restore){retained=backup;failure+=". Не удалось восстановить оригинал автоматически. Резервная копия сохранена." ;}}}finally{if(modified!=null)modified.delete();if(backup!=null&&retained==null&&!TagRecovery.clear(backup))retained=backup;}
 final TagFile.Info saved=info;final boolean ok=success;final String message=failure;final File rescue=retained;host.runOnUiThread(()->{writing=false;try{progress.dismiss();}catch(Exception ignored){}if(service!=null){service.editingTrackId=-1;}if(ok){if(p.picture!=null){host.artCache.remove(p.track.id);host.thumbCache.remove(p.track.id);host.noThumbs.remove(p.track.id);host.missingArtwork.remove(p.track.id);if(service!=null)service.invalidateSessionArt();}Track changed=updated(p.track,p.edits,saved);if(service!=null){for(int i=0;i<service.queue.size();i++)if(service.queue.get(i).id==p.track.id)service.queue.set(i,changed);service.queueRevision++;service.saveQueue();}for(int i=0;i<host.tracks.size();i++)if(host.tracks.get(i).id==p.track.id)host.tracks.set(i,changed);CatalogStore.save(host,host.musicRoot,host.treeUri,new ArrayList<>(host.tracks));/* Keep the verified local lyric as a fallback. */try(android.database.Cursor c=host.getContentResolver().query(p.track.uri,new String[]{MediaStore.Audio.Media.DATA},null,null,null)){if(c!=null&&c.moveToFirst()&&!c.isNull(0))android.media.MediaScannerConnection.scanFile(host,new String[]{c.getString(0)},null,null);}catch(Exception ignored){}}
 if(service!=null){if(current&&service.current()!=null&&service.current().id==p.track.id)service.openInternal(service.index,wasPlaying,position);else{service.publish();service.prepareNext();}}
 if(host.destroyed)return;
 if(total>0){
    if(ok)done++;
    if(ok&&!remaining.isEmpty()){authorize(remaining.removeFirst());return;}
    host.shownId=-2;host.miniId=-2;endBatch();if(ok)return;
 }
 if(ok&&p.picture==null&&p.edits.size()==1&&p.edits.containsKey("LYRICS")){lyricStatus(p.track,"Текст записан в тег · аудиоданные проверены");return;}
 if(ok){host.shownId=-2;host.miniId=-2;host.build();Toast.makeText(host,"Теги записаны. Аудиоданные проверены.",Toast.LENGTH_LONG).show();}else if(rescue!=null){recovery=rescue;recoveryName=filename;host.actionSheet("Ошибка записи",message,new String[]{"Экспорт копии","Закрыть"},new String[]{"folder","back"},i->{if(i==0)exportRecovery();});}else error("Файл не изменён",message);});});
 }
 static Track updated(Track t,Map<String,String> e,TagFile.Info saved){String title=e.containsKey("TITLE")?e.get("TITLE"):t.title,artist=e.containsKey("ARTIST")?e.get("ARTIST"):t.artist,album=e.containsKey("ALBUM")?e.get("ALBUM"):t.album;int year=e.containsKey("DATE")?number(e.get("DATE")):t.year,track=e.containsKey("TRACKNUMBER")?number(e.get("TRACKNUMBER")):t.trackNumber;return new Track(t.id,t.duration,t.albumId,title.isEmpty()?t.title:title,artist.isEmpty()?"Неизвестный артист":artist,album.isEmpty()?"Неизвестный альбом":album,t.uri,t.folder,year,track,t.addedAt,t.fileName,e.containsKey("GENRE")?e.get("GENRE"):t.genre,t.mime);}
 static int number(String s){try{java.util.regex.Matcher m=java.util.regex.Pattern.compile("^\\d+").matcher(s);return m.find()?Integer.parseInt(m.group()):0;}catch(Exception e){return 0;}}
 void error(String title,String message){if(!host.destroyed)new MuseDialogs.Builder(host).setTitle(title).setMessage(message==null?"Операция не выполнена":message).setPositiveButton("Закрыть",null).show();}
}
