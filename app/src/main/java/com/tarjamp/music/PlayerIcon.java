package com.tarjamp.music;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
/** One coherent vector family, drawn independently of legacy resource packs. */
final class PlayerIcon extends Drawable {
 static final String[] PACKS={"Muse Round"},TRANSPORT_PACKS=PACKS;
 static final String[] CATALOG={"play","pause","prev","next","shuffle","repeat","repeatOne","home","eq","mix","search","editor","library","artist","album","folder","lyrics","queue","heart","heartFill","timer","info","more","menu","back","forward","check","edit","download","close","add","sort","refresh","player","music"};
 static void init(Context c){}
 final String id;final int col,size,pack=0;int opacity=255;final Paint p=new Paint(3);final Path path=new Path();
 PlayerIcon(String id,int color,int size){this(id,color,size,0);}
 PlayerIcon(String id,int color,int size,int ignored){this.id=id;this.col=color;this.size=size;setBounds(0,0,size,size);}
 public int getIntrinsicWidth(){return size;}public int getIntrinsicHeight(){return size;}
 void line(Canvas c,float... xy){path.reset();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);c.drawPath(path,p);}
 void rounded(Canvas c,float l,float t,float r,float b,float radius,boolean fill){p.setStyle(fill?Paint.Style.FILL:Paint.Style.STROKE);c.drawRoundRect(l,t,r,b,radius,radius,p);p.setStyle(Paint.Style.STROKE);}
 void triangle(Canvas c,float l,float t,float r,float b,float radius){float mid=(t+b)*.5f;path.reset();path.moveTo(l,t+radius);path.quadTo(l,t,l+radius,t+radius*.24f);path.lineTo(r-radius*.72f,mid-radius*.72f);path.quadTo(r+radius*.45f,mid,r-radius*.72f,mid+radius*.72f);path.lineTo(l+radius,b-radius*.24f);path.quadTo(l,b,l,b-radius);path.close();p.setStyle(Paint.Style.FILL);c.drawPath(path,p);p.setStyle(Paint.Style.STROKE);}
 public void draw(Canvas c){if(getBounds().isEmpty())return;c.save();c.translate(getBounds().left,getBounds().top);c.scale(getBounds().width()/24f,getBounds().height()/24f);p.setColor(col);p.setAlpha(Math.round(Color.alpha(col)*opacity/255f));p.setStrokeWidth(2.2f);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);p.setStyle(Paint.Style.STROKE);
 switch(id){
 case "play":triangle(c,3,1,22,23,3.8f);break;
 case "pause":rounded(c,4,2,10,22,2.1f,true);rounded(c,14,2,20,22,2.1f,true);break;
 case "prev":case "next":if(id.equals("prev")){c.translate(24,0);c.scale(-1,1);}triangle(c,1.8f,4,13.2f,20,2.5f);triangle(c,10.8f,4,22.2f,20,2.5f);break;
 case "shuffle":path.reset();path.moveTo(3,5);path.cubicTo(12,5,12,19,21,19);path.moveTo(3,19);path.cubicTo(12,19,12,5,21,5);c.drawPath(path,p);line(c,18,2,21,5,18,8);line(c,18,16,21,19,18,22);break;
 case "repeat":case "repeatOne":c.drawArc(3,3,21,21,52,302,false,p);line(c,21,15,20,19,16,18);if(id.equals("repeatOne"))line(c,10,10,12,8,12,16);break;
 case "eq":case "mix":p.setStrokeWidth(3.2f);line(c,5,9,5,15);line(c,12,3,12,21);line(c,19,7,19,17);break;
 case "folder":path.reset();path.moveTo(3,8);path.quadTo(3,4,7,4);path.lineTo(9,4);path.quadTo(10,4,11,6);path.quadTo(12,8,14,8);path.lineTo(18,8);path.quadTo(21,8,21,11);path.lineTo(21,17);path.quadTo(21,21,17,21);path.lineTo(7,21);path.quadTo(3,21,3,17);path.close();c.drawPath(path,p);line(c,13,12,17,12);break;
 case "library":case "home":for(int x=3;x<=13;x+=10)for(int y=3;y<=13;y+=10)rounded(c,x,y,x+8,y+8,2.5f,false);break;
 case "artist":c.drawCircle(12,7,4,p);path.reset();path.moveTo(3,21);path.cubicTo(3,12,21,12,21,21);path.close();c.drawPath(path,p);break;
 case "album":c.drawCircle(12,12,9,p);c.drawCircle(12,12,2.4f,p);break;
 case "music":case "track":case "song":line(c,9,18,9,5,20,3,20,15);p.setStyle(Paint.Style.FILL);c.drawOval(3,15,10,22,p);c.drawOval(14,12,21,19,p);break;
 case "search":c.drawCircle(10,10,6.6f,p);line(c,15,15,21,21);break;
 case "editor":line(c,3,5,21,5);line(c,3,12,21,12);line(c,3,19,21,19);rounded(c,7,2,11,8,2,true);rounded(c,14,9,18,15,2,true);rounded(c,6,16,10,22,2,true);break;
 case "menu":line(c,4,6,20,6);line(c,4,12,20,12);line(c,4,18,20,18);break;
 case "queue":line(c,3,5,21,5);line(c,3,11,21,11);line(c,3,17,11,17);triangle(c,15,14,23,22,1.5f);break;
 case "lyrics":rounded(c,4,3,20,21,3,false);line(c,8,8,16,8);line(c,8,12,14,12);line(c,8,16,16,16);break;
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
