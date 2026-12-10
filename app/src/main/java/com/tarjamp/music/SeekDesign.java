package com.tarjamp.music;
/** Geometry and motion are independent. Legacy settings remain readable. */
final class SeekDesign {
 static final String[] NAMES={"Столбцы","Нижние столбцы","Контур","Линия","Капсула","Разделённая волна","Точки","Заливка","Блоки"};
 static final String[] BEHAVIOR={"Статичный","Динамичный","Анимированный"};
 static final int[] RENDER={0,1,2,3,6,7,9,11,10};
 static int clamp(int n,int max){return Math.max(0,Math.min(max,n));}
 static int legacyStyle(int old,boolean wave){if(!wave)return 3;switch(old){case 1:return 1;case 2:case 8:return 2;case 3:return 3;case 6:return 4;case 5:case 7:return 5;case 9:return 6;case 11:return 7;case 10:return 8;default:return 0;}}
 static int legacyBehavior(int old,boolean wave){return wave&&(old==4||old==5||old==8||old==10)?1:0;}
 static int renderer(int style){return RENDER[clamp(style,RENDER.length-1)];}
 static float window(int seconds,int duration){return Math.max(.025f,Math.min(1,seconds*1000f/Math.max(1,duration)));}
 static float start(float p,float window){return Math.max(0,Math.min(1-window,p-window*.5f));}
 static float touch(float fraction,float start,float window){return Math.max(0,Math.min(1,start+Math.max(0,Math.min(1,fraction))*window));}
 static float drag(float base,float delta,float window,int sensitivity){return Math.max(0,Math.min(1,base+delta*window*Math.max(.25f,Math.min(2,sensitivity/100f))));}
 static float local(float p,float start,float window){return Math.max(0,Math.min(1,(p-start)/Math.max(.0001f,window)));}
}
