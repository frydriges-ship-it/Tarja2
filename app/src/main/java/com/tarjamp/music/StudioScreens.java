package com.tarjamp.music;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;

final class StudioScreens {
 final MainActivity a;
 StudioScreens(MainActivity a){this.a=a;}
 int d(int n){return a.dp(n);}
 LinearLayout col(){return a.vertical();}
 LinearLayout row(){LinearLayout r=a.horizontal();r.setGravity(Gravity.CENTER_VERTICAL);return r;}
 void add(LinearLayout p,View v){a.add(p,v);}
 void gap(LinearLayout p,int n){a.gap(p,n);}
 void weight(LinearLayout p,View v){a.weighted(p,v);}
 TextView title(String s,int size){TextView t=a.text(s,size,a.fg);t.setTypeface(FontCatalog.medium(a.fontStyle));t.setLetterSpacing(-.026f);t.setMaxLines(2);return t;}
 TextView caption(String s){return a.text(s,13,a.muted);}
 TextView icon(String id,String description,Runnable click){TextView v=a.glyph(id,a.fg,23,click);v.setContentDescription(description);return v;}
 void header(LinearLayout p,String text,Runnable menu){LinearLayout r=row();weight(r,title(text,32));if(menu!=null)r.addView(icon("more","Действия",menu),new LinearLayout.LayoutParams(d(48),d(48)));add(p,r);gap(p,12);}
 void section(LinearLayout p,String name){gap(p,22);add(p,title(name,21));gap(p,8);}
 LinearLayout scroll(LinearLayout parent){ScrollView sc=new ScrollView(a);sc.setVerticalScrollBarEnabled(false);LinearLayout body=col();body.setPadding(d(14),d(6),d(14),d(18));sc.addView(body);parent.addView(sc,new LinearLayout.LayoutParams(-1,0,1));return body;}
 void divider(LinearLayout p){View v=new View(a);v.setBackgroundColor(a.blend(a.bg,a.fg,.085f));p.addView(v,new LinearLayout.LayoutParams(-1,d(1)));}
 View line(String name,String description,String id,Runnable action){
  LinearLayout r=row();r.setPadding(d(3),d(8),d(3),d(8));r.setMinimumHeight(d(60));r.setBackground(a.skin.row(false,false));
  TextView glyph=icon(id,name,()->{});glyph.setClickable(false);glyph.setFocusable(false);r.addView(glyph,new LinearLayout.LayoutParams(d(38),d(42)));gap(r,12);
  LinearLayout labels=col();add(labels,title(name,16));if(!description.isEmpty()){gap(labels,3);add(labels,caption(description));}weight(r,labels);
  TextView forward=a.glyph("forward",a.muted,17,()->{});forward.setClickable(false);forward.setFocusable(false);r.addView(forward,new LinearLayout.LayoutParams(d(28),d(42)));r.setOnClickListener(v->action.run());return r;
 }
 void collection(LinearLayout parent){
  LinearLayout p=scroll(parent);header(p,"Медиатека",()->a.mainMenu());
  a.homeTrackCount=caption(a.tracks.size()+" треков");a.homeScanInfo=caption("");LinearLayout summary=row();weight(summary,a.homeTrackCount);summary.addView(a.homeScanInfo);add(p,summary);a.updateScanStatus();gap(p,12);
  LinearLayout library=col(),recent=col();FrameLayout content=new FrameLayout(a);
  content.addView(library,new FrameLayout.LayoutParams(-1,-2));content.addView(recent,new FrameLayout.LayoutParams(-1,-2));
  add(p,a.museTabs(new String[]{"Коллекция","Недавнее"},i->{a.museHomeTab=i;library.setVisibility(i==0?View.VISIBLE:View.GONE);recent.setVisibility(i==1?View.VISIBLE:View.GONE);},a.museHomeTab));gap(p,10);add(p,content);
  String[] names={"Папки","Треки","Альбомы","Артисты","Избранное","Плейлисты"},icons={"folder","player","album","artist","heart","queue"};
  for(int i=0;i<names.length;i++){final String name=names[i];add(library,line(name,i==4?a.favorites.size()+" треков":i==5?a.playlists.size()+" плейлистов":"",icons[i],()->a.openCategory(name)));if(i<names.length-1)divider(library);}
  section(library,"Управление");add(library,line("Музыкальные папки","Источник локальной музыки","folder",()->a.chooseRoot()));add(library,line("Обновить медиатеку","Поиск новых файлов","repeat",()->a.requestLibrary()));
  SharedPreferences history=a.historyPrefs();ArrayList<Track> tracks=new ArrayList<>();for(Track tr:a.tracks)if(history.getLong("last:"+tr.id,0)>0)tracks.add(tr);
  tracks.sort((x,y)->Long.compare(history.getLong("last:"+y.id,0),history.getLong("last:"+x.id,0)));
  if(tracks.isEmpty())add(recent,caption("Здесь появится музыка, которую ты слушал."));else for(int i=0;i<Math.min(16,tracks.size());i++){Track tr=tracks.get(i);View v=a.musicRow(tr,"",false);v.setOnClickListener(x->a.playFromList(tracks,tracks.indexOf(tr),false));add(recent,v);}
  section(recent,"История");add(recent,line("Недавние прослушивания","","player",()->{a.statsTab=0;a.go("stats");}));add(recent,line("Часто слушаю","","repeat",()->{a.statsTab=1;a.go("stats");}));add(recent,line("Статистика","","info",()->{a.statsTab=2;a.go("stats");}));
 }
 void wave(LinearLayout parent){
  a.readWaveSelection();a.sourceChoices.clear();a.moodChoices.clear();a.tempoChoices.clear();a.orderChoices.clear();a.waveHeroPlaying=null;a.waveHeroToken++;
  a.mixBackdrop=new MixBackdrop(a,a.accent,a.bg);a.configureBackdrop(a.mixBackdrop);a.stage.addView(a.mixBackdrop,0,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout p=col();p.setPadding(d(18),d(6),d(18),d(8));parent.addView(p,new LinearLayout.LayoutParams(-1,-1));
  LinearLayout head=row();TextView heading=a.text("Моя волна",31,Color.WHITE);heading.setTypeface(FontCatalog.medium(a.fontStyle));weight(head,heading);head.addView(a.glyph("editor",Color.WHITE,23,()->a.mixSettings()),new LinearLayout.LayoutParams(d(48),d(48)));add(p,head);
  FrameLayout scene=new FrameLayout(a);p.addView(scene,new LinearLayout.LayoutParams(-1,0,1));a.waveHero=scene;
  a.waveIdle=col();a.waveIdle.setGravity(Gravity.CENTER);
  View mark=new StudioPulse(a,a.accent,a.motion);mark.setContentDescription("Слушать мою волну");mark.setOnClickListener(v->a.waveAction());a.waveIdle.addView(mark,new LinearLayout.LayoutParams(-1,d(120)));gap(a.waveIdle,14);
  TextView name=a.text("Музыка\nдля тебя",43,Color.WHITE);name.setTypeface(FontCatalog.medium(a.fontStyle));name.setLetterSpacing(-.055f);name.setGravity(Gravity.CENTER);add(a.waveIdle,name);gap(a.waveIdle,10);TextView hint=a.text("Из твоей коллекции. По твоему вкусу.",14,0xFFC9CFCE);hint.setGravity(Gravity.CENTER);add(a.waveIdle,hint);scene.addView(a.waveIdle,new FrameLayout.LayoutParams(-1,-1));
  a.waveNow=col();a.waveNow.setGravity(Gravity.CENTER);
  a.mixArt=a.carousel();CoverCarousel carousel=(CoverCarousel)a.mixArt;carousel.tileFraction=Math.min(.94f,a.prefs.getInt("mixCoverSize",260)/(float)Math.max(1,a.getResources().getConfiguration().screenWidthDp-36));carousel.gestureStyle=a.designInt("mixCoverMotion",a.coverMotion);carousel.strength=a.designInt("mixCoverStrength",65)/100f;carousel.depth=a.designInt("mixCoverDepth",50)/100f;carousel.corner=d(a.prefs.getInt("mixCoverRadius",22));
  a.waveNow.addView(a.mixArt,new LinearLayout.LayoutParams(-1,0,1));a.attachCoverSwipe(a.mixArt,()->a.go("player"));gap(a.waveNow,10);
  a.mixTitle=a.text("",25,Color.WHITE);a.mixTitle.setTypeface(FontCatalog.medium(a.fontStyle));a.mixTitle.setGravity(Gravity.CENTER);a.mixTitle.setSingleLine(true);a.mixTitle.setEllipsize(TextUtils.TruncateAt.END);add(a.waveNow,a.mixTitle);
  a.mixArtist=a.text("",15,0xFFBBC7C3);a.mixArtist.setGravity(Gravity.CENTER);a.mixArtist.setSingleLine(true);a.mixArtist.setEllipsize(TextUtils.TruncateAt.END);a.mixArtist.setOnClickListener(v->{Track t=a.service==null?null:a.service.current();if(t!=null)a.openArtist(t.artist,"mix");});a.mixArtist.setOnLongClickListener(v->{Track t=a.service==null?null:a.service.current();if(t!=null)a.artistBio(t.artist);return true;});add(a.waveNow,a.mixArtist);gap(a.waveNow,10);scene.addView(a.waveNow,new FrameLayout.LayoutParams(-1,-1));
  a.waveSelectionTitle=a.text("",14,Color.WHITE);a.waveSelectionTitle.setGravity(Gravity.CENTER);a.waveSelectionTitle.setMaxLines(2);add(p,a.waveSelectionTitle);
  a.mixStats=a.text("",12,0xFFBBC7C3);a.mixStats.setGravity(Gravity.CENTER);add(p,a.mixStats);gap(p,14);
  LinearLayout controls=row();controls.addView(a.glyph("prev",Color.WHITE,23,()->a.stepTrack(-1)),new LinearLayout.LayoutParams(d(42),d(52)));gap(controls,8);
  LinearLayout play=row();play.setGravity(Gravity.CENTER);play.setBackground(a.skin.playSurface(28));play.setPadding(d(6),0,d(8),0);
  a.mixPlay=a.glyph("play",a.readable(a.accent),25,()->{});a.mixPlay.setClickable(false);a.mixPlay.setFocusable(false);play.addView(a.mixPlay,new LinearLayout.LayoutParams(d(32),d(50)));
  a.wavePlayLabel=a.text("Слушать волну",15,a.readable(a.accent));a.wavePlayLabel.setTypeface(FontCatalog.medium(a.fontStyle));a.wavePlayLabel.setSingleLine(true);a.wavePlayLabel.setEllipsize(TextUtils.TruncateAt.END);play.addView(a.wavePlayLabel,new LinearLayout.LayoutParams(-2,-2));play.setOnClickListener(v->a.waveAction());a.wavePlaySurface=play;controls.addView(play,new LinearLayout.LayoutParams(0,d(54),1));gap(controls,8);controls.addView(a.glyph("next",Color.WHITE,23,()->a.stepTrack(1)),new LinearLayout.LayoutParams(d(42),d(52)));add(p,controls);
  gap(p,10);LinearLayout actions=row();weight(actions,a.button("Настроить волну",()->waveSettings()));gap(actions,8);weight(actions,a.button("Встряхнуть",()->a.shakeWave()));add(p,actions);
  gap(p,8);LinearLayout links=row();weight(links,a.button("Об исполнителе",()->{Track t=a.service==null?null:a.service.current();if(t!=null)a.openArtist(t.artist,"mix");}));gap(links,8);weight(links,a.button("История",()->a.go("stats")));add(p,links);
  a.waveAnalysisLabel=a.text("",11,0xFFBBC7C3);a.waveAnalysisLabel.setGravity(Gravity.CENTER);a.waveAnalysisLabel.setOnClickListener(v->a.mixSettings());add(p,a.waveAnalysisLabel);
  a.updateWaveChips();a.updateMixStats();a.refreshWaveButton();
 }
 void waveSettings(){
  Dialog dialog=new Dialog(a);LinearLayout root=col();root.setBackground(a.skin.sheet());root.setPadding(d(18),d(10),d(18),d(14));header(root,"Настроить волну",()->dialog.dismiss());
  ScrollView sc=new ScrollView(a);sc.setVerticalScrollBarEnabled(false);LinearLayout c=col();sc.addView(c);root.addView(sc,new LinearLayout.LayoutParams(-1,Math.min(d(420),(int)(a.getResources().getDisplayMetrics().heightPixels*.48f))));
  choice(c,"Источник",0,MainActivity.SOURCE_MODES,new String[]{"Вся музыка","Любимые артисты","Избранное","Забытая музыка","Недавно слушал"},a.mixMode);
  choice(c,"Настроение",1,new String[]{"","Энергичная","Спокойная","Позитивная","Меланхоличная"},new String[]{"Любое","Энергия","Спокойствие","Позитив","Меланхолия"},a.waveMood);
  choice(c,"Темп",2,new String[]{"","Медленный темп","Средний темп","Быстрый темп"},new String[]{"Любой","Медленный","Средний","Быстрый"},a.waveTempo);
  choice(c,"Порядок",3,new String[]{"0","1","2","3"},MainActivity.ORDER_NAMES,""+a.prefs.getInt("mixOrder",0));
  gap(root,12);add(root,a.button("Готово",()->dialog.dismiss()));a.showStyledSheet(dialog,root);
 }
 void choice(LinearLayout p,String heading,int group,String[] keys,String[] labels,String current){
  add(p,title(heading,18));gap(p,5);RadioGroup radio=new RadioGroup(a);radio.setOrientation(RadioGroup.VERTICAL);
  for(int i=0;i<keys.length;i++){RadioButton b=new RadioButton(a);b.setId(View.generateViewId());b.setText(labels[i]);b.setTextColor(a.fg);b.setTextSize(15);b.setMinHeight(d(42));b.setButtonTintList(android.content.res.ColorStateList.valueOf(a.accent));radio.addView(b);if(keys[i].equals(current))radio.check(b.getId());}
  radio.setOnCheckedChangeListener((g,id)->{for(int i=0;i<g.getChildCount();i++)if(g.getChildAt(i).getId()==id){a.changeWave(group,keys[i]);break;}});add(p,radio);gap(p,12);divider(p);gap(p,12);
 }
 void settings(LinearLayout c){
  section(c,"Воспроизведение");add(c,line("Звук и эквалайзер","Аудиодвижок, эффекты, выход","eq",()->a.go("eq")));add(c,line("Действия и жесты","Управление воспроизведением","play",()->a.openEditorTab(13)));add(c,line("Медиатека","Отображение коллекции","folder",()->a.openEditorTab(6)));
  section(c,"Интерфейс");add(c,line("Конструктор плеера","Положение элементов и предпросмотр","editor",()->a.openEditorTab(10)));int[] look={0,1,2,3,4,5,7,8,11,9};String[] icons={"editor","album","artist","play","mix","repeat","home","mix","lyrics","folder"};for(int i=0;i<look.length;i++){final int id=look[i];add(c,line(a.editorNames[id],"",icons[i],()->a.openEditorTab(id)));}
  section(c,"ОБЩИЕ");add(c,line("Приложение и экран","","editor",()->a.openEditorTab(12)));add(c,line("Уведомления","","info",()->a.openEditorTab(14)));gap(c,12);add(c,caption("TARJA MUSE · 0.50.0"));
 }
}