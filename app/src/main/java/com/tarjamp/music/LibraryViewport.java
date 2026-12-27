package com.tarjamp.music;

import android.view.*;
import android.widget.FrameLayout;

/** One gesture owner for the scroll viewport and the expanding header. */
final class LibraryViewport extends FrameLayout {
    final MainActivity h;
    final int slop;
    final GestureIntent intent=new GestureIntent();
    float startX,startY;
    int startHeight;
    boolean dragging,allowed;
    VelocityTracker velocity;
    LibraryViewport(MainActivity h){
        super(h);this.h=h;slop=ViewConfiguration.get(h).getScaledTouchSlop();
    }
    boolean atTop(){
        if(h.artistNews&&h.artistNewsPanel!=null)return !h.artistNewsPanel.canScrollVertically(-1);
        return h.libraryList!=null&&h.libraryList.atStart();
    }
    void recycleVelocity(){if(velocity!=null){velocity.recycle();velocity=null;}}
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if(h.libraryViewport!=this||h.bannerContent==null||h.screenAnimating)return super.dispatchTouchEvent(event);
        int a=event.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            allowed=true;dragging=false;intent.reset();recycleVelocity();
            velocity=VelocityTracker.obtain();
            startX=event.getRawX();startY=event.getRawY();startHeight=h.bannerHeight();
        }
        if(velocity!=null)velocity.addMovement(event);
        float dy=event.getRawY()-startY,dx=event.getRawX()-startX;
        if(a==MotionEvent.ACTION_POINTER_DOWN)allowed=false;
        if(a==MotionEvent.ACTION_MOVE&&!dragging&&allowed){
            int axis=intent.update(dx,dy,slop);
            if(axis==GestureIntent.HORIZONTAL)allowed=false;
            if(axis==GestureIntent.VERTICAL){
                int displayed=h.bannerHeight();
                if((dy<0&&displayed>0)||(dy>0&&displayed<h.bannerFullHeight&&atTop())){
                    MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);cancel.recycle();h.cancelBannerMotion();dragging=true;
                    startHeight=displayed;startY=event.getRawY();dy=0;
                }else allowed=false;
            }
        }
        if(!dragging){
            boolean result=super.dispatchTouchEvent(event);
            if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL||a==MotionEvent.ACTION_POINTER_DOWN){recycleVelocity();allowed=false;}
            return result;
        }
        if(a==MotionEvent.ACTION_MOVE||a==MotionEvent.ACTION_UP)h.applyBannerHeight(startHeight+Math.round(dy));
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL||a==MotionEvent.ACTION_POINTER_DOWN){
            dragging=false;allowed=false;
            float speed=0;
            if(velocity!=null&&a==MotionEvent.ACTION_UP){velocity.computeCurrentVelocity(1000);speed=velocity.getYVelocity();}
            recycleVelocity();
            float fraction=h.bannerHeight()/(float)Math.max(1,h.bannerFullHeight);
            boolean collapse=a!=MotionEvent.ACTION_UP?startHeight<h.bannerFullHeight*.5f:
                GestureIntent.collapse(fraction,speed,startHeight/(float)Math.max(1,h.bannerFullHeight),h.dp(360));
            h.settleBannerFree(a==MotionEvent.ACTION_UP?speed:0);
        }
        return true;
    }
    @Override protected void onDetachedFromWindow(){recycleVelocity();super.onDetachedFromWindow();}
}
