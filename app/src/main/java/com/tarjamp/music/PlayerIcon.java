package com.tarjamp.music;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
/** One coherent vector family, drawn independently of legacy resource packs. */
final class PlayerIcon extends Drawable {
 static final String[] PACKS={"Muse Round","Muse Precision","Muse Fine","Muse Solid"},TRANSPORT_PACKS=PACKS;
 static int defaultPack=0,transportPack=0;static void configure(int general,int controls){defaultPack=clampPack(general);transportPack=clampPack(controls);}static int clampPack(int n){return Math.max(0,Math.min(PACKS.length-1,n));}static int selected(String id){if(id.startsWith("shuffle")||id.startsWith("scope"))return transportPack;switch(id){case "play":case "pause":case "prev":case "next":case "shuffle":case "scopeFolder":case "scopeAlbum":case "scopeAll":case "scopeFolders":case "repeat":case "repeatOne":return transportPack;default:return defaultPack;}}
 static final String[] CATALOG={"play","pause","prev","next","shuffle","repeat","repeatOne","home","eq","mix","search","editor","library","artist","album","folder","lyrics","queue","heart","heartFill","timer","info","more","menu","back","forward","check","edit","download","close","add","sort","refresh","player","music"};
 static void init(Context c){}
 final String id;final int col,size,pack;int opacity=255;final Paint p=new Paint(3);final Path path=new Path();
 PlayerIcon(String id,int color,int size){this(id,color,size,selected(id));}
 PlayerIcon(String id,int color,int size,int style){this.id=id;this.col=color;this.size=size;this.pack=clampPack(style);setBounds(0,0,size,size);}
 public int getIntrinsicWidth(){return size;}public int getIntrinsicHeight(){return size;}
 void line(Canvas c,float... xy){path.reset();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);c.drawPath(path,p);}
 void rounded(Canvas c,float l,float t,float r,float b,float radius,boolean fill){p.setStyle(fill?Paint.Style.FILL:Paint.Style.STROKE);float corner=pack==1?Math.min(radius,.35f):pack==2?radius*.65f:pack==3?radius*1.25f:radius;c.drawRoundRect(l,t,r,b,corner,corner,p);p.setStyle(Paint.Style.STROKE);}
 void triangle(Canvas c,float l,float t,float r,float b,float radius){radius=pack==1?.1f:pack==2?radius*.45f:pack==3?radius*1.2f:radius;float mid=(t+b)*.5f;path.reset();path.moveTo(l,t+radius);path.quadTo(l,t,l+radius,t+radius*.24f);path.lineTo(r-radius*.72f,mid-radius*.72f);path.quadTo(r+radius*.45f,mid,r-radius*.72f,mid+radius*.72f);path.lineTo(l+radius,b-radius*.24f);path.quadTo(l,b,l,b-radius);path.close();p.setStyle(Paint.Style.FILL);c.drawPath(path,p);p.setStyle(Paint.Style.STROKE);}
 public void draw(Canvas c){if(getBounds().isEmpty())return;c.save();c.translate(getBounds().left,getBounds().top);c.scale(getBounds().width()/24f,getBounds().height()/24f);p.setColor(col);p.setAlpha(Math.round(Color.alpha(col)*opacity/255f));p.setStrokeWidth(pack==1?1.9f:pack==2?1.45f:pack==3?3.0f:2.2f);p.setStrokeJoin(pack==1?Paint.Join.MITER:Paint.Join.ROUND);p.setStrokeCap(pack==1?Paint.Cap.SQUARE:Paint.Cap.ROUND);p.setStyle(Paint.Style.STROKE);
 switch(id){
 case "play":if(pack==2){line(c,5,3,20,12,5,21,5,3);}else triangle(c,3,1,22,23,3.8f);break;
 case "pause":rounded(c,4,2,10,22,2.1f,pack!=2);rounded(c,14,2,20,22,2.1f,pack!=2);break;
 case "prev":case "next":if(id.equals("prev")){c.translate(24,0);c.scale(-1,1);}if(pack==1||pack==3){triangle(c,3,3,17,21,2.5f);rounded(c,18,3,21,21,1.5f,true);}else if(pack==2){line(c,3,5,12,12,3,19);line(c,12,5,21,12,12,19);}else{triangle(c,1.8f,4,13.2f,20,2.5f);triangle(c,10.8f,4,22.2f,20,2.5f);}break;
 case "shuffleOff":line(c,3,7,21,7);line(c,17,3,21,7,17,11);line(c,3,17,21,17);line(c,17,13,21,17,17,21);break;
 case "shuffleTracks":case "shuffleGroups":case "shuffleBoth":case "shuffleAlbums":
   c.save();c.scale(.72f,.72f,0,0);path.reset();path.moveTo(3,5);path.cubicTo(12,5,12,19,21,19);path.moveTo(3,19);path.cubicTo(12,19,12,5,21,5);c.drawPath(path,p);line(c,18,2,21,5,18,8);line(c,18,16,21,19,18,22);c.restore();
   if(id.equals("shuffleAlbums")){c.drawCircle(18.5f,18.5f,4,p);c.drawCircle(18.5f,18.5f,1,p);}
   else if(id.equals("shuffleTracks")){line(c,19,14,19,21,16,21);line(c,19,14,22,16);}
   else if(id.equals("shuffleGroups")){rounded(c,13,16,23,22,1,false);line(c,13,16,13,14,17,14,18,16);}
   else{rounded(c,12,16,22,22,1,false);line(c,12,16,12,14,16,14,17,16);line(c,18,18,18,22);}
   break;
 case "shuffle":path.reset();path.moveTo(3,5);path.cubicTo(12,5,12,19,21,19);path.moveTo(3,19);path.cubicTo(12,19,12,5,21,5);c.drawPath(path,p);line(c,18,2,21,5,18,8);line(c,18,16,21,19,18,22);break;
 case "trash":line(c,3,6,21,6);line(c,9,3,15,3);line(c,6,6,7,21,17,21,18,6);line(c,10,10,10,17);line(c,14,10,14,17);break;
 case "duplicates":rounded(c,3,3,15,15,3,false);rounded(c,9,9,21,21,3,false);break;
 case "scopeFolder":case "scopeFolders":rounded(c,3,7,21,20,3,false);line(c,3,7,3,4,10,4,13,7);if(id.equals("scopeFolders"))line(c,7,11,17,11);break;
 case "scopeAlbum":c.drawCircle(12,12,9,p);c.drawCircle(12,12,3,p);break;
 case "scopeAll":for(int i=0;i<3;i++){line(c,3,5+i*7,21,5+i*7);}break;
 case "repeat":case "repeatOne":c.drawArc(3,3,21,21,52,302,false,p);line(c,21,15,20,19,16,18);if(id.equals("repeatOne"))line(c,10,10,12,8,12,16);break;
 case "eq":case "mix":p.setStrokeWidth(pack==2?1.55f:pack==1?2f:pack==3?3.8f:3.2f);if(pack==1){for(int i=0;i<3;i++){float x=5+i*7,y=7+i%2*8;line(c,x,3,x,21);rounded(c,x-2,y-2,x+2,y+2,.2f,true);}}else if(pack==2&&id.equals("mix")){line(c,2,12,5,12,8,5,12,19,16,7,19,12,22,12);}else{line(c,5,9,5,15);line(c,12,3,12,21);line(c,19,7,19,17);}break;
 case "folder":path.reset();path.moveTo(3,8);path.quadTo(3,4,7,4);path.lineTo(9,4);path.quadTo(10,4,11,6);path.quadTo(12,8,14,8);path.lineTo(18,8);path.quadTo(21,8,21,11);path.lineTo(21,17);path.quadTo(21,21,17,21);path.lineTo(7,21);path.quadTo(3,21,3,17);path.close();c.drawPath(path,p);line(c,13,12,17,12);break;
 case "library":case "home":if(pack==1){rounded(c,3,4,7,20,.2f,false);rounded(c,10,4,14,20,.2f,false);line(c,16,5,21,19);}else if(pack==2){line(c,3,11,12,3,21,11,21,21,3,21,3,11);line(c,9,21,9,14,15,14,15,21);}else for(int x=3;x<=13;x+=10)for(int y=3;y<=13;y+=10)rounded(c,x,y,x+8,y+8,2.5f,pack==3);break;
 case "artist":if(pack==1){rounded(c,3,3,21,21,3,false);c.drawCircle(12,9,3,p);c.drawArc(6,13,18,24,180,180,false,p);break;}if(pack==3)p.setStyle(Paint.Style.FILL);c.drawCircle(12,7,4,p);path.reset();path.moveTo(3,21);path.cubicTo(3,12,21,12,21,21);path.close();c.drawPath(path,p);break;
 case "album":if(pack==1){rounded(c,2,2,22,22,3,false);c.drawCircle(12,12,6,p);c.drawCircle(12,12,1.3f,p);break;}if(pack==2){c.drawCircle(12,12,10,p);c.drawCircle(12,12,6,p);c.drawCircle(12,12,1.7f,p);break;}c.drawCircle(12,12,9,p);c.drawCircle(12,12,2.4f,p);break;
 case "music":case "track":case "song":line(c,9,18,9,5,20,3,20,15);p.setStyle(Paint.Style.FILL);c.drawOval(3,15,10,22,p);c.drawOval(14,12,21,19,p);break;
 case "search":c.drawCircle(10,10,6.6f,p);line(c,15,15,21,21);break;
 case "editor":line(c,3,5,21,5);line(c,3,12,21,12);line(c,3,19,21,19);rounded(c,7,2,11,8,2,true);rounded(c,14,9,18,15,2,true);rounded(c,6,16,10,22,2,true);break;
 case "menu":if(pack==1||pack==2){c.drawCircle(12,12,4,p);for(int i=0;i<8;i++){c.save();c.rotate(i*45,12,12);line(c,12,2,12,5);c.restore();}c.drawCircle(12,12,8,p);}else{line(c,4,6,20,6);line(c,4,12,20,12);line(c,4,18,20,18);}break;
 case "queue":line(c,3,5,21,5);line(c,3,11,21,11);line(c,3,17,11,17);triangle(c,15,14,23,22,1.5f);break;
 case "lyrics":if(pack==1){path.reset();path.moveTo(3,4);path.lineTo(21,4);path.lineTo(21,17);path.lineTo(13,17);path.lineTo(7,22);path.lineTo(7,17);path.lineTo(3,17);path.close();c.drawPath(path,p);line(c,7,9,17,9);line(c,7,13,15,13);break;}rounded(c,4,3,20,21,3,false);line(c,8,8,16,8);line(c,8,12,14,12);line(c,8,16,16,16);break;
 case "heart":case "heartFill":path.reset();path.moveTo(12,21);path.cubicTo(6,17,2,12,2,8);path.cubicTo(2,2,9,2,12,7);path.cubicTo(15,2,22,2,22,8);path.cubicTo(22,12,18,17,12,21);path.close();if(id.equals("heartFill"))p.setStyle(Paint.Style.FILL);c.drawPath(path,p);break;
 case "timer":c.drawCircle(12,13,8,p);line(c,12,8,12,13,16,13);line(c,9,2,15,2);break;
 case "info":c.drawCircle(12,12,9,p);line(c,12,11,12,17);p.setStyle(Paint.Style.FILL);c.drawCircle(12,7,1.25f,p);break;
 case "more":p.setStyle(Paint.Style.FILL);for(int i=5;i<=19;i+=7)c.drawCircle(12,i,1.8f,p);break;
 case "back":line(c,14,5,7,12,14,19);break;
 case "forward":line(c,10,5,17,12,10,19);break;
 case "check":line(c,4,12,9,17,20,6);break;
 case "edit":line(c,4,16,16,4,20,8,8,20,3,21,4,16);line(c,13,7,17,11);break;
 case "download":line(c,12,3,12,15);line(c,7,10,12,15,17,10);line(c,4,17,4,21,20,21,20,17);break;
 case "close":line(c,6,6,18,18);line(c,6,18,18,6);break;
 case "add":line(c,12,4,12,20);line(c,4,12,20,12);break;
 case "sort":line(c,4,5,20,5);line(c,4,12,15,12);line(c,4,19,10,19);break;
 case "refresh":c.drawArc(4,4,20,20,-40,285,false,p);line(c,20,4,20,10,14,10);break;
 case "player":c.drawCircle(12,12,10,p);triangle(c,9,6.8f,17,17.2f,1.5f);break;
 default:rounded(c,4,4,20,20,4,false);line(c,8,12,16,12);break;
 }c.restore();}
 public void setAlpha(int a){opacity=a;}public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
