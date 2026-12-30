package com.tarjamp.music;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ScrollView;
import java.util.WeakHashMap;

/** One scroll-driven reveal for pictures, labels and controls; no layout changes or row animators. */
class RevealScrollView extends ScrollView {
    final MainActivity host;
    final boolean lyrics;
    private ViewGroup revealContainer;
    private final WeakHashMap<View,State> states=new WeakHashMap<>();
    private boolean dirty=true,settling;
    private long frame;
    private final ViewTreeObserver.OnPreDrawListener reveal=()->{applyReveal();return true;};
    private static final class State {float reveal=1,emphasis=1,target=1;boolean initialized;}
    RevealScrollView(MainActivity host,boolean lyrics){super(host);this.host=host;this.lyrics=lyrics;setClipToPadding(true);}
    void setRevealContainer(ViewGroup group){revealContainer=group;dirty=true;invalidate();}
    void emphasis(View row,float value){State s=states.get(row);if(s==null){s=new State();states.put(row,s);}s.target=Math.max(0,Math.min(1,value));if(!s.initialized)s.emphasis=s.target;dirty=true;postInvalidateOnAnimation();}
    void resetReveal(){states.clear();dirty=true;postInvalidateOnAnimation();}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();dirty=true;getViewTreeObserver().addOnPreDrawListener(reveal);}
    @Override protected void onDetachedFromWindow(){if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnPreDrawListener(reveal);super.onDetachedFromWindow();}
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){super.onLayout(changed,l,t,r,b);dirty=true;}
    @Override protected void onScrollChanged(int x,int y,int ox,int oy){super.onScrollChanged(x,y,ox,oy);dirty=true;postInvalidateOnAnimation();}
    private void applyReveal(){
        if(!dirty&&!settling)return;dirty=false;settling=false;
        ViewGroup group=revealContainer!=null?revealContainer:(getChildCount()>0&&getChildAt(0) instanceof ViewGroup?(ViewGroup)getChildAt(0):null);
        if(group==null||getHeight()==0)return;
        long now=android.os.SystemClock.uptimeMillis();float dt=Math.max(1,Math.min(42,now-frame));frame=now;
        boolean enabled=host.motionFor(lyrics?"trackTextMotion":"screenMotion")&&!host.screenAnimating;
        float band=host.dp(lyrics?96:110),top=getScrollY()+getPaddingTop(),bottom=getScrollY()+getHeight()-getPaddingBottom();
        float base=0;View ancestor=group;
        while(ancestor!=this){base+=ancestor.getTop();if(!(ancestor.getParent() instanceof View))return;ancestor=(View)ancestor.getParent();}
        float start=!canScrollVertically(-1)?top-band:top,end=!canScrollVertically(1)?bottom+band:bottom;
        for(int i=0;i<group.getChildCount();i++){
            View v=group.getChildAt(i);if(v.getVisibility()!=View.VISIBLE||v.getHeight()==0)continue;
            float y=base+(v.getTop()+v.getBottom())*.5f;
            // Do not dim entire sections taller than the viewport.
            boolean tall=v.getHeight()>getHeight()*.7f;
            float target=enabled&&!tall?ViewportReveal.fraction(base+v.getTop()-start,base+v.getBottom()-start,end-start,band):1f;
            State state=states.get(v);
            if(y<top-band-v.getHeight()||y>bottom+band+v.getHeight()){
                if(state!=null){state.reveal=0;state.initialized=false;}continue;
            }
            if(state==null){state=new State();states.put(v,state);}
            if(!state.initialized){state.reveal=target;state.emphasis=state.target;state.initialized=true;}
            state.reveal=enabled?ViewportReveal.approach(state.reveal,target,dt):1;
            state.emphasis=enabled?ViewportReveal.approach(state.emphasis,state.target,dt):state.target;
            if(state.reveal!=target||state.emphasis!=state.target)settling=true;
            float direction=y<(top+bottom)*.5f?-1:1;
            v.setAlpha(state.reveal*state.emphasis);
            v.setTranslationY(enabled?direction*host.dp(lyrics?26:24)*ViewportReveal.offset(state.reveal):0);
            float scale=enabled&&!lyrics?.96f+.04f*state.reveal:1;v.setScaleX(scale);v.setScaleY(scale);
        }
        if(settling)postInvalidateOnAnimation();
    }
}
