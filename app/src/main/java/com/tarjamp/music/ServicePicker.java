package com.tarjamp.music;

import android.app.Dialog;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.DocumentsContract;
import android.widget.*;
import java.util.*;

final class ServicePicker {
    static void find(MainActivity h,String artist,String name){
        List<String> services=MurglarFeed.artistSources(h);
        String query=artist+" "+name;
        if(!TsunaCatalog.enabled(h)||services.isEmpty()){
            ServiceLibrary.show(h);
            return;
        }
        LinearLayout c=h.vertical();
        c.setPadding(h.dp(16),h.dp(14),h.dp(16),h.dp(12));
        h.add(c,h.text(name,21,h.fg));
        h.add(c,h.text(artist,14,h.muted));
        h.gap(c,14);
        LinearLayout rows=h.vertical();h.add(c,rows);
        ArrayList<CancellationSignal> signals=new ArrayList<>();
        Dialog dialog=h.showControls(c);
        dialog.setOnDismissListener(d->{for(CancellationSignal signal:signals)signal.cancel();});
        String preferred=MurglarFeed.prefs(h).getString("preferredRoot","");
        services.sort(Comparator.comparingInt(s->s.equals(preferred)?0:1));
        for(String service:services){
            Uri tree=Uri.parse(service);
            if(!MurglarFeed.AUTHORITY.equals(tree.getAuthority()))continue;
            String label=MurglarFeed.sourceName(h,service);
            LinearLayout section=h.vertical();
            h.add(rows,section);
            h.add(section,h.text(label+" · поиск…",14,h.muted));
            CancellationSignal signal=new CancellationSignal();
            signals.add(signal);
            MurglarFeed.IO.execute(()->{
                Uri match=lookup(h,tree,artist,name,signal);
                h.runOnUiThread(()->{
                    if(signal.isCanceled()||!dialog.isShowing()||h.destroyed)return;
                    section.removeAllViews();
                    if(match==null)h.add(section,h.text(label+" · совпадений нет",14,h.muted));
                    else {
                        h.add(section,h.settingsLink("play",label,"Послушать 30 секунд",()->ServiceLibrary.sample(h,match,query)));
                        h.add(section,h.settingsLink("search","Открыть в Murglar",label,()->{
                        dialog.dismiss();
                        MurglarFeed.prefs(h).edit().putString("preferredRoot",service).apply();
                        open(h,match,query);
                    }));}
                });
            });
        }
        h.add(rows,h.button("Папки Murglar",()->{dialog.dismiss();ServiceLibrary.show(h);}));
        h.add(rows,h.button("Поиск по названию",()->{dialog.dismiss();MurglarFeed.searchSource(h,query);}));
    }
    private static Uri lookup(MainActivity h,Uri tree,String artist,String name,CancellationSignal signal){
        try{
            String root=DocumentsContract.getTreeDocumentId(tree);
            // Tree access can be granted even when a provider denies global searches.
            try(Cursor c=MurglarFeed.metadataCursor(h,DocumentsContract.buildChildDocumentsUriUsingTree(tree,root),signal)){
                while(c!=null&&c.moveToNext()){
                    signal.throwIfCanceled();
                    if(DocumentsContract.Document.MIME_TYPE_DIR.equals(MurglarFeed.field(c,"mime_type")))continue;
                    String[] parts=MurglarFeed.splitCredit(MurglarFeed.cleanName(MurglarFeed.field(c,"_display_name")));
                    String credit=MurglarFeed.field(c,"artist"),title=MurglarFeed.field(c,"title");
                    if(MurglarFeed.matchesArtist(credit.isEmpty()?parts[0]:credit,artist)&&TsunaCatalog.songTitle(title.isEmpty()?parts[1]:title).equals(TsunaCatalog.songTitle(name)))
                        return DocumentsContract.buildDocumentUriUsingTree(tree,MurglarFeed.field(c,"document_id"));
                }
            }catch(RuntimeException ignored){signal.throwIfCanceled();}
            Uri search=DocumentsContract.buildSearchDocumentsUri(MurglarFeed.AUTHORITY,root,artist+" "+name);
            try(Cursor c=MurglarFeed.metadataCursor(h,search,signal)){
                for(int i=0;c!=null&&i<70&&c.moveToNext();i++){
                    signal.throwIfCanceled();
                    String id=MurglarFeed.field(c,"document_id");
                    if(id.isEmpty()||DocumentsContract.Document.MIME_TYPE_DIR.equals(MurglarFeed.field(c,"mime_type")))continue;
                    String credit=MurglarFeed.field(c,"artist"),title=MurglarFeed.field(c,"title");
                    String[] parts=MurglarFeed.splitCredit(MurglarFeed.cleanName(MurglarFeed.field(c,"_display_name")));
                    if(credit.isEmpty())credit=parts[0];
                    if(title.isEmpty())title=parts[1];
                    if(MurglarFeed.matchesArtist(credit,artist)&&TsunaCatalog.songTitle(title).equals(TsunaCatalog.songTitle(name)))
                        return DocumentsContract.buildDocumentUriUsingTree(tree,id);
                }
            }
        }catch(RuntimeException ignored){}
        return null;
    }
    static void open(MainActivity h,Uri uri,String query){
        if(MurglarFeed.AUTHORITY.equals(uri.getAuthority()))try{
            android.content.pm.ProviderInfo provider=h.getPackageManager().resolveContentProvider(uri.getAuthority(),0);
            if(provider!=null){
                h.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"audio/*").setPackage(provider.packageName));
                return;
            }
        }catch(RuntimeException ignored){}
        MurglarFeed.searchSource(h,query);
    }
}
