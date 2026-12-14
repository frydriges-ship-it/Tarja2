package com.tarjamp.music;

import android.app.Dialog;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.DocumentsContract;
import android.widget.*;
import java.util.*;
import org.json.JSONObject;

/** Read one user-selected DocumentsProvider directory at a time, never stream while browsing. */
final class ServiceLibrary {
    final MainActivity h;
    final LinearLayout list;
    final Dialog dialog;
    final ArrayDeque<Node> stack=new ArrayDeque<>();
    CancellationSignal active;
    static final class Node {
        final Uri tree;
        final String id,name;
        final boolean directory;
        Node(Uri t,String i,String n,boolean d){tree=t;id=i;name=n;directory=d;}
    }
    static void show(MainActivity h){new ServiceLibrary(h);}
    ServiceLibrary(MainActivity host){
        h=host;
        LinearLayout c=h.vertical();
        c.setPadding(h.dp(16),h.dp(12),h.dp(16),h.dp(10));
        h.add(c,h.text("Murglar",23,h.fg));
        list=h.vertical();h.add(c,list);
        dialog=h.showControls(c);
        dialog.setOnDismissListener(d->cancel());
        dialog.setOnKeyListener((d,key,e)->{
            if(key!=android.view.KeyEvent.KEYCODE_BACK||stack.isEmpty())return false;
            if(e.getAction()==android.view.KeyEvent.ACTION_UP)back();
            return true;
        });
        roots();
    }
    void cancel(){if(active!=null)active.cancel();active=null;}
    void back(){stack.pop();if(stack.isEmpty())roots();else load(stack.peek());}
    void roots(){
        cancel();list.removeAllViews();
        if(!TsunaCatalog.enabled(h)){
            h.add(list,h.text("Доступ к музыке из интернета отключён",15,h.muted));
            h.add(list,h.button("Включить",()->{TsunaCatalog.setEnabled(h,true);roots();}));
            return;
        }
        h.add(list,h.text("В меню «Файлы» выбери Яндекс Музыку, Deezer или VK со значком Murglar. Разреши доступ к папке каждого сервиса отдельно.",14,h.muted));
        h.add(list,h.button("Подключить сервис",()->{dialog.dismiss();MurglarFeed.pick(h,2);}));
        for(String raw:MurglarFeed.artistSources(h)){
            Uri tree=Uri.parse(raw);
            if(!DocumentsContract.isTreeUri(tree)||!MurglarFeed.AUTHORITY.equals(tree.getAuthority()))continue;
            String id=DocumentsContract.getTreeDocumentId(tree);
            TextView title=h.text(MurglarFeed.sourceName(h,raw),16,h.fg);
            title.setMinHeight(h.dp(52));title.setGravity(android.view.Gravity.CENTER_VERTICAL);
            MurglarFeed.resolveName(h,raw,title);
            title.setOnClickListener(v->enter(new Node(tree,id,title.getText().toString(),true)));
            h.add(list,title);
        }
        h.add(list,h.button("Управление источниками",()->{dialog.dismiss();MurglarFeed.settings(h);}));
    }
    void enter(Node n){stack.push(n);load(n);}
    void load(Node n){load(n,0);}
    void load(Node n,int attempt){
        cancel();list.removeAllViews();
        h.add(list,h.settingsLink("back",n.name,"На уровень выше",this::back));
        TextView status=h.text("Читаем папку…",14,h.muted);
        h.add(list,status);
        CancellationSignal signal=new CancellationSignal();active=signal;
        MurglarFeed.IO.execute(()->{
            ArrayList<Node> nodes=new ArrayList<>();
            String error="";boolean pending=false;boolean denied=false;
            try(Cursor c=MurglarFeed.metadataCursor(h,DocumentsContract.buildChildDocumentsUriUsingTree(n.tree,n.id),signal)){
                if(c==null)throw new IllegalStateException();
                pending=c.getExtras().getBoolean(DocumentsContract.EXTRA_LOADING,false);
                String reason=c.getExtras().getString(DocumentsContract.EXTRA_ERROR);
                if(reason!=null&&!reason.isEmpty())error=reason;
                while(c.moveToNext()){
                    signal.throwIfCanceled();
                    String id=MurglarFeed.field(c,"document_id"),mime=MurglarFeed.field(c,"mime_type");
                    boolean dir=DocumentsContract.Document.MIME_TYPE_DIR.equals(mime);
                    if(id.isEmpty()||(!dir&&!mime.startsWith("audio/")&&mime.startsWith("image/")))continue;
                    String name=MurglarFeed.field(c,"_display_name","title");
                    nodes.add(new Node(n.tree,id,name,dir));
                }
            }catch(SecurityException ex){denied=true;error="Нет доступа. Подключи папку заново.";}
            catch(RuntimeException ex){error="Murglar не вернул данные. Проверь вход в сервис и повтори.";}
            String result=error;
            boolean reconnect=denied;
            boolean again=pending&&attempt<5&&error.isEmpty()&&nodes.isEmpty();
            h.runOnUiThread(()->{
                if(signal!=active||h.destroyed||!dialog.isShowing())return;
                if(again){
                    status.setText("Сервис загружает список…");
                    status.postDelayed(()->{
                        if(signal==active&&!h.destroyed&&dialog.isShowing())load(n,attempt+1);
                    },500L*(attempt+1));
                    return;
                }
                if(reconnect){
                    status.setText(result);
                    h.add(list,h.button("Обновить доступ",()->{dialog.dismiss();MurglarFeed.pick(h,2);}));
                    return;
                }
                status.setText(!result.isEmpty()?result:nodes.isEmpty()?"Папка пуста":"Элементов · "+nodes.size());
                if(nodes.isEmpty())h.add(list,h.button("Повторить",()->load(n)));
                else page(nodes,0);
            });
        });
    }
    void page(List<Node> items,int start){
        int end=Math.min(items.size(),start+25);
        for(Node n:items.subList(start,end)){
            if(n.directory)h.add(list,h.settingsLink("folder",n.name,"Открыть",()->enter(n)));
            else h.add(list,h.settingsLink("play",MurglarFeed.cleanName(n.name),"Фрагмент · 30 с",()->{
                Uri uri=DocumentsContract.buildDocumentUriUsingTree(n.tree,n.id);
                sample(h,uri,n.name);
            }));
        }
        if(end<items.size()){
            Button more=new Button(h);more.setText("Показать ещё");
            more.setOnClickListener(v->{list.removeView(v);page(items,end);});h.add(list,more);
        }
    }
    static void sample(MainActivity h,Uri uri,String name){
        try{LocalSample.show(h,new JSONObject().put("title",name).put("uri",uri.toString()));}
        catch(org.json.JSONException ignored){}
    }
}
