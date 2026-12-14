package com.tarjamp.music;

import android.content.SharedPreferences;

/** Appearance independent of row geometry, so pinch zoom preserves it. */
final class LibraryStyle {
    static final String[] KEYS={"surface","alignment","roundArt","header","travel","tempo"};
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
