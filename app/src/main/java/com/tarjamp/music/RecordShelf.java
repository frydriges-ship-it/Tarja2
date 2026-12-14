package com.tarjamp.music;

import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

/** Shared album artwork, captions and actions across release sources. */
final class RecordShelf {
    final MainActivity h;
    final LinearLayout parent;
    final boolean grid;
    LinearLayout line;
    int index;
    RecordShelf(MainActivity h, LinearLayout parent, boolean grid){
        this.h=h;this.parent=parent;this.grid=grid;
        if(!grid){
            HorizontalScrollView scroll=new HorizontalScrollView(h);
            scroll.setHorizontalScrollBarEnabled(false);
            line=h.horizontal();line.setGravity(Gravity.TOP);
            scroll.addView(line,new FrameLayout.LayoutParams(-2,-2));
            h.add(parent,scroll);
        }
    }
    void add(ImageView image,String title,String artist,String date,String tag,Runnable open,Runnable play){
        if(grid&&index%2==0){
            line=h.horizontal();line.setGravity(Gravity.TOP);h.add(parent,line);
            line.addView(new Space(h),new LinearLayout.LayoutParams(0,1,1));
            line.addView(new Space(h),new LinearLayout.LayoutParams(h.dp(12),1));
            line.addView(new Space(h),new LinearLayout.LayoutParams(0,1,1));
        }
        LinearLayout cell=h.vertical();
        FrameLayout sleeve=new FrameLayout(h){
            protected void onMeasure(int w,int height){
                super.onMeasure(w,MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(w),MeasureSpec.EXACTLY));
            }
        };
        sleeve.setBackground(h.shape(h.panel,17));sleeve.setClipToOutline(true);
        int hue=0xff000000|android.graphics.Color.HSVToColor(new float[]{Math.floorMod(title.hashCode(),360),.52f,.63f});
        View backdrop=new View(h);
        backdrop.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{hue,0xff181921}));
        sleeve.addView(backdrop,-1,-1);
        TextView mark=h.glyph("album",0x88ffffff,50,()->{});mark.setClickable(false);mark.setFocusable(false);
        sleeve.addView(mark,new FrameLayout.LayoutParams(-1,-1));
        image.setBackground(null);image.setClipToOutline(false);
        sleeve.addView(image,new FrameLayout.LayoutParams(-1,-1));
        if(!tag.isEmpty()){
            TextView badge=h.text(tag,11,0xffffffff);badge.setBackground(h.shape(0xce111219,14));
            badge.setPadding(h.dp(9),h.dp(4),h.dp(9),h.dp(4));
            FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);
            bp.leftMargin=bp.topMargin=h.dp(9);sleeve.addView(badge,bp);
        }
        if(play!=null){
            boolean external=tag.equals("Murglar");TextView preview=h.glyph(external?"forward":"play",0xff161622,18,play);preview.setContentDescription((external?"Открыть в Murglar · ":"Фрагмент · ")+title);
            preview.setBackground(h.shape(0xf4ffffff,24));
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(h.dp(44),h.dp(44),Gravity.END|Gravity.BOTTOM);
            lp.rightMargin=lp.bottomMargin=h.dp(8);sleeve.addView(preview,lp);
        }
        h.add(cell,sleeve);h.gap(cell,8);
        TextView name=h.text(title,15,h.fg);name.setTypeface(FontCatalog.medium(h.fontStyle));
        name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);h.add(cell,name);
        String stamp=date.length()>=10&&date.charAt(4)=='-'?date.substring(8,10)+"."+date.substring(5,7)+"."+date.substring(0,4):date;
        String info=artist+(artist.isEmpty()||stamp.isEmpty()?"":" · ")+stamp;
        if(!info.isEmpty()){
            TextView subtitle=h.text(info,12,h.muted);subtitle.setMaxLines(2);subtitle.setEllipsize(TextUtils.TruncateAt.END);h.add(cell,subtitle);
        }
        cell.setOnClickListener(v->open.run());h.press(cell);
        if(grid){
            int pos=(index%2)*2;line.removeViewAt(pos);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.bottomMargin=h.dp(18);line.addView(cell,pos,lp);
        }else{
            int side=Math.max(138,Math.min(208,Math.round(h.getResources().getConfiguration().screenWidthDp*.46f)));
            if(index>0)h.gap(line,14);line.addView(cell,new LinearLayout.LayoutParams(h.dp(side),-2));
        }
        index++;
    }
}
