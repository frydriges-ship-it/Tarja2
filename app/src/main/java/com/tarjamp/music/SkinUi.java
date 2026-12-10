package com.tarjamp.music;
import android.content.Context;import android.content.SharedPreferences;import android.content.res.ColorStateList;import android.graphics.Color;import android.graphics.drawable.*;
/** Shared independent visual tokens. The selected preset supplies values, not a second renderer. */
final class SkinUi{
 final Context context;final SharedPreferences prefs;final int surfaceStyle,surfaceRadius;final int bg,panel,fg,muted,accent,rowArt,rowGap,listInset,gridGap,listSub,listMeta,listLines,actionHeight,actionIcon,actionStyle,miniText,navIcon,dockOpacity,settingsHeight;final boolean listMetadata,listMenu;
 SkinUi(Context c,SharedPreferences p){context=c;prefs=p;surfaceStyle=number(p,"surfaceStyle",0,0,2);surfaceRadius=number(p,"surfaceRadius",24,12,36);String theme=p.getString("theme","Midnight");boolean light=theme.equals("Porcelain"),black=theme.equals("AMOLED");bg=p.getInt("skinBackground",light?0xFFF2F0EE:black?0xFF000000:0xFF101116);panel=p.getInt("skinPanel",light?0xFFE7E3DF:black?0xFF151515:0xFF1B1D25);fg=p.getInt("skinText",light?0xFF20212A:0xFFF5F5FA);muted=p.getInt("skinMuted",light?0xFF686771:0xFFAAAEBE);accent=p.getInt("accent",light?0xFF354D9E:0xFFA9B7FF);rowArt=number(p,"rowArt",60,40,84);rowGap=number(p,"rowGap",7,2,14);listInset=number(p,"listInset",12,4,24);gridGap=number(p,"gridGap",8,2,16);listSub=number(p,"listSub",13,10,17);listMeta=number(p,"listMeta",11,9,15);listLines=1+number(p,"listLinesMode",0,0,1);actionHeight=number(p,"actionHeight",40,32,50);actionIcon=number(p,"actionIcon",22,16,28);actionStyle=number(p,"actionStyle",0,0,2);miniText=number(p,"miniText",16,12,21);navIcon=number(p,"navIcon",23,18,32);dockOpacity=number(p,"dockOpacity",95,0,100);settingsHeight=number(p,"settingsHeight",60,48,78);listMetadata=p.getBoolean("listMetadata",true);listMenu=p.getBoolean("listMenu",true);}
 static int number(SharedPreferences p,String key,int fallback,int min,int max){return Math.max(min,Math.min(max,p.getInt(key,fallback)));}
 boolean liquid(){return prefs.getBoolean("liquidMuse",false);} int glowColor(){return prefs.getInt("glassGlowColor",accent);} Drawable glass(int radius,boolean bright){return new RippleDrawable(ColorStateList.valueOf(0x20FFFFFF),new MuseGlass(context,panel,glowColor(),radius,pref("glassGlow",60,0,100),bright),rounded(Color.WHITE,radius));}
 int dp(float x){return Math.round(x*context.getResources().getDisplayMetrics().density);}
 static int mix(int a,int b,float f){return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));}
 GradientDrawable rounded(int c,int radius){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(radius));return d;}
 static GradientDrawable.Orientation angle(int degrees){
   switch(((degrees+22)/45)%8){case 0:return GradientDrawable.Orientation.LEFT_RIGHT;case 1:return GradientDrawable.Orientation.BL_TR;case 2:return GradientDrawable.Orientation.BOTTOM_TOP;case 3:return GradientDrawable.Orientation.BR_TL;case 4:return GradientDrawable.Orientation.RIGHT_LEFT;case 5:return GradientDrawable.Orientation.TR_BL;case 6:return GradientDrawable.Orientation.TOP_BOTTOM;default:return GradientDrawable.Orientation.TL_BR;}
 }
 int pref(String key,int def,int low,int high){return number(prefs,key,def,low,high);}
 GradientDrawable background(boolean gradient){
   int mode=pref("skinGradientMode",0,0,3);
   float intensity=pref("skinGradientIntensity",4,0,100)/100f;
   GradientDrawable.Orientation orientation=angle(pref("skinGradientAngle",270,0,359));
   if(!gradient)return new GradientDrawable(orientation,new int[]{bg,bg});
   if(mode==0)return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{mix(bg,accent,.035f),bg,bg});
   int color=prefs.getInt("skinGradientColor",accent);
   if(mode==2)color=panel;
   if(mode==3)return new GradientDrawable(orientation,new int[]{mix(bg,color,intensity),bg,mix(bg,color,intensity*.45f)});
   return new GradientDrawable(orientation,new int[]{mix(bg,color,intensity),bg});
 }
 Drawable sheet(){if(liquid())return glass(surfaceRadius,false);GradientDrawable d=surfaceStyle==0?new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{mix(panel,fg,.025f),panel,mix(panel,bg,.22f)}):rounded(panel,surfaceRadius);d.setCornerRadius(dp(surfaceRadius));d.setStroke(dp(1),mix(panel,muted,surfaceStyle==2?.40f:.14f));return d;}
 Drawable libraryCard(boolean grid){int mode=pref("libraryCardStyle",0,0,3);if(mode==0)return row(false,false);int color=mix(bg,panel,.65f);GradientDrawable plate=mode==3?new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{mix(color,accent,.13f),color}):rounded(mode==2?Color.TRANSPARENT:color,12);plate.setCornerRadius(dp(12));if(mode==2)plate.setStroke(dp(1),mix(panel,muted,.22f));return new RippleDrawable(ColorStateList.valueOf((accent&0xffffff)|0x20000000),plate,rounded(Color.WHITE,12));}
 Drawable collectionTile(){if(liquid())return glass(16,false);return new RippleDrawable(ColorStateList.valueOf((accent&0xffffff)|0x20000000),rounded(mix(bg,panel,.55f),14),rounded(Color.WHITE,14));}
 Drawable button(boolean action){if(liquid())return glass(14,false);int style=action?actionStyle:1;GradientDrawable d=rounded(style==1?panel:style==0?mix(bg,panel,.48f):Color.TRANSPARENT,action?12:12);if(style==0)d.setStroke(dp(1),mix(panel,muted,.17f));return new RippleDrawable(ColorStateList.valueOf((accent&0xffffff)|0x24000000),d,rounded(Color.WHITE,12));}
 Drawable row(boolean selected,boolean playing){
   if(liquid()&&playing&&!selected)return glass(12,false);
   if(selected)return new RippleDrawable(ColorStateList.valueOf((accent&0xffffff)|0x20000000),rounded(mix(bg,accent,.18f),10),rounded(Color.WHITE,10));
   if(!playing)return new RippleDrawable(ColorStateList.valueOf((accent&0xffffff)|0x20000000),rounded(Color.TRANSPARENT,10),rounded(Color.WHITE,10));
   int style=pref("activeRowStyle",0,0,4),radius=pref("activeRowRadius",10,0,32),color=prefs.getInt("activeRowColor",accent);
   float strength=pref("activeRowStrength",10,0,100)/100f;
   GradientDrawable fill=rounded(style==0?mix(bg,color,strength):style==1?Color.TRANSPARENT:style==4?mix(panel,color,strength):Color.TRANSPARENT,radius);
   if(style==2){fill=new GradientDrawable(angle(pref("activeRowAngle",0,0,359)),new int[]{mix(bg,color,strength),bg});fill.setCornerRadius(dp(radius));}
   if(style==3||prefs.getBoolean("activeRowStroke",false))fill.setStroke(dp(pref("activeRowStrokeWidth",1,1,3)),color);
   Drawable content=fill;
   if(style==4){GradientDrawable stripe=rounded(color,2);LayerDrawable layer=new LayerDrawable(new Drawable[]{fill,stripe});layer.setLayerWidth(1,dp(3));layer.setLayerGravity(1,android.view.Gravity.LEFT|android.view.Gravity.FILL_VERTICAL);layer.setLayerInset(1,0,dp(4),0,dp(4));content=layer;}
   return new RippleDrawable(ColorStateList.valueOf((accent&0xffffff)|0x20000000),content,rounded(Color.WHITE,radius));
 }
 int artworkRadius(boolean artist,int fallback){return artist?pref("artistArtRadius",fallback,0,60):fallback;}
 Drawable miniPlate(){if(liquid())return glass(19,false);int mode=pref("miniPlateStyle",0,0,3);if(mode==0)return new ColorDrawable(Color.TRANSPARENT);int c=prefs.getInt("miniPlateColor",panel);int r=pref("miniPlateRadius",14,0,32);int a=Math.round(255*pref("miniPlateOpacity",70,0,100)/100f);int color=(c&0xffffff)|(a<<24);GradientDrawable d=mode==3?new GradientDrawable(angle(pref("miniPlateAngle",0,0,359)),new int[]{color,((mix(c,bg,.55f)&0xffffff)|(a<<24))}):rounded(mode==2?Color.TRANSPARENT:color,r);d.setCornerRadius(dp(r));if(mode==2)d.setStroke(dp(1),mix(panel,muted,.55f));return d;}
 Drawable dockDecorated(boolean wave,int style,int radius){if(liquid()&&!wave)return new ColorDrawable(Color.TRANSPARENT);Drawable original=dock(wave,style,radius);if(style==2||!prefs.getBoolean("dockCustomMaterial",false))return original;int c=prefs.getInt("dockColor",panel),alpha=Math.round(255*dockOpacity/100f);int one=(c&0xffffff)|(alpha<<24);int two=(mix(c,bg,.65f)&0xffffff)|(alpha<<24);GradientDrawable d=new GradientDrawable(angle(pref("dockGradientAngle",270,0,359)),new int[]{one,two});d.setCornerRadius(dp(radius));if(prefs.getBoolean("dockCustomStroke",false))d.setStroke(dp(1),mix(c,muted,.38f));return d;}

 Drawable dock(boolean wave,int style,int radius){if(style==2)return new ColorDrawable(Color.TRANSPARENT);int alpha=Math.round(255*dockOpacity/100f);if(style==0){int color=wave?0xFF0D0E14:bg;int a=wave?Math.round(alpha*.28f):Math.round(alpha*.90f);return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{color&0xFFFFFF,(color&0xFFFFFF)|(a<<24),(color&0xFFFFFF)|(alpha<<24)});}int color=mix(bg,panel,.35f);GradientDrawable d=rounded((color&0xFFFFFF)|(alpha<<24),radius);d.setStroke(dp(1),mix(panel,muted,.17f));return d;}
}