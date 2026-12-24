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
        LinearLayout bar=h.horizontal();
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(h.glyph("back",h.fg,22,h::onBackPressed),new LinearLayout.LayoutParams(dp(44),dp(48)));
        heading=h.text("Настройки",26,h.fg);
        heading.setTypeface(FontCatalog.medium(h.fontStyle));
        h.weighted(bar,heading);
        h.add(h.body,bar);
        search=h.museField();
        search.setSingleLine(true);
        search.setHint("Поиск по настройкам");
        search.setHintTextColor(h.muted);
        search.setTextColor(h.fg);
        search.setTextSize(15);
        search.setPadding(dp(16),0,dp(16),0);
        search.setBackground(h.shape(h.panel,16));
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
        new Group("eq","Звук","Эквалайзер и переходы")
            .item("Переходы между треками","Кроссфейд, длительность и кривые",h::transitionControls)
            .item("Эквалайзер","Частоты, пресеты, баланс и аудиодвижок",()->h.go("eq"))
            .item("Таймер сна","Остановить музыку через заданное время",h::sleepDialog)
            .item("Диагностика аудиотракта","Исходный файл, DSP и доступные аудиоустройства",h::showOutputInfo)
            .item("ReplayGain","Режим, предусиление и Peak",()->DeAudioDiagnostics.replayGain(h));
        new Group("play","Плеер","Обложка, кнопки и текст песни")
            .tab(1,"Зеркало, стекло и размер обложки")
            .tab(3,"Кнопки и быстрые действия").tab(4,"Волна и ползунок")
            .tab(7,"Мини-плеер и нижнее меню").tab(11,"Синхронизация и оформление")
            .tab(10,"Порядок и интервалы блоков");
        new Group("mix","ЦУНАМИ","Подборки и сила перемешивания")
            .item("Случайность","От знакомого порядка до полного перемешивания",h::randomnessDialog)
            .item("Фильтры волны","Жанры, темп, годы и настроение",h::tsunamiAllFilters)
            .item("Правила для папок","Языки и жанры",h::waveFolderRules)
            .item("Анализ музыки","Когда определять темп и настроение",this::analysis)
            .tab(8,"Оформление экрана волны");
        new Group("search","Открытия","Похожие артисты, релизы и Murglar")
            .item("Музыка из интернета",TsunaCatalog.enabled(h)?"Подключена":"Отключена",()->{
                TsunaCatalog.setEnabled(h,!TsunaCatalog.enabled(h));groups.clear();catalogue();render();
            })
            .item("Источники Murglar","Подключить папки и сервисы",()->MurglarFeed.settings(h))
            .item("Новые релизы","Избранные исполнители",()->TsunaDiscovery.showReleases(h))
            .item("Хочу послушать","Сохранённые рекомендации",()->TsunaDiscovery.saved(h));
        new Group("folder","Медиатека","Музыкальные папки и списки")
            .item("Музыкальные папки","Выбрать корневую папку",h::chooseRoot)
            .item("Обновить медиатеку","Проверить аудиофайлы",h::requestLibrary)
            .tab(6,"Сетка, строки и обложки")
            .item("Восстановление файлов","Резервные копии тегов",()->h.tagEditor.recoveryMenu());
        new Group("editor","Внешний вид","Цвета, шрифты и движения")
            .tab(0,"Палитра, фон и стекло").tab(2,"Типографика и данные трека")
            .tab(5,"Анимации и вибрация").tab(13,"Жесты и удержания")
            .item("Значок приложения","Оформление Tsuna",()->LauncherIconPicker.show(h));
        new Group("menu","Приложение","Запуск, виджеты и резервные копии")
            .tab(12,"Начальный экран и системные панели").tab(14,"Уведомления и виджеты")
            .tab(9,"Сохранить или импортировать оформление")
            .item("Подробные настройки",h.prefs.getBoolean("tsunaAdvanced",false)?"Включены":"Выключены",()->{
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
    int expandedGroup=-1;
    void direct(int id){
        switch(id){
            case 0:
                section("Воспроизведение");
                flag("Предыдущий трек с начала","previousRestart",true);
                break;
            case 1:
                h.add(list,h.settingsLink("editor","Вид плеера","Размер, материал и смена обложки",()->new AppearanceStudio(h)));
                section("Обложка");
                if(!h.fullBleed())range("Размер обложки","playingArtSize",55,100,86,"%");
                range("Масштаб на паузе","pausedArtSize",101,112,105,"%");
                range("Смена обложки","artTransitionMs",240,1000,540," мс");
                if(!h.fullBleed())range("Скругление","radius",0,60,16," dp");
                section("Отражение");
                range("Яркость","playerMirrorOpacity",0,100,55,"%");
                range("Глубина","playerMirrorDepth",0,100,22,"%");
                range("Рассеивание","playerMirrorDiffusion",0,100,70,"%");
                section("Под обложкой");
                flag("Фото исполнителя","artistPhoto",true);
                flag("Название альбома","showAlbum",true);
                flag("Громкость","playerVolume",false);
                flag("Формат и битрейт","audioInfoVisible",true);
                flag("Следующий трек","upNextVisible",true);
                break;
            case 2:
                section("Вид ЦУНАМИ");
                for(int n=0;n<AppearanceStudio.scenes.length;n++){
                    int mode=n;String name=AppearanceStudio.scenes[n];
                    boolean active=h.designInt("waveScene",0)==n;
                    h.add(list,h.settingsLink("mix",name,active?"Выбрано":n==1?"Движущаяся вода и отражение":n==2?"Световые волны":"Портрет и мягкий свет",()->{
                        h.prefs.edit().putInt("waveScene",mode).apply();h.parkedFolders.clear();render();
                    }));
                }
                section("Подбор треков");
                range("Степень случайности","waveRandomness",0,100,35,"%");
                LinearLayout modes=h.horizontal();
                String[] labels={"Близкое","Микс","Хаос"};
                int[] amounts={10,45,100};
                for(int i=0;i<3;i++){
                    final int n=i;
                    h.weighted(modes,h.button(labels[i],()->{
                        h.prefs.edit().putInt("waveRandomness",amounts[n]).apply();render();
                    }));
                }
                h.add(list,modes);
                h.gap(list,8);
                h.add(list,h.text("Слева больше знакомых треков. Справа порядок почти случайный. Новая очередь появится после встряхивания.",13,h.muted));
                break;
            case 3:
                section("Подключения");
                h.add(list,h.settingsLink("folder","Сервисы Murglar","Открыть папки и послушать фрагменты",()->ServiceLibrary.show(h)));
                break;
            case 4:
                section("Высота шапок");
                h.add(list,h.text("100% — исходный размер. Индивидуальная высота настраивается внутри раздела через «Вид списка».",13,h.muted));
                for(String kind:LibraryStyle.HEADER_KINDS){
                    h.audioValueSlider(list,kind,50,135,LibraryStyle.global(h,kind),n->n+"%",n->{
                        h.libraryPrefs().edit().putInt("hero."+kind,n).apply();h.parkedFolders.clear();
                    });
                }
                h.add(list,h.button("Вернуть размеры по умолчанию",()->{
                    for(String kind:LibraryStyle.HEADER_KINDS)h.libraryPrefs().edit().remove("hero."+kind).apply();
                    render();
                }));
                section("Список");
                range("Размер названий","listText",12,22,16," sp");
                range("Скругление обложек","listRadius",0,28,14," dp");
                break;
            case 5:
                section("Фон и текст");
                flag("Цвета обложки","artColors",true);
                range("Затемнение","dim",0,100,65,"%");
                range("Размер названия","textSize",16,32,25," sp");
                section("Движение");
                flag("Анимации","motion",true);
                flag("Свайп назад","screenSwipeBack",true);
                range("Длительность","motionDuration",120,600,300," мс");
                break;
            case 6:
                section("Экран");
                flag("Не выключать экран","keepScreen",false);
                flag("Подписи скрыты в нижнем меню","navIconsOnly",true);
                break;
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
        search.setVisibility(inside?View.GONE:View.VISIBLE);
        if(q.isEmpty()&&!inside){
            h.add(list,h.settingsLink("editor","Настройки интерфейса",h.deProfiles.name(),()->DeSettings.open(h,DeSettings.THEMES)));
            h.add(list,h.settingsLink("editor","Оформление",(h.fullBleed()?"От края до края":"Классический")+"  ·  "+(h.liquid()?"Стекло":"Матовый")+"  ·  "+AppearanceStudio.transitions[Math.max(0,Math.min(AppearanceStudio.effects.length-1,h.designInt("artTransition",0)))],()->new AppearanceStudio(h)));
            h.gap(list,8);
        }
        if(inside){
            int id=h.hubGroup;
            Group g=groups.get(id);
            if(id==0||id==3||id==4)for(Entry e:g.entries)
                h.add(list,h.settingsLink("forward",e.title,e.detail,e.open));
            direct(id);
            if(id!=0&&id!=3&&id!=4){
                if(id==1){
                    boolean expanded=expandedGroup==id;
                    h.add(list,h.settingsLink("editor",expanded?"Свернуть":"Подробные настройки",g.caption,()->{
                        expandedGroup=expanded?-1:id;render();if(h.motion){list.setAlpha(.65f);NativeMotion.transform(list,0,0,1,1,230,null);}
                    }));
                    if(!expanded)return;
                }else section(id==2?"Выбор музыки и вид волны":id==5?"Стиль и управление":"Система");
                for(Entry e:g.entries){
                    if(id==2&&e.title.equals("Случайность"))continue;
                    h.add(list,h.settingsLink("forward",e.title,e.detail,e.open));
                }
            }
            return;
        }
        expandedGroup=-1;
        if(!q.isEmpty()&&"оформление материал стекло матовый куб веер классический цунами".contains(q))
            h.add(list,h.settingsLink("editor","Оформление",(h.fullBleed()?"От края до края":"Классический")+"  ·  "+(h.liquid()?"Стекло":"Матовый")+"  ·  "+AppearanceStudio.transitions[Math.max(0,Math.min(AppearanceStudio.effects.length-1,h.designInt("artTransition",0)))],()->new AppearanceStudio(h)));
        int[] order={1,5,0,2,4,3,6};
        LinearLayout block=null;
        HashSet<String> seen=new HashSet<>();
        for(int i:order){
            Group g=groups.get(i);
            final int id=i;
            if(q.isEmpty()){
                if(i==1||i==0||i==4){
                    section(i==1?"Экран и управление":i==0?"Воспроизведение":"Музыка и приложение");
                    block=h.vertical();block.setBackground(h.shape(h.panel,19));h.add(list,block);
                }
                LinearLayout row=h.horizontal();row.setPadding(dp(15),dp(8),dp(12),dp(8));
                row.setMinimumHeight(dp(58));
                TextView icon=h.glyph(g.icon,h.accent,21,()->open(id));icon.setClickable(false);icon.setFocusable(false);
                row.addView(icon,dp(26),dp(32));h.gap(row,12);
                LinearLayout copy=h.vertical();
                TextView name=h.text(g.name,16,h.fg);name.setTypeface(FontCatalog.medium(h.fontStyle));h.add(copy,name);
                TextView detail=h.text(g.caption,12,h.muted);detail.setMaxLines(2);h.add(copy,detail);
                h.weighted(row,copy);row.addView(h.text("›",22,h.muted));
                row.setOnClickListener(v->open(id));h.press(row);h.add(block,row);
            }else for(Entry e:g.entries)if((g.name+" "+e.title+" "+e.detail).toLowerCase(Locale.ROOT).contains(q)&&seen.add(e.title))
                h.add(list,h.settingsLink(g.icon,e.title,g.name,e.open));
        }
        if(q.isEmpty())return;
        for(String[] e:h.SETTINGS_INDEX){
            if(!e[1].toLowerCase(Locale.ROOT).contains(q)||!seen.add(e[1])||!h.visibleSetting(e[2]))continue;
            int tab=Integer.parseInt(e[0]);
            h.add(list,h.settingsLink("search",e[1],h.editorNames[tab],()->{
                h.pendingSetting=e[2];h.openEditorTab(tab);
            }));
        }
        if(list.getChildCount()==0)h.add(list,h.text("Ничего не найдено",16,h.muted));
    }
}
