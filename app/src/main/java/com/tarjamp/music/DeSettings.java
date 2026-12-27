package com.tarjamp.music;

import android.app.Dialog;
import android.widget.*;
import android.view.*;
import java.util.*;

/** Screen-first index. Existing native editors are reused rather than maintaining a second set of controls. */
final class DeSettings {
    static final int THEMES=-2, PROFILE=-3, FIRST=-10;
    static final String[] TITLES={"Экран плеера","Мини-плеер и навигация","Главный экран / коллекция","Медиатека","Страница исполнителя","Страница альбома","ЦУНАМИ","Очередь","Тексты песен","Эквалайзер","Рекомендации","Поиск","История и статистика","Всплывающие окна","Виджеты","Общие цвета и шрифты","Анимации и жесты"};
    static final int[][] TABS={{1,2,3,4,10},{7},{},{6},{},{},{8},{},{11},{},{},{},{},{},{14},{0},{5,13}};
    static final String[] ROUTES={"player","mini","home","library","artist","album","mix","queue","lyrics","eq","discover","search","stats","sheet","widget","global","motion"};
    final MainActivity h;final DeProfiles p;final LinearLayout rows;
    DeSettings(MainActivity h){this.h=h;p=h.deProfiles;h.body.setBackgroundColor(h.bg);
        LinearLayout bar=h.horizontal();bar.addView(h.glyph("back",h.fg,22,h::onBackPressed),new LinearLayout.LayoutParams(h.dp(44),h.dp(48)));
        String title=h.hubGroup==THEMES?"Настройки интерфейса":h.hubGroup==PROFILE?p.name():TITLES[FIRST-h.hubGroup];
        h.weighted(bar,h.text(title,22,h.fg));h.add(h.body,bar);
        ScrollView scroll=new ScrollView(h);rows=h.vertical();rows.setPadding(h.dp(6),h.dp(8),h.dp(6),h.dp(16));scroll.addView(rows);h.body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(h.hubGroup==THEMES)themes();else if(h.hubGroup==PROFILE)profile();else screen(FIRST-h.hubGroup);
    }
    static void open(MainActivity h,int route){if(h.hubGroup!=route)h.settingsHubBack.push(h.hubGroup);h.hubGroup=route;h.editorTab=-1;h.hubQuery="";h.hubY=0;h.transitionDirection=1;h.build();}
    void link(String label,String detail,Runnable action){
        LinearLayout row=h.horizontal();row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(h.dp(12),h.dp(12),h.dp(8),h.dp(12));row.setMinimumHeight(h.dp(58));
        LinearLayout copy=h.vertical();TextView name=h.text(label,15,h.fg);name.setTypeface(FontCatalog.medium(h.fontStyle));h.add(copy,name);
        if(!detail.isEmpty()){h.gap(copy,3);h.add(copy,h.text(detail,12,h.muted));}h.weighted(row,copy);
        TextView arrow=h.glyph("forward",h.muted,18,action);arrow.setClickable(false);arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(arrow,new LinearLayout.LayoutParams(h.dp(34),h.dp(36)));
        android.util.TypedValue ripple=new android.util.TypedValue();if(h.getTheme().resolveAttribute(android.R.attr.selectableItemBackground,ripple,true)&&ripple.resourceId!=0)row.setBackgroundResource(ripple.resourceId);
        row.setOnClickListener(v->action.run());h.add(rows,row);View line=new View(h);line.setBackgroundColor(h.blend(h.bg,h.muted,.18f));rows.addView(line,new LinearLayout.LayoutParams(-1,h.dp(1)));
    }
    void reload(){h.loadDesign();h.applyWindowBehavior();h.transitionDirection=0;h.build();}
    void themes(){
        h.add(rows,h.text("Две компоновки · светлая и тёмная. Все размеры, эффекты и расположение редактируются отдельно.",14,h.muted));
        for(int i=0;i<DeProfiles.NAMES.length;i++){
            int id=i;link(DeProfiles.NAMES[i],(id==p.active()?"Активная · ":"")+DeThemeModel.FAMILIES[DeThemeModel.family(id)]+(DeProfiles.light(id)?" · светлая":" · тёмная"),()->{
                p.select(id);h.settingsHubBack.push(h.hubGroup);h.hubGroup=PROFILE;h.loadDesign();h.applyWindowBehavior();h.renderedScreen="";h.build();
            });
        }
        h.add(rows,h.text("Выбранная тема применяется сразу. Изменения каждой темы остаются в её собственном профиле.",13,h.muted));
    }
    void profile(){
        h.add(rows,h.text("По умолчанию: "+p.defaultName(),13,h.muted));
        h.gap(rows,12);h.add(rows,h.label("ЭКРАНЫ"));
        for(int i=0;i<TITLES.length;i++){int n=i;link(TITLES[i],"Настроить отдельно",()->open(h,FIRST-n));}
        h.gap(rows,16);h.add(rows,h.label("ПРЕСЕТЫ И ВОССТАНОВЛЕНИЕ"));
        link("Сохранить пресет","Снимок текущей темы",()->name("Сохранить пресет",null,p.capture().toString(),false));
        link("Мои пресеты","Загрузить, назначить по умолчанию, переименовать или удалить",this::presets);
        link("Экспорт пресета","Поделиться текущим оформлением в формате JSON",()->exportPreset(p.capture().toString()));
        link("Импорт пресета","Проверить JSON и сохранить в текущей теме",this::importPreset);
        link("Копировать компоновку","Перенести размеры и расположение между светлой и тёмной темой одной семьи",this::copyLayout);
        link("Назначить текущий по умолчанию","Сохранить текущие настройки как точку восстановления",()->{p.makeDefault(p.capture().toString(),"Текущее оформление");reload();});
        link("Восстановить по умолчанию",p.defaultName(),()->confirm(false));
        link("Заводское оформление","Сбросить только оформление этой темы",()->confirm(true));

    }
    void confirm(boolean factory){new MuseDialogs.Builder(h).setTitle(factory?"Заводское оформление?":"Восстановить профиль?").setMessage("Другие темы, музыка, плейлисты и избранное сохранятся.").setPositiveButton("Восстановить",(d,i)->{p.restore(factory);h.renderedScreen="";reload();}).setNegativeButton("Отмена",null).show();}
    void name(String title,String old,String raw,boolean rename){
        EditText field=h.museField();field.setSingleLine(true);field.setHint("Название пресета");if(old!=null)field.setText(old);
        new MuseDialogs.Builder(h).setTitle(title).setView(field).setPositiveButton("Сохранить",(d,i)->{
            String n=field.getText().toString().trim();if(n.isEmpty()||n.length()>80){Toast.makeText(h,"Введите название до 80 символов",0).show();return;}
            Runnable save=()->{p.save(n,raw);if(rename&&!n.equals(old))p.remove(old);reload();};
            if(p.presets().contains(n)&&!n.equals(old))new MuseDialogs.Builder(h).setTitle("Заменить пресет?").setPositiveButton("Заменить",(a,b)->save.run()).setNegativeButton("Отмена",null).show();else save.run();
        }).setNegativeButton("Отмена",null).show();
    }
    void exportPreset(String raw){
        android.content.Intent send=new android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,raw);
        h.startActivity(android.content.Intent.createChooser(send,"Экспорт пресета · "+p.name()));
    }
    void importPreset(){
        EditText field=h.museField();field.setMinLines(3);field.setHint("JSON пресета");
        new MuseDialogs.Builder(h).setTitle("Импорт пресета").setView(field).setPositiveButton("Проверить",(d,i)->{
            try{org.json.JSONObject profile=DePresetValidator.read(field.getText().toString(),p.active());name("Сохранить импортированный пресет",null,profile.toString(),false);}
            catch(Exception e){Toast.makeText(h,"Не удалось импортировать: "+e.getMessage(),Toast.LENGTH_LONG).show();}
        }).setNegativeButton("Отмена",null).show();
    }
    void copyLayout(){
        int other=p.active()^1;
        new MuseDialogs.Builder(h).setTitle("Копировать из "+DeProfiles.NAMES[other]+"?").setMessage("Текущие размеры, видимость и порядок блоков будут заменены. Цвета, материал и пресеты останутся прежними.")
        .setPositiveButton("Копировать",(d,i)->{
            org.json.JSONObject source=p.parse(h.prefs.getString(p.work(other),DeProfiles.factory(other).toString()),other);
            org.json.JSONObject target=p.capture(),from=source.optJSONObject("design"),to=target.optJSONObject("design");
            for(String key:MainActivity.THEME_KEYS)if(key.startsWith("blockGap_")||key.startsWith("blockInset_")||key.startsWith("deInset_")||key.startsWith("deTitle_")||Arrays.asList("playerBlocks","playingArtSize","pausedArtSize","padding","coverTop","coverInfoGap","playerSpacing","playerStack","textSize","subtitleSize","buttonSize","sideButtonSize","controlSpacing","artistPhoto","showTools","showSeek","playerVolume","upNextVisible","artistVisible","showAlbum","miniSize","deQueueArt","deQueueText").contains(key)){
                to.remove(key);if(from.has(key))DeProfiles.put(to,key,from.opt(key));
            }
            DeProfiles.put(target,"library",source.optJSONObject("library"));
            p.apply(target,p.active(),false);reload();
        }).setNegativeButton("Отмена",null).show();
    }
    void presets(){
        ArrayList<String> names=p.presets();if(names.isEmpty()){Toast.makeText(h,"Нет сохранённых пресетов",0).show();return;}
        h.actionSheet("Пресеты · "+p.name(),"",names.toArray(new String[0]),null,i->{String n=names.get(i),raw=p.raw(n);
            h.actionSheet(n,"",new String[]{"Применить","Назначить по умолчанию","Переименовать","Дублировать","Экспортировать","Удалить"},null,j->{
                if(j==0){p.apply(p.parse(raw,p.active()),p.active(),false);h.renderedScreen="";reload();}
                else if(j==1){p.makeDefault(raw,n);reload();}
                else if(j==2)name("Переименовать",n,raw,true);
                else if(j==3)name("Дублировать",null,raw,false);
                else if(j==4)exportPreset(raw);
                else new MuseDialogs.Builder(h).setTitle("Удалить пресет?").setMessage(n).setPositiveButton("Удалить",(d,k)->{p.remove(n);reload();}).setNegativeButton("Отмена",null).show();
            });
        });
    }
    void motionProfiles(){
        String[] names={"Без анимаций","Быстрый","Плавный","Кинематографический","Пользовательский"};
        h.actionSheet("Профиль движения","Настройки сохраняются отдельно для каждой темы",names,null,i->{
            android.content.SharedPreferences.Editor e=h.prefs.edit().putInt("deMotionProfile",i);
            if(i<4){e.putBoolean("motion",i!=0).putInt("motionDuration",i==1?190:i==3?580:360).putInt("artTransitionMs",i==1?250:i==3?850:540).putInt("motionSpring",i==1?40:65);}
            e.apply();reload();
        });
    }
    void screen(int n){
        String route=ROUTES[n];h.add(rows,h.text(p.name(),13,h.muted));
        for(int tab:TABS[n])link(h.editorNames[tab],"Редактор с предпросмотром",()->{h.settingsScroll.remove(tab);h.openEditorTab(tab);});
        if(n==14){link("Конструктор виджетов","Макеты и слои установленных виджетов",()->WidgetStudio.open(h));return;}
        if(n==0)return;
        if(n==6)return;
        if(n==16){link("Профиль движения","Без анимаций, быстрый, плавный, кинематографический",this::motionProfiles);return;}
        if(n==1||n==3||n==8||n==15)return;
        LinearLayout sample=h.vertical();sample.setBackground(h.skin.sheet());h.add(rows,sample);
        Runnable draw=()->{
            sample.removeAllViews();if(n==13)sample.setBackground(h.shape(h.panel,h.designInt("deSheetRadius",24)));int gap=h.dp(h.designInt("deInset_"+route,12));
            sample.setPadding(gap,h.dp(12),gap,h.dp(12));
            h.add(sample,h.text(TITLES[n],h.designInt("deTitle_"+route,26),h.fg));
            h.gap(sample,8);h.add(sample,h.text("Предпросмотр оформления",14,h.muted));
            if(n==7){LinearLayout item=h.horizontal();item.setBackground(h.skin.row(false,true));item.setPadding(0,h.dp(4),0,h.dp(4));ImageView art=new ImageView(h);art.setBackground(h.shape(h.panel,8));h.loadThumb(art,h.service==null?null:h.service.current());int size=h.dp(h.designInt("deQueueArt",48));item.addView(art,size,size);h.gap(item,8);h.weighted(item,h.text("Текущая композиция",h.designInt("deQueueText",15),h.fg));h.add(sample,item);}
        };
        draw.run();
        if(n==4||n==5){String kind=n==4?"Артисты":"Альбомы";h.audioValueSlider(rows,"Высота шапки",50,135,LibraryStyle.global(h,kind),v->v+"%",v->{h.libraryPrefs().edit().putInt("hero."+kind,v).apply();h.parkedFolders.clear();sample.setMinimumHeight(h.dp(v));});}
        if(n==13)h.audioValueSlider(rows,"Скругление окна",0,36,h.designInt("deSheetRadius",24),v->v+" dp",v->{h.prefs.edit().putInt("deSheetRadius",v).apply();draw.run();});else h.audioValueSlider(rows,"Размер заголовка",18,36,h.designInt("deTitle_"+route,26),v->v+" sp",v->{h.prefs.edit().putInt("deTitle_"+route,v).apply();draw.run();});
        h.audioValueSlider(rows,"Боковые отступы",0,28,h.designInt("deInset_"+route,12),v->v+" dp",v->{h.prefs.edit().putInt("deInset_"+route,v).apply();draw.run();});
        if(n==2)DeHomeLayout.edit(h,rows,this::reload);
        if(n==7){
            h.audioValueSlider(rows,"Размер обложки",32,72,h.designInt("deQueueArt",48),v->v+" dp",v->{h.prefs.edit().putInt("deQueueArt",v).apply();draw.run();});
            h.audioValueSlider(rows,"Размер текста трека",12,22,h.designInt("deQueueText",15),v->v+" sp",v->{h.prefs.edit().putInt("deQueueText",v).apply();draw.run();});
        }
        h.add(rows,h.button("Восстановить параметры экрана",()->{
            p.resetKeys(Arrays.asList("deTitle_"+route,"deInset_"+route,n==7?"deQueueArt":"",n==7?"deQueueText":"",n==13?"deSheetRadius":"",n==2?"deHomeOrder":"",n==2?"deHomeHidden":""));
            if(n==4||n==5)p.resetLibraryHeader(n==4?"Артисты":"Альбомы");reload();
        }));
    }
}
