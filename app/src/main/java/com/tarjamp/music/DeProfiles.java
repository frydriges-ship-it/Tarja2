package com.tarjamp.music;

import android.content.SharedPreferences;
import org.json.JSONObject;
import java.util.*;

/** Only appearance keys are copied. Music, playback, paths, tags and collections stay in place. */
final class DeProfiles {
    static final String[] NAMES=new String[DeThemeModel.COUNT];
    static {for(int i=0;i<NAMES.length;i++)NAMES[i]=DeThemeModel.name(i);}
    static final String ACTIVE="de.active";
    final MainActivity h;
    DeProfiles(MainActivity h){this.h=h;}
    int active(){return DeThemeModel.normalize(h.prefs.getInt(ACTIVE,0));}
    String name(){return NAMES[active()];}
    static boolean full(int id){return DeThemeModel.full(id);}
    static boolean light(int id){return DeThemeModel.light(id);}
    String work(int id){return "de.work."+id;}
    String baseline(int id){return "de.default."+id;}
    String prefix(int id){return "de.preset."+id+".";}
    static boolean designKey(String key){
        return Arrays.asList(MainActivity.THEME_KEYS).contains(key)
            && !Arrays.asList("lyricsAuto","lyricsKeepScreen","immersiveMode","layoutSelected").contains(key);
    }
    static boolean libraryKey(String k){
        if(k.equals("grid")||k.startsWith("hero.")||k.startsWith("appearance.")||k.startsWith("dirArt:")||k.startsWith("dirColumns:"))return true;
        for(String p:LibraryGeometry.KEYS)if(k.startsWith(p+":"))return true;
        return false;
    }
    static void put(JSONObject j,String key,Object value){try{j.put(key,value);}catch(Exception e){throw new IllegalArgumentException(e);}}
    static void write(SharedPreferences.Editor ed,String key,Object value){
        if(value instanceof Boolean)ed.putBoolean(key,(Boolean)value);
        else if(value instanceof Number)ed.putInt(key,((Number)value).intValue());
        else if(value instanceof String)ed.putString(key,(String)value);
    }
    JSONObject capture(){
        JSONObject d=new JSONObject(),l=new JSONObject(),result=new JSONObject();
        for(Map.Entry<String,?> e:h.prefs.getAll().entrySet())if(designKey(e.getKey()))put(d,e.getKey(),e.getValue());
        for(Map.Entry<String,?> e:h.libraryPrefs().getAll().entrySet())if(libraryKey(e.getKey()))put(l,e.getKey(),e.getValue());
        put(result,"schema",2);put(result,"themeId",active());put(result,"design",d);put(result,"library",l);return result;
    }
    static JSONObject factory(int id){
        boolean light=light(id);
        JSONObject d=new JSONObject(),result=new JSONObject();
        put(d,"theme",light?"Porcelain":"Midnight");put(d,"fullBleedMuse",full(id));put(d,"darkLiquidGlass",false);
        put(d,"skinBackground",light?0xfff4f2ef:0xff101113);put(d,"skinPanel",light?0xffe6e2de:0xff202124);
        put(d,"skinText",light?0xff20212a:0xfff5f4f2);put(d,"skinMuted",light?0xff62636b:0xffa4a4aa);
        put(d,"accent",light?0xff354d9e:0xffe6e2dc);put(d,"playingArtSize",full(id)?100:86);
        put(d,"pausedArtSize",105);put(d,"radius",16);put(d,"motion",true);put(d,"screenMotion",true);
        put(d,"screenSwipeBack",true);put(d,"motionDuration",380);put(d,"artTransitionMs",540);
        put(d,"playerBlocks","cover,counter,info,seek,controls,tools,volume,footer");
        put(d,"globalArtBackdrop",false);put(d,"artColors",!light);put(d,"playerBackdropMode",light?2:1);
        put(d,"dockFrost",!light);put(d,"seekDesign",5);put(d,"seekBehavior",1);put(d,"waveHeight",44);
        int family=DeThemeModel.family(id);
        if(family==2){ // Glass: a distinct translucent control panel with art-driven backdrop.
            put(d,"playingArtSize",83);put(d,"radius",28);put(d,"blur",78);put(d,"gradient",true);put(d,"artColors",!light);put(d,"artButtonTint",true);put(d,"playerBackdropMode",light?2:1);put(d,"textSize",28);put(d,"playerSpacing",10);put(d,"deGlassIntensity",72);
            put(d,"playerBlocks","cover,info,controls,seek,tools,footer,counter,volume");
        }else if(family==3){ // Analog: compact artwork, meter and technical transport.
            put(d,"skinBackground",light?0xffeee7d8:0xff211d18);put(d,"skinPanel",light?0xffd9cdb7:0xff302a22);put(d,"skinText",light?0xff28221b:0xfff3e5c7);put(d,"skinMuted",light?0xff675c4d:0xffc4b095);put(d,"accent",light?0xff80501e:0xffefb66a);put(d,"playingArtSize",78);put(d,"radius",5);put(d,"secondaryStyle",3);put(d,"artColors",false);put(d,"playerSpacing",8);put(d,"playerBlocks","cover,info,seek,controls,tools,footer,counter,volume");
        }else if(family==4){ // Cinema: large title above artwork, wider visual field.
            put(d,"playingArtSize",100);put(d,"textSize",31);put(d,"subtitleSize",17);put(d,"artistPhoto",false);put(d,"coverTop",0);put(d,"radius",6);put(d,"artColors",!light);put(d,"gradient",true);put(d,"blur",42);put(d,"artTransitionMs",850);put(d,"playerSpacing",6);
            put(d,"playerBlocks","info,cover,seek,controls,tools,footer,counter,volume");
        }else if(family==5){ // Minimal: low visual cost, small cover, compact transport.
            put(d,"playingArtSize",65);put(d,"radius",12);put(d,"buttonSize",52);put(d,"sideButtonSize",42);put(d,"playerSpacing",5);put(d,"artistPhoto",false);put(d,"gradient",false);put(d,"artColors",false);put(d,"coverShadow",false);put(d,"seekDesign",0);put(d,"playerMirrorOpacity",0);put(d,"playerBlocks","info,cover,seek,controls,tools,footer,counter,volume");
        }else if(family==6){ // Spectrum: signal panel embedded next to the seek and transport.
            put(d,"playingArtSize",72);put(d,"radius",8);put(d,"waveHeight",40);put(d,"artColors",false);put(d,"playerSpacing",6);put(d,"playerBlocks","info,cover,seek,controls,footer,tools,counter,volume");
        }
        put(result,"schema",2);put(result,"themeId",id);put(result,"design",d);put(result,"library",new JSONObject());return result;
    }
    void initialize(){
        if(h.prefs.contains(ACTIVE))return;
        int id=(h.prefs.getBoolean("fullBleedMuse",true)?0:2)+(!h.prefs.getBoolean("darkLiquidGlass",true)&&"Porcelain".equals(h.prefs.getString("theme","Midnight"))?1:0);
        // Keep the installed appearance exactly as it is, including local library sizing overrides.
        String old=capture().toString();
        h.prefs.edit().putInt(ACTIVE,id).putString(work(id),old).putString("de.previous.1.7.1",old).apply();
    }
    JSONObject parse(String raw,int id){try{JSONObject j=new JSONObject(raw);if(j.optInt("schema",1)>2||j.optJSONObject("design")==null||j.optJSONObject("library")==null)throw new IllegalArgumentException();return j;}catch(Exception e){return factory(id);}}
    JSONObject defaults(){return parse(h.prefs.getString(baseline(active()),factory(active()).toString()),active());}
    void apply(JSONObject profile,int id,boolean switchTheme){
        JSONObject d=profile.optJSONObject("design"),l=profile.optJSONObject("library");
        if(d==null||l==null)return;
        SharedPreferences.Editor ed=h.prefs.edit();
        if(switchTheme)ed.putString(work(active()),capture().toString());
        for(String key:MainActivity.THEME_KEYS)if(designKey(key)){ed.remove(key);write(ed,key,d.opt(key));}
        ed.putInt(ACTIVE,id).putBoolean("fullBleedMuse",full(id));
        SharedPreferences lp=h.libraryPrefs();SharedPreferences.Editor le=lp.edit();
        for(String key:lp.getAll().keySet())if(libraryKey(key))le.remove(key);
        for(Iterator<String> it=l.keys();it.hasNext();){String k=it.next();if(libraryKey(k))write(le,k,l.opt(k));}
        le.apply();ed.apply();
        h.designUndo.clear();h.designRedo.clear();h.designBefore=null;h.parkedPlayer=null;h.parkedFolders.clear();
    }
    void select(int id){if(id>=0&&id<NAMES.length&&id!=active())apply(parse(h.prefs.getString(work(id),factory(id).toString()),id),id,true);}
    void restore(boolean factory){apply(factory?factory(active()):defaults(),active(),false);}
    void resetKeys(Collection<String> keys){
        JSONObject d=defaults().optJSONObject("design");SharedPreferences.Editor e=h.prefs.edit();
        for(String k:keys)if(designKey(k)&&!k.equals("fullBleedMuse")){e.remove(k);write(e,k,d.opt(k));}
        e.apply();
    }
    void resetLibraryHeader(String kind){JSONObject l=defaults().optJSONObject("library");SharedPreferences p=h.libraryPrefs();SharedPreferences.Editor e=p.edit();String base="hero."+kind;
        for(String k:p.getAll().keySet())if(k.equals(base)||k.startsWith(base+":"))e.remove(k);
        for(Iterator<String> it=l.keys();it.hasNext();){String k=it.next();if(k.equals(base)||k.startsWith(base+":"))write(e,k,l.opt(k));}e.apply();}
    ArrayList<String> presets(){ArrayList<String> names=new ArrayList<>();String p=prefix(active());for(String k:h.prefs.getAll().keySet())if(k.startsWith(p))names.add(k.substring(p.length()));Collections.sort(names,String.CASE_INSENSITIVE_ORDER);return names;}
    String raw(String n){return h.prefs.getString(prefix(active())+n,factory(active()).toString());}
    void save(String n,String raw){h.prefs.edit().putString(prefix(active())+n,raw).apply();}
    void remove(String n){h.prefs.edit().remove(prefix(active())+n).apply();}
    void makeDefault(String raw,String n){h.prefs.edit().putString(baseline(active()),raw).putString("de.defaultName."+active(),n).apply();}
    String defaultName(){return h.prefs.getString("de.defaultName."+active(),"Заводская тема");}
}
