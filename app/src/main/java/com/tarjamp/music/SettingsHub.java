package com.tarjamp.music;

import android.graphics.Typeface;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** One searchable catalogue. Each action has a single home. */
final class SettingsHub {
    final MainActivity h;
    final LinearLayout list;
    final ScrollView sc;
    final ArrayList<Group> groups=new ArrayList<>();
    final EditText search;
    final TextView heading;
    class Group {
        final String icon,name,caption;
        final ArrayList<Entry> entries=new ArrayList<>();
        Group(String icon,String name,String caption){
            this.icon=icon;this.name=name;this.caption=caption;groups.add(this);
        }
        Group item(String title,String detail,Runnable open){
            entries.add(new Entry(title,detail,open));return this;
        }
        Group tab(int index,String detail){
            return item(h.editorNames[index],detail,()->h.openEditorTab(index));
        }
    }
    static final class Entry {
        final String title,detail;
        final Runnable open;
        Entry(String title,String detail,Runnable open){
            this.title=title;this.detail=detail;this.open=open;
        }
    }
    SettingsHub(MainActivity host){
        h=host;
        h.body.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        LinearLayout bar=h.horizontal();
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(h.glyph("back",h.fg,22,h::onBackPressed),new LinearLayout.LayoutParams(dp(44),dp(48)));
        heading=h.text("Настройки",24,h.fg);
        heading.setTypeface(FontCatalog.medium(h.fontStyle));
        h.weighted(bar,heading);
        h.add(h.body,bar);
        search=h.museField();
        search.setSingleLine(true);
        search.setHint("Поиск настройки");
        search.setHintTextColor(h.muted);
        search.setTextColor(h.fg);
        search.setTextSize(15);
        search.setPadding(dp(16),0,dp(16),0);
        search.setBackground(h.shape(h.blend(h.bg,h.fg,.065f),14));
        h.body.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));
        sc=new ScrollView(h);
        sc.setVerticalScrollBarEnabled(false);
        list=h.vertical();
        list.setPadding(0,dp(8),0,dp(26));
        sc.addView(list);
        h.body.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        catalogue();
        search.setText(h.hubQuery);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable e){h.hubQuery=e.toString();h.hubY=0;render();}
        });
        int initial=h.hubY;
        render();
        sc.post(()->sc.scrollTo(0,initial));
        sc.setOnScrollChangeListener((v,x,y,ox,oy)->{if(h.editorTab<0&&h.page.equals("editor"))h.hubY=y;});
    }
    int dp(int n){return h.dp(n);}
    void catalogue(){
        new Group("eq","Звук","Обработка и порядок воспроизведения")
            .item("Эквалайзер","Частоты, пресеты, баланс и аудиодвижок",()->h.go("eq"))
            .item("Переходы между треками","Кроссфейд и бесшовное воспроизведение",h::transitionControls)
            .item("Глубина случайности очереди","Перемешивание от 0 до 100%",h::shuffleDepthDialog)
            .item("Умная случайность","Приоритет новых треков и разделение артистов",h::smartShuffleDialog)
            .item("ReplayGain","Нормализация громкости",()->DeAudioDiagnostics.replayGain(h))
            .item("Таймер сна","Остановить музыку через заданное время",h::sleepDialog)
            .item("Диагностика аудиотракта","Исходный файл, DSP и устройство вывода",h::showOutputInfo);
        new Group("play","Плеер","Обложка, кнопки, текст и расположение")
            .item("Предпросмотр и компоновка","Обложка, материал, живой предпросмотр",()->new AppearanceStudio(h))
            .tab(1,"Размер при воспроизведении и паузе, отражение и эффекты")
            .tab(2,"Название, артист и сведения о файле")
            .item("Кнопки и переключение разделов","Форма, подложка и фото артиста",h::nextControlSettings)
            .tab(3,"Транспорт, дополнительные действия и значки")
            .tab(4,"Шкала времени и визуализация")
            .tab(10,"Перетащи блоки на предпросмотре")
            .tab(11,"Поиск, сохранение и синхронизация текста");
        new Group("mix","ЦУНАМИ","Портал, очередь и подбор музыки")
            .item("Редактор портала","Графика, реакция на звук, обложка и отражение",()->h.openEditorTab(8))
            .item("Графический движок",h.prefs.getBoolean("tsunamiLegacyGraphics",false)?"Классический портал":"Новый GPU-портал",()->h.actionSheet("Графический движок","Цунами",new String[]{"Новый GPU-портал","Классический портал"},null,i->{h.prefs.edit().putBoolean("tsunamiLegacyGraphics",i==1).apply();groups.clear();catalogue();render();}))
            .item("Фильтры волны","Жанры, темп, годы и настроение",h::tsunamiAllFilters)
            .item("Правила для папок","Языки и жанры",h::waveFolderRules)
            .item("Анализ музыки","Когда определять темп и настроение",this::analysis);
        new Group("search","Онлайн","Источники музыки и музыкальные открытия")
            .item("Музыка из интернета",TsunaCatalog.enabled(h)?"Подключена":"Отключена",()->{
                TsunaCatalog.setEnabled(h,!TsunaCatalog.enabled(h));groups.clear();catalogue();render();
            })
            .item("Источники Murglar","Подключить папки и сервисы",()->MurglarFeed.settings(h))
            .item("Сервисы Murglar","Открыть доступные каталоги",()->ServiceLibrary.show(h))
            .item("Новые релизы","Избранные исполнители",()->TsunaDiscovery.showReleases(h))
            .item("Хочу послушать","Сохранённые рекомендации",()->TsunaDiscovery.saved(h))
            .item("Фотографии артистов","Fanart.tv и автоматический поиск",()->PhotoCatalog.settings(h));
        new Group("folder","Медиатека","Файлы, карточки и поведение списков")
            .item("Музыкальные папки","Выбрать корневую папку",h::chooseRoot)
            .item("Обновить медиатеку","Проверить аудиофайлы",h::requestLibrary)
            .item("Найти дубликаты","Сравнить название, артиста и длительность",h.nextLibrary::duplicates)
            .tab(6,"Сетка, строки и обложки")
            .item("Страница исполнителя","Высота, заголовок и отступы",()->DeSettings.open(h,DeSettings.FIRST-4))
            .item("Страница альбома","Высота, заголовок и отступы",()->DeSettings.open(h,DeSettings.FIRST-5));
        new Group("editor","Внешний вид","Темы, палитра, шрифты и движения")
            .item("Темы и пресеты",h.deProfiles.name(),()->DeSettings.open(h,DeSettings.THEMES))
            .item("Сохранить или восстановить профиль","Пресеты, экспорт и профиль по умолчанию",()->DeSettings.open(h,DeSettings.PROFILE))
            
            .tab(0,"Цвета, шрифты и материалы")
            .tab(5,"Плавность, переходы и вибрация")
            .tab(7,"Мини-плеер и нижнее меню")
            .tab(13,"Жесты и удержания")
            .item("Значок приложения","Оформление ярлыка Tsuna",()->LauncherIconPicker.show(h));
        new Group("menu","Приложение","Запуск, виджеты и данные")
            .tab(12,"Начальный экран и системные панели").tab(14,"Уведомления и виджеты")
            .item("Восстановление файлов","Резервные копии тегов",()->h.tagEditor.recoveryMenu())
            .item("Подробные параметры",h.prefs.getBoolean("tsunaAdvanced",false)?"Включены":"Выключены",()->{
                h.prefs.edit().putBoolean("tsunaAdvanced",!h.prefs.getBoolean("tsunaAdvanced",false)).apply();
                groups.clear();catalogue();render();
            });
    }
    void analysis(){
        h.actionSheet("Анализ музыки","Темп и настроение",new String[]{"Вручную","При зарядке","Когда музыка остановлена"},null,i->{
            if(h.mixTask!=null)h.mixTask.cancel(true);
            h.analysisGeneration++;h.mixAnalyzing=false;h.autoAnalysisPaused=i==0;
            h.prefs.edit().putInt("tsunaAnalysisMode",i).putBoolean("analysisPaused",i==0).apply();
            h.scheduleAnalysis();
        });
    }
    void section(String text){
        TextView label=h.text(text,13,h.accent);
        label.setTypeface(FontCatalog.medium(h.fontStyle));
        label.setPadding(dp(6),dp(16),dp(4),dp(8));
        h.add(list,label);
    }
    void range(String title,String key,int min,int max,int value,String unit){
        h.audioValueSlider(list,title,min,max,Math.max(min,Math.min(max,h.designInt(key,value))),n->n+unit,n->{
            h.prefs.edit().putInt(key,n).apply();
            h.parkedPlayer=null;h.parkedFolders.clear();
            h.loadDesign();
        });
    }
    void flag(String title,String key,boolean initial){
        Switch sw=h.museSwitch();
        sw.setText(title);sw.setTextSize(15);sw.setTextColor(h.fg);
        sw.setMinimumHeight(dp(50));sw.setChecked(h.designFlag(key,initial));
        sw.setOnCheckedChangeListener((v,on)->{
            h.prefs.edit().putBoolean(key,on).apply();
            h.parkedPlayer=null;h.parkedFolders.clear();h.loadDesign();h.applyWindowBehavior();
        });
        h.add(list,sw);
    }
    void direct(int id){
        if(id==2){
            section("Подбор треков");
            range("Степень случайности","waveRandomness",0,100,35,"%");
        }
        if(id==4){
            section("Шапка папок");
            h.audioValueSlider(list,"Высота шапки папок",50,135,LibraryStyle.global(h,"Папки"),n->n+"%",n->{h.libraryPrefs().edit().putInt("hero.Папки",n).apply();h.parkedFolders.clear();});
            section("Поведение списка");
            flag("Открывать плеер при выборе трека","openPlayerOnTrackTap",false);
            flag("Переносить действия вниз при прокрутке","floatingLibraryActions",true);
        }
    }
    void open(int id){
        if(h.screenAnimating)return;
        h.hubY=0;h.hubGroup=id;h.transitionDirection=1;h.build();
    }
    void render(){
        list.removeAllViews();
        String q=h.hubQuery.toLowerCase(Locale.ROOT).trim();
        boolean inside=q.isEmpty()&&h.hubGroup>=0&&h.hubGroup<groups.size();
        heading.setText(inside?groups.get(h.hubGroup).name:"Настройки");
        search.setVisibility(View.VISIBLE);
        ArrayList<EngineUi.Entry> rows=new ArrayList<>();
        if(inside){
            Group g=groups.get(h.hubGroup);
            for(Entry e:g.entries)rows.add(new EngineUi.Entry(g.icon,e.title,e.detail,e.open));
            h.add(list,EngineUi.settingsRows(h,rows,false));
            direct(h.hubGroup);
            return;
        }
        int[] order={1,2,4,5,0,3,6};
        HashSet<String> seen=new HashSet<>();
        if(q.isEmpty()){
            h.recentSettings(list,null);
            section("Экраны и поведение");
            for(int i:order){
                Group g=groups.get(i);final int id=i;
                rows.add(new EngineUi.Entry(g.icon,g.name,g.caption,()->open(id)));
            }
        }else{
            for(int i:order){Group g=groups.get(i);for(Entry e:g.entries)if((g.name+" "+e.title+" "+e.detail).toLowerCase(Locale.ROOT).contains(q)&&seen.add(e.title))
                rows.add(new EngineUi.Entry(g.icon,e.title,g.name,e.open));}
            for(String[] e:h.SETTINGS_INDEX){
                if(!e[1].toLowerCase(Locale.ROOT).contains(q)||!seen.add(e[1])||!h.visibleSetting(e[2]))continue;
                int tab=Integer.parseInt(e[0]);
                rows.add(new EngineUi.Entry("search",e[1],h.editorNames[tab],()->{h.pendingSetting=e[2];h.openEditorTab(tab);}));
            }
        }
        if(rows.isEmpty())h.add(list,h.text("Ничего не найдено",16,h.muted));
        else h.add(list,EngineUi.settingsRows(h,rows,q.isEmpty()));
    }
}
