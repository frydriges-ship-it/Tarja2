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
        TextView heading=h.text("Настройки",26,h.fg);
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
            .item("Таймер сна","Остановить музыку через заданное время",h::sleepDialog);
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
    void render(){
        list.removeAllViews();
        String q=h.hubQuery.toLowerCase(Locale.ROOT).trim();
        for(int i=0;i<groups.size();i++){
            Group g=groups.get(i);
            final int id=i;
            boolean browsing=q.isEmpty();
            boolean expanded=browsing&&h.hubGroup==i;
            if(browsing){
                View row=h.settingsLink(g.icon,g.name,g.caption,()->{
                    h.hubGroup=expanded?-1:id;
                    render();
                    if(!expanded)sc.post(()->sc.smoothScrollTo(0,list.getChildAt(id).getTop()));
                });
                LinearLayout section=h.vertical();
                h.add(section,row);
                h.add(list,section);
                if(expanded){
                    LinearLayout children=h.vertical();
                    children.setPadding(dp(12),0,0,dp(6));
                    for(Entry e:g.entries)h.add(children,h.settingsLink("forward",e.title,e.detail,e.open));
                    h.add(section,children);
                    if(h.motion){children.setAlpha(0f);children.setTranslationY(-dp(10));NativeMotion.transform(children,0,0,1,1,190,null);}
                }
            }else{
                for(Entry e:g.entries)if((g.name+" "+e.title+" "+e.detail).toLowerCase(Locale.ROOT).contains(q))
                    h.add(list,h.settingsLink(g.icon,e.title,g.name,e.open));
            }
        }
        if(!q.isEmpty()){
            HashSet<String> seen=new HashSet<>();
            for(String[] e:h.SETTINGS_INDEX){
                if(!e[1].toLowerCase(Locale.ROOT).contains(q)||!seen.add(e[2])||!h.visibleSetting(e[2]))continue;
                int tab=Integer.parseInt(e[0]);
                h.add(list,h.settingsLink("search",e[1],h.editorNames[tab],()->{
                    h.pendingSetting=e[2];h.openEditorTab(tab);
                }));
            }
            if(list.getChildCount()==0)h.add(list,h.text("Ничего не найдено",16,h.muted));
        }
    }
}
