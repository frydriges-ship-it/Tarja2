package com.tarjamp.music;
import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Typeface;
import java.util.HashMap;
/** Stable font indices. Bundled OFL fonts plus Android's system fallback. */
final class FontCatalog {
 static final String[] NAMES={"System · Sans","System · Condensed","System · Serif","Manrope","Inter","Montserrat","Noto Sans","Noto Serif","Rubik","Oswald","Roboto Mono","Onest","Golos Text","Commissioner","Unbounded","Nunito","Exo 2","Comfortaa"};
 static final String[] FILES={null,null,null,"manrope","inter","montserrat","notosans","notoserif","rubik","oswald","robotomono","onest","golostext","commissioner","unbounded","nunito","exo2","comfortaa"};
 static final String[] SYSTEM={"sans-serif","sans-serif-condensed","serif","sans-serif","sans-serif","sans-serif","sans-serif","serif","sans-serif","sans-serif-condensed","monospace","sans-serif","sans-serif","sans-serif","sans-serif","sans-serif","sans-serif","sans-serif"};
 static AssetManager assets;static final HashMap<String,Typeface> cache=new HashMap<>();
 static synchronized void init(Context c){if(assets==null)assets=c.getApplicationContext().getAssets();}
 static Typeface type(int index,int style){return face(index,(style&Typeface.BOLD)!=0?700:400,(style&Typeface.ITALIC)!=0);}
 static Typeface medium(int index){return face(index,500,false);}
 static synchronized Typeface face(int index,int weight,boolean italic){int i=Math.max(0,Math.min(NAMES.length-1,index));String key=i+":"+weight+":"+italic;Typeface hit=cache.get(key);if(hit!=null)return hit;int style=(weight>=600?Typeface.BOLD:Typeface.NORMAL)|(italic?Typeface.ITALIC:Typeface.NORMAL);Typeface result=null;
   if(assets!=null&&FILES[i]!=null){String path="fonts/"+FILES[i]+".ttf";try{if(android.os.Build.VERSION.SDK_INT>=29){android.graphics.fonts.Font f=new android.graphics.fonts.Font.Builder(assets,path).setFontVariationSettings("'wght' "+weight).setWeight(weight).build();android.graphics.fonts.FontFamily family=new android.graphics.fonts.FontFamily.Builder(f).build();result=new Typeface.CustomFallbackBuilder(family).setSystemFallback("sans-serif").setStyle(new android.graphics.fonts.FontStyle(weight,italic?1:0)).build();}else{result=new Typeface.Builder(assets,path).setFallback("sans-serif").setFontVariationSettings("'wght' "+weight).setWeight(weight).setItalic(italic).build();}}catch(Exception|LinkageError ignored){}}
   if(result==null){Typeface base=Typeface.create(SYSTEM[i],style);result=android.os.Build.VERSION.SDK_INT>=28?Typeface.create(base,weight,italic):base;}cache.put(key,result);return result;
 }
}
