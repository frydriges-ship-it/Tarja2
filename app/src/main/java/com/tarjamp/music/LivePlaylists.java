package com.tarjamp.music;
import android.app.Dialog;
import android.widget.*;
import java.util.*;

/** Persistent sources, not a copied snapshot. Membership is rematerialized after catalog updates. */
final class LivePlaylists {
    static String pref(String name){return "live-sources:"+name;}
    static boolean exists(MainActivity h,String name){return h.prefs.contains(pref(name));}
    static void refresh(MainActivity h,String name){
        if(h.loading)return;
        Set<String> rules=h.prefs.getStringSet(pref(name),Collections.emptySet());LinkedHashSet<String> ids=new LinkedHashSet<>();
        HashSet<String> artists=new HashSet<>();ArrayList<String> folders=new ArrayList<>();
        for(String rule:rules){if(rule.startsWith("artist:"))artists.add(WaveSelection.artistKey(rule.substring(7)));else if(rule.startsWith("folder:"))folders.add(rule.substring(7));}
        for(Track t:h.tracks){boolean matched=artists.contains(WaveSelection.artistKey(t.artist));if(!matched)for(String folder:folders)if(DuplicatePolicy.under(t.folder,folder)){matched=true;break;}if(matched)ids.add(Long.toString(t.id));}
        if(!ids.equals(h.playlists.get(name)))PlaylistFiles.persist(h,name,ids);
    }
    static void choose(MainActivity h,String source){
        if(source==null||source.length()<8){Toast.makeText(h,"Откройте папку или артиста",0).show();return;}
        ArrayList<String> names=new ArrayList<>();for(String n:h.playlists.keySet())if(exists(h,n))names.add(n);names.add("+ Новый автообновляемый плейлист");
        new MuseDialogs.Builder(h).setTitle("Добавить источник").setItems(names.toArray(new String[0]),(d,i)->{if(i==names.size()-1)create(h,source);else add(h,names.get(i),source);}).setNegativeButton("Отмена",null).show();
    }
    static void create(MainActivity h,String source){
        Dialog d=new Dialog(h);LinearLayout box=h.vertical();box.setPadding(h.dp(18),h.dp(16),h.dp(18),h.dp(16));box.setBackground(h.skin.sheet());h.add(box,h.text("Автообновляемый плейлист",20,h.fg));h.add(box,h.text("Новые треки источника появятся автоматически после обновления медиатеки.",13,h.muted));
        EditText field=h.museField();field.setSingleLine(true);field.setHint("Название");h.add(box,field);h.gap(box,7);h.add(box,h.button("Создать",()->{String n=field.getText().toString().trim();if(n.isEmpty()||h.playlists.containsKey(n)){Toast.makeText(h,"Нужно уникальное название",0).show();return;}PlaylistFiles.persist(h,n,Collections.emptyList());add(h,n,source);d.dismiss();}));h.showStyledSheet(d,box);
    }
    static void add(MainActivity h,String name,String source){
        Set<String> next=new LinkedHashSet<>(h.prefs.getStringSet(pref(name),Collections.emptySet()));next.add(source);h.prefs.edit().putStringSet(pref(name),next).apply();refresh(h,name);h.updateCollectionCounts();h.renderLibrary();Toast.makeText(h,"Источник добавлен: "+name,0).show();
    }
    static void manage(MainActivity h,String name){
        ArrayList<String> rules=new ArrayList<>(h.prefs.getStringSet(pref(name),Collections.emptySet()));Collections.sort(rules);ArrayList<String> labels=new ArrayList<>();
        for(String r:rules)labels.add((r.startsWith("artist:")?"Артист · ":"Папка · ")+r.substring(7));labels.add("Добавить папку или артиста из медиатеки");
        new MuseDialogs.Builder(h).setTitle("Источники · "+name).setItems(labels.toArray(new String[0]),(d,i)->{if(i==rules.size()){Toast.makeText(h,"Откройте раздел и выберите «В автообновляемый плейлист»",Toast.LENGTH_LONG).show();return;}new MuseDialogs.Builder(h).setTitle("Убрать источник?").setMessage("Файлы останутся на устройстве.").setNegativeButton("Отмена",null).setPositiveButton("Убрать",(a,b)->{HashSet<String> next=new HashSet<>(rules);next.remove(rules.get(i));h.prefs.edit().putStringSet(pref(name),next).apply();refresh(h,name);h.renderLibrary();h.updateCollectionCounts();}).show();}).show();
    }
}
