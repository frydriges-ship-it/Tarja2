package com.tarjamp.music;
import android.app.Dialog;
import android.widget.*;
import java.util.*;
final class SmartSessions{
 static final String[] RULES={"Добавлено за 30 дней","Не слушал 30 дней","Избранные композиции","Прослушано не менее 5 раз"};
 static boolean isSmart(MainActivity h,String name){return h.prefs.contains("smart:"+name)||LivePlaylists.exists(h,name);}
 static void refresh(MainActivity h){if(h.loading||!h.canScan()&&h.tracks.isEmpty())return;long cutoff=System.currentTimeMillis()-30L*86400000;android.content.SharedPreferences history=h.historyPrefs();for(String name:new ArrayList<>(h.playlists.keySet())){if(!isSmart(h,name))continue;if(LivePlaylists.exists(h,name)){LivePlaylists.refresh(h,name);continue;}int rule=h.prefs.getInt("smart:"+name,0);LinkedHashSet<String> found=new LinkedHashSet<>();for(Track t:h.tracks){boolean include=rule==0?t.addedAt>=cutoff:rule==1?history.getLong("last:"+t.id,0)<cutoff:rule==2?h.favorites.contains(Long.toString(t.id)):history.getInt("count:"+t.id,0)>=5;if(include)found.add(Long.toString(t.id));}if(!found.equals(h.playlists.get(name)))PlaylistFiles.persist(h,name,found);}}
 static void create(MainActivity h){h.actionSheet("Умная подборка","Состав обновляется из локальной медиатеки",RULES,null,rule->{Dialog d=new Dialog(h);LinearLayout c=h.vertical();c.setPadding(h.dp(18),h.dp(18),h.dp(18),h.dp(12));c.setBackground(h.skin.sheet());h.add(c,h.text("Умная подборка",24,h.fg));h.add(c,h.text(RULES[rule],13,h.muted));EditText field=h.museField();field.setSingleLine(true);field.setText(RULES[rule]);h.add(c,field);h.add(c,h.button("Создать",()->{String name=field.getText().toString().trim();if(name.isEmpty()||h.playlists.containsKey(name)){Toast.makeText(h,"Введите уникальное имя",0).show();return;}PlaylistFiles.persist(h,name,Collections.emptyList());h.prefs.edit().putInt("smart:"+name,rule).apply();refresh(h);d.dismiss();h.renderLibrary();h.updateCollectionCounts();}));h.showStyledSheet(d,c);});}
}

