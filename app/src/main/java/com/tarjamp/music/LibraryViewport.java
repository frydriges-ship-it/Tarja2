package com.tarjamp.music;

import android.view.*;
import android.widget.FrameLayout;

/** All tabs move with the header. Raw coordinates prevent feedback when the
 * viewport moves underneath a stationary pointer. */
final class LibraryViewport extends FrameLayout {
    final MainActivity h;
    final int slop;
    float startX,startY;
    int startHeight;
    boolean dragging,allowed;
    LibraryViewport(MainActivity h){
        super(h);this.h=h;slop=ViewConfiguration.get(h).getScaledTouchSlop();
    }
    boolean atTop(){
        if(h.artistNews&&h.artistNewsPanel!=null)return !h.artistNewsPanel.canScrollVertically(-1);
        return h.libraryList!=null&&h.libraryList.atStart();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if(h.libraryViewport!=this||h.bannerContent==null||h.screenAnimating)return super.dispatchTouchEvent(event);
        int a=event.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            h.cancelBannerMotion();allowed=true;dragging=false;
            startX=event.getRawX();startY=event.getRawY();startHeight=h.bannerHeight();
        }
        if(a==MotionEvent.ACTION_POINTER_DOWN)allowed=false;
        float dy=event.getRawY()-startY,dx=event.getRawX()-startX;
        if(a==MotionEvent.ACTION_MOVE&&!dragging&&allowed){
            if(Math.abs(dx)>slop&&Math.abs(dx)>Math.abs(dy))allowed=false;
            if(allowed&&Math.abs(dy)>slop&&Math.abs(dy)>Math.abs(dx)*1.2f){
                if((dy<0&&startHeight>0)||(dy>0&&startHeight<h.bannerFullHeight&&atTop())){
                    MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);cancel.recycle();h.cancelBannerMotion();dragging=true;
                }else allowed=false;
            }
        }
        if(!dragging)return super.dispatchTouchEvent(event);
        if(a==MotionEvent.ACTION_MOVE||a==MotionEvent.ACTION_UP)h.applyBannerHeight(startHeight+Math.round(dy));
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL||a==MotionEvent.ACTION_POINTER_DOWN){
            dragging=false;allowed=false;
            boolean startedOpen=startHeight>=h.bannerFullHeight*.5f;
            float fraction=h.bannerHeight()/(float)Math.max(1,h.bannerFullHeight);
            boolean collapse=a!=MotionEvent.ACTION_UP?!startedOpen:fraction<(startedOpen?.73f:.27f);
            h.setBannerCollapsed(collapse,true);
        }
        return true;
    }
}
