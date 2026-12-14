package com.tarjamp.music;

import android.content.SharedPreferences;

/** Appearance independent of row geometry, so pinch zoom preserves it. */
final class LibraryStyle {
    static final String[] KEYS={"surface","alignment","roundArt","header","travel","tempo"};
    static final String[] HEADER_KINDS={"Папки","Артисты","Альбомы"};
    static String headerKind(MainActivity h){
        if(h.filter.equals("Папки")&&!h.rootFolders())return "Папки";
        if(h.selectedGroup==null)return null;
        if(h.filter.equals("Артисты"))return h.artistAlbumFilter==null?"Артисты":"Альбомы";
        return h.filter.equals("Альбомы")?"Альбомы":null;
    }
    static String instance(MainActivity h,String kind){
        String item=h.filter.equals("Папки")?h.folderPath:h.artistAlbumFilter!=null&&h.filter.equals("Артисты")?
            AlbumArtKey.group(h.selectedGroup,h.artistAlbumFilter):h.selectedGroup;
        return "hero."+kind+":"+item;
    }
    static int global(MainActivity h,String kind){return h.libraryPrefs().getInt("hero."+kind,100);}
    static int height(MainActivity h){
        String kind=headerKind(h);
        return kind==null?100:h.libraryPrefs().getInt(instance(h,kind),global(h,kind));
    }
    static void setHeight(MainActivity h,String kind,int value,boolean all){
        if(kind==null)return;
        SharedPreferences p=h.libraryPrefs();SharedPreferences.Editor edit=p.edit();
        if(all){
            String key="hero."+kind;
            for(String old:p.getAll().keySet())if(old.startsWith(key+":"))edit.remove(old);
            edit.putInt(key,value);
        }else if(value<0)edit.remove(instance(h,kind));
        else edit.putInt(instance(h,kind),value);
        edit.apply();h.parkedFolders.clear();
    }
    static String scope(MainActivity h,int k){
        if(k==3&&h.filter.equals("Артисты")&&h.selectedGroup!=null)return h.filter+":"+h.selectedGroup;
        String s=h.librarySettingScope();
        return s.equals(h.filter)?s+":index":s;
    }
    static int get(MainActivity h,int k){
        int fallback=0;
        if(k==3&&h.filter.equals("Папки"))fallback=1;
        if(k==3&&h.filter.equals("Артисты"))fallback=h.designInt("artistHeaderStyle",1);
        if(k==4)fallback=h.designInt("libraryScene",0);
        if(k==5)fallback=1;
        if(k==2&&h.filter.equals("Артисты")&&h.selectedGroup==null)fallback=1;
        SharedPreferences p=h.libraryPrefs();
        String key="appearance."+KEYS[k]+":";
        return Math.max(0,Math.min(k==1||k==2?1:2,p.getInt(key+scope(h,k),p.getInt(key+h.filter,fallback))));
    }
    static void store(MainActivity h,int[] values,boolean category){
        SharedPreferences p=h.libraryPrefs();
        SharedPreferences.Editor e=p.edit();
        for(int i=0;i<KEYS.length;i++){
            String prefix="appearance."+KEYS[i]+":";
            if(category){
                for(String key:p.getAll().keySet()){
                    if(key.startsWith(prefix+h.filter+":")||h.filter.equals("Папки")&&key.startsWith(prefix+"folder:"))e.remove(key);
                }
            }
            String key=prefix+(category?h.filter:scope(h,i));
            if(values==null)e.remove(key);
            else if(i!=3||h.artistProfileRoute()&&h.artistAlbumFilter==null||h.filter.equals("Папки"))e.putInt(key,values[i]);
        }
        e.apply();
        h.parkedFolders.clear();
    }
}
