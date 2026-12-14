package com.tarjamp.music;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;

/** A local discovery feed: honest recommendations using catalog and listening history. */
final class DiscoveryFeed {
 static final java.util.concurrent.ExecutorService RANK=java.util.concurrent.Executors.newSingleThreadExecutor();
 final MainActivity host; int rankGeneration; LinearLayout content,localContent; ScrollView scroll; OnlineDiscovery online; long stamp=Long.MIN_VALUE,activeTrack=Long.MIN_VALUE;final long rotation;long lastFeatured;Random random;
 final int[] colors={0xff594996,0xff265d89,0xffa15158,0xff22756c,0xff91603c,0xff534a77};
 DiscoveryFeed(MainActivity host){this.host=host;rotation=System.nanoTime();lastFeatured=host.prefs.getLong("discoveryLastFeatured",Long.MIN_VALUE);random=new Random(rotation);}
 int dp(float v){return host.dp(v);}
 TextView words(String s,int size,int color){TextView t=host.text(s,size,color);t.setMaxLines(2);t.setEllipsize(TextUtils.TruncateAt.END);return t;}
 void add(LinearLayout p,View v){host.add(p,v);}
 void gap(LinearLayout p,int n){host.gap(p,n);}
 void mount(LinearLayout parent){
   LinearLayout header=host.horizontal();header.setGravity(Gravity.CENTER_VERTICAL);TextView title=words("Что послушать",28,host.fg);title.setTypeface(FontCatalog.medium(host.fontStyle));host.weighted(header,title);
   header.addView(host.glyph("search",host.fg,23,host::globalSearch),new LinearLayout.LayoutParams(dp(42),dp(46)));header.addView(host.glyph("refresh",host.fg,21,()->{stamp=Long.MIN_VALUE;refreshIfChanged();if(online!=null&&online.attached)online.refresh(true);}),new LinearLayout.LayoutParams(dp(38),dp(46)));add(parent,header);
   LinearLayout tabs=host.horizontal();
   tabs.setGravity(Gravity.CENTER_VERTICAL);
   add(parent,tabs);
   scroll=new ScrollView(host);
   scroll.setVerticalScrollBarEnabled(false);
   scroll.setClipToPadding(false);
   LinearLayout page=host.vertical();
   page.setPadding(dp(2),dp(10),dp(2),dp(20)+host.dockOverlapPx());
   scroll.addView(page);
   parent.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
   content=localContent=host.vertical();
   add(page,content);
   online=new OnlineDiscovery(host);

   String[] names={"Для тебя","Онлайн","Murglar"};
   TextView[] buttons=new TextView[3];
   int[] active={0},positions=new int[2];
   for(int i=0;i<3;i++){
       final int index=i;
       TextView button=host.button(names[i],()->{
           if(index==2){online.stop(true);ServiceLibrary.show(host);return;}
           if(active[0]==index){scroll.smoothScrollTo(0,0);return;}
           positions[active[0]]=scroll.getScrollY();
           active[0]=index;
           if(index==0)online.stop(true);else if(online.root==null)online.mount(page);
           content.setVisibility(index==0?View.VISIBLE:View.GONE);
           if(online.root!=null)online.root.setVisibility(index==1?View.VISIBLE:View.GONE);
           for(int j=0;j<2;j++)style(buttons[j],j==index);
           scroll.post(()->scroll.scrollTo(0,positions[index]));
           if(host.motion){
               View incoming=index==0?content:online.root;
               NativeMotion.cancelView(incoming);
               incoming.setTranslationX(dp(24)*(index==0?-1:1));
               incoming.setAlpha(.45f);
               NativeMotion.transform(incoming,0,0,1f,1f,230,null);
           }
       });
       buttons[i]=button;style(button,i==0);
       if(i>0)gap(tabs,6);host.weighted(tabs,button);
   }
   refreshIfChanged();
 }
 void style(TextView t,boolean selected){
   t.setTextSize(13);t.setSingleLine(true);t.setMinimumHeight(dp(42));t.setPadding(dp(4),0,dp(4),0);
   t.setTextColor(selected?host.readable(host.accent):host.fg);
   t.setBackground(host.shape(selected?host.accent:host.panel,18));
   t.setSelected(selected);
 }
 long signature(){long s=host.tracks.size()*31L+host.favorites.hashCode();if(!host.tracks.isEmpty())s=s*31+host.tracks.get(host.tracks.size()-1).id;return s;}
 void playbackChanged(Track t){if(online!=null)online.localPlayback(t);long id=t==null?-1:t.id;if(activeTrack==Long.MIN_VALUE){activeTrack=id;return;}if(activeTrack==id)return;activeTrack=id;refreshIfChanged();}
 void refreshIfChanged(){if(content==null)return;long next=signature();if(next==stamp)return;stamp=next;if(online!=null&&online.attached)online.refresh(false);int y=scroll.getScrollY();content.removeAllViews();render();scroll.post(()->scroll.scrollTo(0,y));}
 void section(String heading,String sub){TextView t=words(heading,24,host.fg);t.setTypeface(FontCatalog.medium(host.fontStyle));add(content,t);if(!sub.isEmpty())add(content,words(sub,12,host.muted));gap(content,12);}
 LinearLayout rail(){HorizontalScrollView h=new HorizontalScrollView(host);h.setHorizontalScrollBarEnabled(false);h.setClipToPadding(false);h.setFillViewport(false);LinearLayout row=host.horizontal();row.setGravity(Gravity.TOP);h.addView(row,new FrameLayout.LayoutParams(-2,-2));add(content,h);return row;}
 GradientDrawable gradient(int a,int b,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(radius));return d;}
 ImageView art(Track track,int radius){ImageView image=new ImageView(host);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setBackground(host.shape(host.panel,radius));image.setClipToOutline(true);host.loadThumb(image,track);return image;}
 void click(View v,Runnable r){v.setOnClickListener(x->r.run());host.press(v);}
 void play(List<Track> queue,int index){if(host.service==null||queue.isEmpty())return;host.startService(new Intent(host,PlayerService.class));host.service.setQueue(new ArrayList<>(queue),Math.max(0,Math.min(index,queue.size()-1)),false);host.refresh();}
 void shortcut(LinearLayout row,String title,String sub,Track track,Runnable run){LinearLayout item=host.horizontal();item.setGravity(Gravity.CENTER_VERTICAL);ImageView image=art(track,10);item.addView(image,new LinearLayout.LayoutParams(dp(52),dp(52)));gap(item,8);LinearLayout labels=host.vertical();TextView name=words(title,15,host.fg);name.setTypeface(FontCatalog.medium(host.fontStyle));add(labels,name);add(labels,words(sub,11,host.muted));host.weighted(item,labels);row.addView(item,new LinearLayout.LayoutParams(0,dp(66),1));click(item,run);}
 void banner(LinearLayout row,String sub,String title,int index,Runnable run){int tint=host.designInt("tsunamiCarouselStyle",0)==1?0xff434750:colors[Math.floorMod(index,colors.length)];int width=Math.max(180,Math.round((host.getResources().getConfiguration().screenWidthDp-32)*Math.min(.96f,.32f+host.designInt("tsunamiCarouselSpacing",59)/100f)));int height=host.designInt("tsunamiCarouselHeight",100);
   FrameLayout card=new FrameLayout(host);card.setBackground(gradient(tint,host.blend(tint,0xff171625,.38f),18));card.setClipToOutline(true);
   card.addView(new WaveArt(host,tint),new FrameLayout.LayoutParams(-1,-1));LinearLayout labels=host.vertical();labels.setGravity(Gravity.CENTER);labels.setPadding(dp(12),dp(5),dp(12),dp(5));
   if(host.designFlag("tsunamiCarouselHint",true)){TextView hint=words(sub,13,0xffe6dff3);hint.setGravity(Gravity.CENTER);add(labels,hint);}TextView name=words("▶  "+title,Math.max(13,Math.round(22*host.designInt("tsunamiCarouselScale",100)/100f)),Color.WHITE);name.setGravity(Gravity.CENTER);name.setTypeface(FontCatalog.medium(host.fontStyle));add(labels,name);card.addView(labels,new FrameLayout.LayoutParams(-1,-1));row.addView(card,new LinearLayout.LayoutParams(dp(width),dp(height)));gap(row,10);click(card,run);
 }
 void wave(String source,String mood,String tempo,int decade,String genre,String region,int order){host.openRecommendationWave(source,mood,tempo,decade,genre,region,order);}
 List<Track> album(Track sample){ArrayList<Track> result=new ArrayList<>();String key=AlbumArtKey.group(sample.artist,sample.album);for(Track t:host.tracks)if(AlbumArtKey.group(t.artist,t.album).equals(key))result.add(t);result.sort(Comparator.comparingInt(t->t.trackNumber));return result;}
 ArrayList<Track> uniqueAlbums(List<Track> from,int limit){HashSet<String> seen=new HashSet<>();ArrayList<Track> out=new ArrayList<>();for(Track t:from){if(seen.add(AlbumArtKey.group(t.artist,t.album)))out.add(t);if(out.size()>=limit)break;}return out;}
 void albumRail(List<Track> choices){LinearLayout row=rail();int side=Math.max(116,Math.min(184,(host.getResources().getConfiguration().screenWidthDp-48)/2));for(Track t:uniqueAlbums(choices,10)){LinearLayout cell=host.vertical();cell.addView(art(t,11),new LinearLayout.LayoutParams(-1,dp(side)));gap(cell,7);TextView name=words(t.album.isEmpty()?t.title:t.album,16,host.fg);name.setTypeface(FontCatalog.medium(host.fontStyle));add(cell,name);add(cell,words(t.artist,13,host.muted));row.addView(cell,new LinearLayout.LayoutParams(dp(side),-2));gap(row,12);click(cell,()->play(album(t),0));cell.setOnLongClickListener(v->{host.openArtist(t.artist,"discover");return true;});}}
 void feature(Track t,String heading,String note){section(heading,note);FrameLayout hero=new FrameLayout(host);hero.setBackground(host.shape(host.panel,18));hero.setClipToOutline(true);ImageView large=art(t,18);hero.addView(large,new FrameLayout.LayoutParams(-1,-1));String key="artist:"+t.artist;host.coverWorker.execute(()->{Bitmap photo=host.customBitmap(key);if(photo!=null&&!photo.isRecycled())host.runOnUiThread(()->{if(large.isAttachedToWindow()&&!host.destroyed){large.setTag(key);large.setImageBitmap(photo);}});});
   View shade=new View(host);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x08000000,0x30000000,0xdf000000}));hero.addView(shade,new FrameLayout.LayoutParams(-1,-1));
   LinearLayout bottom=host.horizontal();bottom.setGravity(Gravity.BOTTOM);bottom.setPadding(dp(12),dp(12),dp(12),dp(12));ImageView small=art(t,8);bottom.addView(small,new LinearLayout.LayoutParams(dp(68),dp(68)));gap(bottom,10);LinearLayout labels=host.vertical();TextView artist=words(t.artist,21,Color.WHITE);artist.setTypeface(FontCatalog.medium(host.fontStyle));add(labels,artist);add(labels,words(t.album.isEmpty()?t.title:t.album,13,0xffe6e2eb));host.weighted(bottom,labels);TextView p=words("▶",23,Color.BLACK);p.setGravity(Gravity.CENTER);p.setBackground(host.shape(Color.WHITE,24));bottom.addView(p,new LinearLayout.LayoutParams(dp(48),dp(48)));p.setContentDescription("Слушать "+t.title);click(p,()->{List<Track> queue=album(t);play(queue,Math.max(0,queue.indexOf(t)));});hero.addView(bottom,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));content.addView(hero,new LinearLayout.LayoutParams(-1,dp(238)));click(hero,()->host.openArtist(t.artist,"discover"));gap(content,26);
 }
 static final class SetList{
   final String name;final ArrayList<Track> tracks;
   SetList(String name,List<Track> tracks){this.name=name;this.tracks=new ArrayList<>(tracks.subList(0,Math.min(40,tracks.size())));}
 }
 static final String[][] subjects={
   {"Города","москв|питер|петербург|ленинград|париж|лондон|берлин|город|moscow|paris|berlin|london|brooklyn|new york|city|tokyo|rome|vegas|california"},
   {"После полуночи","ноч|лун|звезд|звёзд|полноч|moon|midnight|night|stars|darkness"},
   {"В дороге","дорог|путь|поезд|шоссе|трасс|road|drive|train|highway|ride|wheels"},
   {"Море и дождь","мор[яе]|океан|волн|дожд|ливень|sea|oce[aá]n|rain|water|waves|storm"},
   {"О любви","любов|люблю|сердц|любим|love|heart|kiss|liebe|herz"},
   {"Огонь и пепел","огонь|огня|плам|пепел|fire|flame|burn|ashes|feuer"},
   {"Время","время|вчера|завтра|вечност|time|yesterday|tomorrow|forever|zeit"},
   {"В живом исполнении","live|concert|концерт|акустик|acoustic|unplugged"}
 };
 static final java.util.regex.Pattern[] patterns=new java.util.regex.Pattern[subjects.length];
 static {for(int i=0;i<patterns.length;i++)patterns[i]=java.util.regex.Pattern.compile("(?:^|[^\\p{L}])(?:"+subjects[i][1]+")",java.util.regex.Pattern.CASE_INSENSITIVE|java.util.regex.Pattern.UNICODE_CASE);}
 static void offer(List<SetList> result,String title,List<Track> list){
    if(list.size()<2)return;
    SetList next=new SetList(title,list);
    for(SetList shown:result){
        int common=0;
        for(Track t:next.tracks)if(shown.tracks.contains(t))common++;
        if(common*5>=4*Math.max(next.tracks.size(),shown.tracks.size()))return;
    }
    result.add(next);
 }
 static ArrayList<SetList> sets(List<Track> all,Map<String,?> history,Set<String> liked,Map<String,?> features,long seed){
    ArrayList<SetList> result=new ArrayList<>();
    ArrayList<Track> pool=new ArrayList<>(all);Collections.shuffle(pool,new Random(seed));
    ArrayList<ArrayList<Track>> topics=new ArrayList<>();for(int i=0;i<patterns.length;i++)topics.add(new ArrayList<>());
    Map<String,ArrayList<Track>> artists=new LinkedHashMap<>(),genres=new LinkedHashMap<>();
    ArrayList<Track> forgotten=new ArrayList<>(),fresh=new ArrayList<>();
    long cutoff=System.currentTimeMillis()-30L*86400000;
    for(Track t:pool){
        for(int i=0;i<patterns.length;i++)if(topics.get(i).size()<40&&patterns[i].matcher(t.title).find())topics.get(i).add(t);
        if(!t.artist.isEmpty()&&!t.artist.equals("Неизвестный артист"))artists.computeIfAbsent(t.artist,k->new ArrayList<>()).add(t);
        if(!t.genre.trim().isEmpty())genres.computeIfAbsent(t.genre,k->new ArrayList<>()).add(t);
        long last=TsunaIntelligence.n(history,"last:"+t.id);
        if(last==0)fresh.add(t);
        else if(last<cutoff&&(liked.contains(""+t.id)||TsunaIntelligence.n(history,"count:"+t.id)>=2))forgotten.add(t);
    }
    for(int i=0;i<patterns.length;i++)offer(result,subjects[i][0],topics.get(i));
    Collections.shuffle(result,new Random(seed+13));
    offer(result,"Давно не звучали",forgotten);
    if(fresh.size()<pool.size())offer(result,"Ещё не звучали",fresh);
    int limit=result.size()+3;
    for(String artist:artists.keySet()){offer(result,artist,artists.get(artist));if(result.size()>=limit)break;}
    limit=result.size()+2;
    for(String genre:genres.keySet()){offer(result,genre,genres.get(genre));if(result.size()>=limit)break;}
    ArrayList<Track> ranked=TsunaIntelligence.rank(pool,all,liked,history,features,seed);
    offer(result,"Для тебя",ranked);
    if(result.isEmpty())offer(result,"Из коллекции",pool);
    return result;
 }
 void openSet(SetList set){
    android.app.Dialog dialog=new android.app.Dialog(host);LinearLayout root=host.vertical();root.setPadding(dp(16),dp(12),dp(16),dp(12));
    add(root,words(set.name,22,host.fg));gap(root,8);
    add(root,host.button("Слушать · "+host.trackCount(set.tracks.size()),()->{dialog.dismiss();play(set.tracks,0);}));
    ScrollView scroll=new ScrollView(host);LinearLayout list=host.vertical();scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    for(int i=0;i<set.tracks.size();i++){
        Track t=set.tracks.get(i);int index=i;LinearLayout line=host.horizontal();line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(0,dp(6),0,dp(6));
        line.addView(art(t,9),dp(48),dp(48));gap(line,10);LinearLayout title=host.vertical();add(title,words(t.title,15,host.fg));add(title,words(t.artist,12,host.muted));
        host.weighted(line,title);click(line,()->{dialog.dismiss();play(set.tracks,index);});add(list,line);
    }
    host.showStyledSheet(dialog,root);dialog.getWindow().setLayout(-1,(int)(host.getResources().getDisplayMetrics().heightPixels*.78f));
 }
 void display(List<SetList> sets){
    content.removeAllViews();
    if(sets.isEmpty()){
        add(content,words("Для подборок нужны хотя бы два доступных трека.",15,host.muted));return;
    }
    for(SetList set:sets){
        LinearLayout row=host.horizontal();row.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading=words(set.name,20,host.fg);heading.setTypeface(FontCatalog.medium(host.fontStyle));host.weighted(row,heading);
        row.addView(words(set.tracks.size()+"  ›",14,host.accent));
        click(row,()->openSet(set));add(content,row);gap(content,8);
        LinearLayout strip=rail();
        for(int j=0;j<Math.min(4,set.tracks.size());j++){
            Track t=set.tracks.get(j);int pos=j;LinearLayout cell=host.vertical();
            int side=dp(Math.max(100,Math.min(158,(host.getResources().getConfiguration().screenWidthDp-54)/2.5f)));
            cell.addView(art(t,14),side,side);gap(cell,6);add(cell,words(t.title,14,host.fg));add(cell,words(t.artist,12,host.muted));
            click(cell,()->play(set.tracks,pos));strip.addView(cell,side,-2);gap(strip,12);
        }
        gap(content,20);
    }
 }
 void render(){
    final int ticket=++rankGeneration;
    if(host.tracks.isEmpty()){add(content,host.button("Выбрать музыкальную папку",host::chooseRoot));return;}
    ArrayList<Track> all=new ArrayList<>(host.tracks);Set<String> liked=new HashSet<>(host.favorites);
    final long seed=rotation+ticket;
    TextView note=words("Собираем подборки…",14,host.muted);add(content,note);
    RANK.execute(()->{
        Map<String,?> excluded=host.getSharedPreferences("mix-excluded",0).getAll();
        all.removeIf(t->Boolean.TRUE.equals(excluded.get(WaveSelection.key(t))));
        ArrayList<SetList> result=sets(all,host.historyPrefs().getAll(),liked,host.mixPrefs().getAll(),seed);
        host.runOnUiThread(()->{
            if(host.destroyed||host.discoveryFeed!=this||!host.page.equals("discover")||ticket!=rankGeneration)return;
            display(result);
        });
    });
 }
 static final class WaveArt extends View { final Paint p=new Paint(3);final Path path=new Path();final int tint;WaveArt(MainActivity h,int tint){super(h);this.tint=tint;} @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();for(int i=0;i<3;i++){float y=h*(.20f+i*.29f);path.reset();path.moveTo(-w*.1f,y);path.cubicTo(w*.25f,y+h*.54f,w*.50f,y-h*.48f,w*1.1f,y+h*.18f);path.lineTo(w*1.1f,h*1.3f);path.lineTo(-w*.1f,h*1.3f);path.close();p.setShader(new LinearGradient(0,y-h*.3f,w*.8f,y+h*.35f,new int[]{0x05ffffff,0x32ffffff,0x08ffffff},null,Shader.TileMode.CLAMP));c.drawPath(path,p);}p.setShader(null);}}
}
