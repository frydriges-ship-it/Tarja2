package com.tarjamp.music;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.widget.*;
import java.util.*;

/** User-initiated file removal and a conservative metadata duplicate finder. */
final class NextLibrary {
    static final int DELETE_REQUEST=1761,DELETE_RETRY=1762;
    final MainActivity host;
    Track pending;
    NextLibrary(MainActivity host){this.host=host;}
    void confirm(Track t){
        if(t==null||MurglarFeed.remote(t)){Toast.makeText(host,"Удаление доступно только для локального файла",0).show();return;}
        new MuseDialogs.Builder(host).setTitle("Удалить аудиофайл?").setMessage(t.title+"\n"+t.artist+"\n"+t.folder+"/"+t.fileName+"\n\nФайл будет удалён с устройства, не только из очереди.").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,i)->delete(t,true)).show();
    }
    void delete(Track t,boolean ask){
        if(pending!=null){Toast.makeText(host,"Завершите предыдущее удаление",0).show();return;}
        Uri uri=t.uri;pending=t;
        if(Build.VERSION.SDK_INT>=30&&"media".equals(uri.getAuthority())&&ask){
            try{PendingIntent intent=MediaStore.createDeleteRequest(host.getContentResolver(),Collections.singletonList(uri));host.startIntentSenderForResult(intent.getIntentSender(),DELETE_REQUEST,null,0,0,0);return;}
            catch(Exception ignored){} // Owned files and document providers can support direct deletion.
        }
        try{
            boolean deleted;
            if(DocumentsContract.isDocumentUri(host,uri))deleted=DocumentsContract.deleteDocument(host.getContentResolver(),uri);
            else if("file".equals(uri.getScheme()))deleted=new java.io.File(uri.getPath()).delete();
            else deleted=host.getContentResolver().delete(uri,null,null)>0;
            finish(deleted);
        }catch(SecurityException ex){
            if(Build.VERSION.SDK_INT>=29&&ask&&ex instanceof RecoverableSecurityException){
                try{host.startIntentSenderForResult(((RecoverableSecurityException)ex).getUserAction().getActionIntent().getIntentSender(),DELETE_RETRY,null,0,0,0);return;}catch(Exception ignored){}
            }
            finish(false);
        }catch(Exception e){finish(false);}
    }
    boolean result(int request,int result){
        if(request!=DELETE_REQUEST&&request!=DELETE_RETRY)return false;
        Track t=pending;if(t==null)return true;
        if(result!=Activity.RESULT_OK){pending=null;return true;}
        if(request==DELETE_RETRY){pending=null;delete(t,false);}else finish(true);
        return true;
    }
    void finish(boolean deleted){
        Track t=pending;pending=null;if(t==null)return;
        if(!deleted){Toast.makeText(host,"Файл не удалён: доступ к хранилищу ограничен",Toast.LENGTH_LONG).show();return;}
        host.tracks.removeIf(x->x.uri.equals(t.uri));
        if(host.service!=null)host.service.removeFile(t);
        host.parkedFolders.clear();host.renderLibrary();host.updateCollectionCounts();host.refresh();host.requestLibrary();
        Toast.makeText(host,"Файл удалён",Toast.LENGTH_SHORT).show();
    }
    void duplicates(){
        ArrayList<Track> snapshot=new ArrayList<>(host.tracks);
        ProgressDialog status=new ProgressDialog(host);status.setMessage("Сравнение названий, исполнителей и длительности…");status.setCancelable(true);status.show();
        host.coverWorker.execute(()->{
            LinkedHashMap<String,ArrayList<Track>> buckets=new LinkedHashMap<>();
            for(Track t:snapshot){String key=DuplicatePolicy.key(t.artist,t.title);if(!key.isEmpty())buckets.computeIfAbsent(key,k->new ArrayList<>()).add(t);}
            ArrayList<ArrayList<Track>> groups=new ArrayList<>();
            for(ArrayList<Track> b:buckets.values()){
                b.sort(Comparator.comparingLong(t->t.duration));ArrayList<Track> group=new ArrayList<>();
                for(Track t:b){if(!group.isEmpty()&&!DuplicatePolicy.similar(group.get(0).duration,t.duration)){if(group.size()>1)groups.add(group);group=new ArrayList<>();}if(group.stream().noneMatch(x->x.uri.equals(t.uri)))group.add(t);}
                if(group.size()>1)groups.add(group);
            }
            groups.sort(Comparator.comparing(g->g.get(0).artist+" "+g.get(0).title,String.CASE_INSENSITIVE_ORDER));
            host.runOnUiThread(()->{if(host.destroyed||!status.isShowing())return;status.dismiss();showDuplicates(groups);});
        });
    }
    void showDuplicates(ArrayList<ArrayList<Track>> groups){
        if(groups.isEmpty()){new MuseDialogs.Builder(host).setTitle("Дубликаты не найдены").setMessage("Сравнивались артист, название и длительность. Разные версии аудио не удалялись.").setPositiveButton("Закрыть",null).show();return;}
        Dialog dialog=new Dialog(host);LinearLayout content=host.vertical();content.setPadding(host.dp(16),host.dp(11),host.dp(16),host.dp(14));content.setBackground(host.skin.sheet());
        host.add(content,host.text("Возможные дубликаты · "+groups.size(),20,host.fg));host.add(content,host.text("Совпадение тегов и длительности не гарантирует идентичность звука. Выберите файл вручную.",12,host.muted));host.gap(content,10);
        ScrollView scroll=new ScrollView(host);LinearLayout rows=host.vertical();scroll.addView(rows);
        for(ArrayList<Track> group:groups)host.add(rows,host.button(group.get(0).artist+" — "+group.get(0).title+"  ·  "+group.size(),()->{dialog.dismiss();showGroup(group);}));
        content.addView(scroll,new LinearLayout.LayoutParams(-1,Math.min(host.dp(500),host.getResources().getDisplayMetrics().heightPixels/2)));host.gap(content,8);host.add(content,host.button("Закрыть",dialog::dismiss));host.showStyledSheet(dialog,content);
    }
    void showGroup(List<Track> group){
        ArrayList<Track> present=new ArrayList<>();for(Track t:group)if(host.tracks.stream().anyMatch(x->x.uri.equals(t.uri)))present.add(t);
        String[] choices=new String[present.size()];for(int i=0;i<choices.length;i++){Track t=present.get(i);choices[i]=t.formatName()+" · "+host.format(t.duration)+"\n"+t.folder+"/"+t.fileName;}
        new MuseDialogs.Builder(host).setTitle(group.get(0).title).setItems(choices,(d,i)->{Track t=present.get(i);host.actionSheet(t.title,t.folder,new String[]{"Прослушать","Информация","Удалить этот файл"},new String[]{"play","info","trash"},j->{if(j==0){host.playFromList(Collections.singletonList(t),0,false);host.go("player");}else if(j==1)host.showTrackDetails(t);else confirm(t);});}).setNegativeButton("Закрыть",null).show();
    }
}
