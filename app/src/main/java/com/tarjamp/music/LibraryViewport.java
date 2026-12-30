package com.tarjamp.music;

import android.view.*;
import android.widget.FrameLayout;
import android.widget.OverScroller;
import androidx.core.view.NestedScrollingParent3;
import androidx.core.view.NestedScrollingParentHelper;
import androidx.core.view.ViewCompat;

/** The poster and RecyclerView share one vertical scroll coordinate and one fling. */
final class LibraryViewport extends FrameLayout implements NestedScrollingParent3 {
    final MainActivity h;
    final NestedScrollingParentHelper nested;
    final OverScroller scroller;
    final int minimum,maximum;
    int lastY; android.widget.LinearLayout compactHeader,compactActions;int compactHeight,compactVisible;
    boolean driving;
    LibraryViewport(MainActivity h){
        super(h);this.h=h;nested=new NestedScrollingParentHelper(this);scroller=new OverScroller(h);
        ViewConfiguration config=ViewConfiguration.get(h);minimum=config.getScaledMinimumFlingVelocity();maximum=config.getScaledMaximumFlingVelocity();
    }
    void installCompactHeader(android.widget.LinearLayout top){
        compactHeader=top;compactActions=h.horizontal();compactActions.setGravity(Gravity.CENTER);compactActions.setPadding(h.dp(5),h.dp(3),h.dp(5),h.dp(3));compactActions.setBackground(h.shape(h.blend(h.bg,h.panel,.72f),24));String[] symbols={"shuffle","play","search","check","more"};String[] names={"Перемешать","Слушать","Поиск в разделе","Выбрать треки","Меню медиатеки"};Runnable[] calls={()->h.playCollection(true),()->h.playCollection(false),()->h.searchDialog(),()->{h.selectingTracks=true;h.selectedTracks.clear();h.updateSelectionBar();},h::libraryMenu};for(int i=0;i<symbols.length;i++){android.widget.TextView button=h.glyph(symbols[i],h.fg,22,calls[i]);button.setContentDescription(names[i]);compactActions.addView(button,new android.widget.LinearLayout.LayoutParams(h.dp(45),h.dp(42)));}
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,h.dp(50),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);lp.bottomMargin=h.dockOverlapPx()+h.dp(6);addView(compactActions,lp);compactActions.setAlpha(0f);compactActions.setVisibility(INVISIBLE);
        top.post(()->{if(compactHeader!=top)return;compactHeight=compactVisible=top.getHeight();});
    }
    boolean active(){return h.libraryViewport==this&&(h.bannerContent!=null||compactHeader!=null&&compactHeight>0)&&!h.screenAnimating;}
    boolean atTop(){return h.artistNews&&h.artistNewsPanel!=null?!h.artistNewsPanel.canScrollVertically(-1):h.libraryList!=null&&h.libraryList.atStart();}
    int header(int dy){
        if(!active()||dy==0)return 0;
        if(compactHeader!=null&&compactHeight>0){int previous=compactVisible;compactVisible=Math.max(0,Math.min(compactHeight,previous-dy));if(previous!=compactVisible){compactHeader.getLayoutParams().height=compactVisible;compactHeader.requestLayout();float f=1-compactVisible/(float)compactHeight;compactHeader.setAlpha(1-f);compactActions.setVisibility(f>.05f?VISIBLE:INVISIBLE);compactActions.setTranslationY(h.dp(26)*(1-f));compactActions.setAlpha(f*f*(3-2*f));}return previous-compactVisible;}
        int previous=h.bannerHeight();
        int next=Math.max(0,Math.min(h.bannerFullHeight,previous-dy));if(next==previous)return 0;
        h.applyBannerHeight(next);
        return previous-h.bannerHeight();
    }
    int rows(int dy){
        if(dy==0)return 0;
        if(h.artistNews&&h.artistNewsPanel!=null){
            int before=h.artistNewsPanel.getScrollY();h.artistNewsPanel.scrollBy(0,dy);return h.artistNewsPanel.getScrollY()-before;
        }
        return h.libraryList==null?0:h.libraryList.scrollSurfaceBy(dy);
    }
    int consume(int dy){
        if(!active())return 0;
        driving=true;
        try{
            int used=dy>0?header(dy):rows(dy);
            int left=dy-used;
            return used+(dy>0?rows(left):header(left));
        }finally{driving=false;}
    }
    void interrupt(){
        if(!scroller.isFinished())scroller.forceFinished(true);
        removeCallbacks(tick);
        if(h.libraryViewport==this)h.cancelBannerMotion();
    }
    void beginHeaderDrag(){interrupt();if(h.libraryList!=null)h.libraryList.stopSurfaceScroll();}
    void fling(float pixelsPerSecond){
        interrupt();
        if(!active()||Math.abs(pixelsPerSecond)<minimum){h.rememberLibraryPosition();return;}
        int v=Math.round(Math.max(-maximum,Math.min(maximum,pixelsPerSecond)));
        android.util.Log.i("TarjaMotion","heroFling velocity="+v+" reveal="+h.bannerHeight());lastY=0;scroller.fling(0,0,0,v,0,0,-10000000,10000000);
        postOnAnimation(tick);
    }
    final Runnable tick=new Runnable(){
        public void run(){
            if(!active())return;if(!scroller.computeScrollOffset()){h.rememberLibraryPosition();return;}
            int next=scroller.getCurrY(),dy=next-lastY;lastY=next;
            if(dy!=0&&consume(dy)==0){scroller.forceFinished(true);h.rememberLibraryPosition();return;}
            if(!scroller.isFinished())postOnAnimation(this);else h.rememberLibraryPosition();
        }
    };
    @Override public boolean dispatchTouchEvent(MotionEvent e){if(e.getActionMasked()==MotionEvent.ACTION_DOWN)interrupt();return super.dispatchTouchEvent(e);}
    @Override public boolean onStartNestedScroll(View child,View target,int axes,int type){return active()&&!driving&&(axes&ViewCompat.SCROLL_AXIS_VERTICAL)!=0;}
    @Override public void onNestedScrollAccepted(View child,View target,int axes,int type){nested.onNestedScrollAccepted(child,target,axes,type);}
    @Override public void onStopNestedScroll(View target,int type){nested.onStopNestedScroll(target,type);if(active())h.rememberLibraryPosition();}
    @Override public void onNestedPreScroll(View target,int dx,int dy,int[] consumed,int type){
        if(!active()||driving)return;
        if(dy>0||(dy<0&&!target.canScrollVertically(-1)))consumed[1]+=header(dy);
    }
    @Override public void onNestedScroll(View target,int dxConsumed,int dyConsumed,int dxUnconsumed,int dyUnconsumed,int type,int[] consumed){
        if(active()&&!driving)consumed[1]+=header(dyUnconsumed);
    }
    @Override public void onNestedScroll(View target,int dxConsumed,int dyConsumed,int dxUnconsumed,int dyUnconsumed,int type){
        if(active()&&!driving)header(dyUnconsumed);
    }
    @Override public boolean onNestedPreFling(View target,float vx,float vy){
        if(!active()||driving||Math.abs(vy)<=Math.abs(vx))return false;
        // A visible header and the list must share one continuous fling.
        // Once it is fully hidden, leave upward flings to RecyclerView.
        if((compactHeader!=null?compactVisible:h.bannerHeight())>0||vy<0&&atTop()){fling(vy);return true;}
        return false;
    }
    @Override public boolean onNestedFling(View target,float vx,float vy,boolean consumed){if(!consumed&&active()&&Math.abs(vy)>Math.abs(vx)){fling(vy);return true;}return false;}
    @Override public int getNestedScrollAxes(){return nested.getNestedScrollAxes();}
    @Override public boolean onStartNestedScroll(View child,View target,int axes){return onStartNestedScroll(child,target,axes,ViewCompat.TYPE_TOUCH);}
    @Override public void onNestedScrollAccepted(View child,View target,int axes){onNestedScrollAccepted(child,target,axes,ViewCompat.TYPE_TOUCH);}
    @Override public void onStopNestedScroll(View target){onStopNestedScroll(target,ViewCompat.TYPE_TOUCH);}
    @Override public void onNestedPreScroll(View target,int dx,int dy,int[] consumed){onNestedPreScroll(target,dx,dy,consumed,ViewCompat.TYPE_TOUCH);}
    @Override public void onNestedScroll(View target,int dxConsumed,int dyConsumed,int dxUnconsumed,int dyUnconsumed){onNestedScroll(target,dxConsumed,dyConsumed,dxUnconsumed,dyUnconsumed,ViewCompat.TYPE_TOUCH);}
    @Override protected void onDetachedFromWindow(){scroller.forceFinished(true);removeCallbacks(tick);super.onDetachedFromWindow();}
}
