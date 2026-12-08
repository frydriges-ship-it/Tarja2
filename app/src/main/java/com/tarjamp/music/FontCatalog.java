package com.tarjamp.music;
import android.graphics.Typeface;
/** Android families use the device's multilingual fallback chain. Stable persisted indices. */
final class FontCatalog {
 static final String[] NAMES={"System · Sans","Condensed","Serif","Humanist","Rounded","Mono","Light","Medium","Slab","Display"};
 static final String[] FAMILIES={"sans-serif","sans-serif-condensed","serif","sans-serif-humanist","sans-serif","monospace","sans-serif-light","sans-serif-medium","serif","sans-serif"};
 static Typeface type(int index,int style){int i=Math.max(0,Math.min(FAMILIES.length-1,index));Typeface base=Typeface.create(FAMILIES[i],style);if(android.os.Build.VERSION.SDK_INT>=28&&(i==4||i==8||i==9))return Typeface.create(base,i==4?450:i==8?600:750,(style&Typeface.ITALIC)!=0);return base;}
 static Typeface medium(int index){Typeface base=type(index,Typeface.NORMAL);return android.os.Build.VERSION.SDK_INT>=28?Typeface.create(base,500,false):Typeface.create(base,Typeface.BOLD);}
}
