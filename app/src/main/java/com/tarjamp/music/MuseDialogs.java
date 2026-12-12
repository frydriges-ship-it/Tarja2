package com.tarjamp.music;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;

/** One native surface for the app's Focus confirmations and Continuity lists.
 * Android permission activities and SAF pickers remain platform-owned. */
final class MuseDialogs {
 static final class Builder{
  final MainActivity h;CharSequence title="",message="";View custom;CharSequence[] items;int checked=-1;boolean single;DialogInterface.OnClickListener select;final ArrayList<Action> actions=new ArrayList<>();
  Builder(Activity activity){if(!(activity instanceof MainActivity))throw new IllegalArgumentException("Muse dialog host");h=(MainActivity)activity;}
  Builder setTitle(CharSequence s){title=s;return this;}Builder setMessage(CharSequence s){message=s;return this;}Builder setView(View v){custom=v;return this;}
  Builder setItems(CharSequence[] s,DialogInterface.OnClickListener listener){items=s;select=listener;single=false;return this;}
  Builder setSingleChoiceItems(CharSequence[] s,int chosen,DialogInterface.OnClickListener listener){items=s;select=listener;single=true;checked=chosen;return this;}
  Builder setPositiveButton(CharSequence s,DialogInterface.OnClickListener l){actions.add(new Action(s,l,DialogInterface.BUTTON_POSITIVE));return this;}
  Builder setNegativeButton(CharSequence s,DialogInterface.OnClickListener l){actions.add(new Action(s,l,DialogInterface.BUTTON_NEGATIVE));return this;}
  Builder setNeutralButton(CharSequence s,DialogInterface.OnClickListener l){actions.add(new Action(s,l,DialogInterface.BUTTON_NEUTRAL));return this;}
  Dialog show(){Dialog d=new Dialog(h);LinearLayout content=h.vertical();content.setPadding(h.dp(18),h.dp(16),h.dp(18),h.dp(14));content.setBackground(h.skin.sheet());if(items!=null){View grab=new View(h);grab.setBackground(h.shape(h.muted,2));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(h.dp(34),h.dp(4));lp.gravity=Gravity.CENTER;content.addView(grab,lp);h.gap(content,13);}if(title!=null&&title.length()>0){TextView heading=h.text(title.toString(),23,h.fg);heading.setTypeface(FontCatalog.medium(h.fontStyle));h.add(content,heading);h.gap(content,8);}
   LinearLayout inner=h.vertical();if(message!=null&&message.length()>0){TextView description=h.text(message.toString(),14,h.muted);description.setLineSpacing(h.dp(3),1f);h.add(inner,description);h.gap(inner,12);}if(custom!=null){if(custom.getParent() instanceof ViewGroup)((ViewGroup)custom.getParent()).removeView(custom);if(custom instanceof ScrollView)inner.addView(custom,new LinearLayout.LayoutParams(-1,h.dp(Math.max(100,Math.min(390,h.getResources().getConfiguration().screenHeightDp-220)))));else h.add(inner,custom);}
   final ArrayList<TextView> labels=new ArrayList<>();if(items!=null)for(int i=0;i<items.length;i++){final int index=i;LinearLayout row=h.horizontal();row.setPadding(h.dp(8),h.dp(5),h.dp(8),h.dp(5));row.setMinimumHeight(h.dp(50));row.setBackground(h.skin.row(false,single&&i==checked));TextView label=h.text(items[i]==null?"":items[i].toString(),15,single&&i==checked?h.accent:h.fg);h.weighted(row,label);labels.add(label);if(single){TextView marker=h.text(i==checked?"✓":"",18,h.accent);marker.setGravity(Gravity.CENTER);row.addView(marker,new LinearLayout.LayoutParams(h.dp(32),-2));}row.setOnClickListener(v->{if(!d.isShowing())return;if(single){checked=index;for(int j=0;j<labels.size();j++){TextView name=labels.get(j);name.setTextColor(j==index?h.accent:h.fg);LinearLayout r=(LinearLayout)name.getParent();r.setBackground(h.skin.row(false,j==index));((TextView)r.getChildAt(1)).setText(j==index?"✓":"");}}else d.dismiss();if(select!=null)select.onClick(d,index);});h.press(row);h.add(inner,row);h.gap(inner,3);}
   int max=h.dp(Math.max(100,Math.min(430,h.getResources().getConfiguration().screenHeightDp-220)));if(custom instanceof ScrollView&&items==null)h.add(content,inner);else{ScrollView scroll=new ScrollView(h);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);scroll.addView(inner);inner.measure(View.MeasureSpec.makeMeasureSpec(Math.max(h.dp(120),h.getResources().getDisplayMetrics().widthPixels-h.dp(64)),View.MeasureSpec.AT_MOST),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));content.addView(scroll,new LinearLayout.LayoutParams(-1,Math.min(max,Math.max(h.dp(1),inner.getMeasuredHeight()))));}
   if(!actions.isEmpty()){h.gap(content,12);LinearLayout row=h.horizontal();ArrayList<Action> sorted=new ArrayList<>(actions);sorted.sort(Comparator.comparingInt(action->action.which==DialogInterface.BUTTON_NEGATIVE?0:action.which==DialogInterface.BUTTON_NEUTRAL?1:2));for(int i=0;i<sorted.size();i++){Action action=sorted.get(i);TextView b=h.button(action.label.toString(),()->{d.dismiss();if(action.listener!=null)action.listener.onClick(d,action.which);});if(action.which==DialogInterface.BUTTON_POSITIVE){int tint=action.label.toString().startsWith("Удалить")?0xffdca09f:h.accent;b.setBackground(h.shape(tint,12));b.setTextColor(h.readable(tint));}if(i>0)h.gap(row,6);h.weighted(row,b);}h.add(content,row);}
   else if(items==null){h.gap(content,8);h.add(content,h.button("Закрыть",d::dismiss));}
   if(items!=null)h.showStyledSheet(d,content);else focus(h,d,content);Window window=d.getWindow();if(window!=null&&custom!=null)window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);return d;
  }
 }
 static final class Action{final CharSequence label;final DialogInterface.OnClickListener listener;final int which;Action(CharSequence label,DialogInterface.OnClickListener listener,int which){this.label=label;this.listener=listener;this.which=which;}}
 static void focus(MainActivity h,Dialog d,LinearLayout content){d.setContentView(content);d.show();Window w=d.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setGravity(Gravity.CENTER);w.setLayout(Math.min(h.dp(480),h.getResources().getDisplayMetrics().widthPixels-h.dp(32)),-2);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams a=w.getAttributes();a.dimAmount=.56f;w.setAttributes(a);h.applyGlassWindow(w);}}
 static Dialog progress(MainActivity h,String title,String message){Dialog d=new Dialog(h);d.setCancelable(false);LinearLayout c=h.vertical();c.setPadding(h.dp(20),h.dp(18),h.dp(20),h.dp(18));c.setBackground(h.skin.sheet());h.add(c,h.text(title,22,h.fg));h.gap(c,10);ProgressBar progress=new ProgressBar(h,null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);progress.setIndeterminateTintList(ColorStateList.valueOf(h.accent));c.addView(progress,new LinearLayout.LayoutParams(-1,h.dp(14)));h.gap(c,10);h.add(c,h.text(message,14,h.muted));focus(h,d,c);return d;}
}
