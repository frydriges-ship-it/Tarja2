package com.tarjamp.music;
import android.graphics.Bitmap;
import android.view.*;
import android.widget.*;
/** Native sleeve + physical record; one shared animation clock. */
final class AlbumSleeveView extends FrameLayout{
 final MainActivity host;final ImageView art;final AnalogArtwork vinyl;float progress=0;NativeMotion.Handle reveal;
 AlbumSleeveView(MainActivity host){super(host);this.host=host;setClipChildren(false);vinyl=new AnalogArtwork(host);addView(vinyl,new LayoutParams(-2,-2));art=new ImageView(host);art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setBackground(host.shape(host.panel,8));art.setClipToOutline(true);addView(art,new LayoutParams(-2,-2));}
 void setArtwork(Bitmap b){art.setImageBitmap(b);vinyl.setImageBitmap(b);}
 void setSpinning(boolean playing){vinyl.setSpinning(playing);}
 @Override protected void onMeasure(int ws,int hs){int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);int side=Math.max(1,Math.min(h-host.dp(8),Math.round(w*.64f)));for(View v:new View[]{art,vinyl})v.measure(MeasureSpec.makeMeasureSpec(side,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(side,MeasureSpec.EXACTLY));}
 @Override protected void onLayout(boolean changed,int l,int t,int r,int b){int side=art.getMeasuredWidth(),x=Math.max(0,(getWidth()-Math.round(side*1.48f))/2),y=(getHeight()-side)/2;art.layout(x,y,x+side,y+side);int offset=Math.round(side*.48f);vinyl.layout(x+offset,y,x+offset+side,y+side);vinyl.setTranslationX(-offset*(1-progress));}
 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();if(host.motion){reveal=NativeMotion.tweenFloat(0f,1f,360,p->{progress=p;vinyl.setTranslationX(-art.getMeasuredWidth()*.48f*(1-p));},null);}else progress=1;}
 @Override protected void onDetachedFromWindow(){if(reveal!=null)reveal.cancel();super.onDetachedFromWindow();}
}
