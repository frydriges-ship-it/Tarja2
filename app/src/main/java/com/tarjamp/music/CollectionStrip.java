package com.tarjamp.music;

import android.content.Intent;
import android.graphics.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import androidx.recyclerview.widget.*;
import java.util.ArrayList;

/** Three songs per snapped page. Only visible pages own thumbnail requests. */
final class CollectionStrip extends RecyclerView {
    final MainActivity h;
    final int rowHeight;
    ArrayList<Track> songs=new ArrayList<>();
    final LinearLayoutManager manager;
    CollectionStrip(MainActivity host){
        super(host);h=host;
        rowHeight=Math.max(h.dp(68),h.dp(52*h.getResources().getConfiguration().fontScale));
        manager=new LinearLayoutManager(h,HORIZONTAL,false);
        setLayoutManager(manager);setItemAnimator(null);setClipToPadding(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        new PagerSnapHelper().attachToRecyclerView(this);
        setAdapter(new Adapter<Page>(){
            public int getItemCount(){return (songs.size()+2)/3;}
            public Page onCreateViewHolder(ViewGroup parent,int type){return new Page(h.vertical());}
            public void onBindViewHolder(Page page,int index){
                for(int j=0;j<3;j++)page.cells[j].bind(index*3+j);
            }
        });
    }
    protected void onMeasure(int width,int height){
        int end=songs.size()>3?h.dp(34):0;
        if(end!=getPaddingRight())setPadding(0,0,end,0);
        super.onMeasure(width,MeasureSpec.makeMeasureSpec(rowHeight*Math.min(3,songs.size()),MeasureSpec.EXACTLY));
    }
    void highlight(){
        for(int i=0;i<getChildCount();i++){
            Page page=(Page)getChildViewHolder(getChildAt(i));
            for(Cell cell:page.cells)cell.highlight();
        }
    }
    void submit(ArrayList<Track> tracks){
        boolean changed=!songs.isEmpty()&&!tracks.isEmpty()&&songs.get(0).id!=tracks.get(0).id;
        songs=tracks;if(changed)manager.scrollToPositionWithOffset(0,0);getAdapter().notifyDataSetChanged();requestLayout();
    }
    final class Page extends ViewHolder{
        final Cell[] cells=new Cell[3];
        Page(LinearLayout column){
            super(column);
            column.setLayoutParams(new RecyclerView.LayoutParams(-1,-1));
            for(int i=0;i<3;i++){cells[i]=new Cell();column.addView(cells[i].row,-1,rowHeight);}
        }
    }
    final class Cell {
        final LinearLayout row=h.horizontal();
        final TextView name=h.text("",16,h.fg),artist=h.text("",13,h.muted);
        final ImageView art=new ImageView(h);
        int position;
        Cell(){
            row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(h.dp(4),0,h.dp(8),0);
            art.setBackground(h.shape(h.panel,8));art.setClipToOutline(true);art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            row.addView(art,h.dp(52),h.dp(52));h.gap(row,12);
            LinearLayout words=h.vertical();
            for(TextView v:new TextView[]{name,artist}){v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);h.add(words,v);}
            name.setTypeface(FontCatalog.medium(h.fontStyle));h.weighted(row,words);
            TextView more=h.glyph("more",h.muted,22,this::menu);more.setContentDescription("Действия трека");
            row.addView(more,h.dp(44),h.dp(48));
            row.setOnClickListener(v->{
                if(position>=songs.size()||h.service==null)return;
                h.startService(new Intent(h,PlayerService.class));h.service.setQueue(songs,position,false);CollectionStrip.this.highlight();h.refresh();
            });
            row.setOnLongClickListener(v->{menu();return true;});
        }
        void highlight(){
            if(position>=songs.size())return;
            boolean selected=h.isPlayingTrack(songs.get(position));
            name.setTextColor(selected?h.accent:h.fg);
            row.setBackground(selected?h.shape(h.blend(h.bg,h.accent,.19f),14):null);
            row.setSelected(selected);
        }
        void menu(){if(position<songs.size())h.trackMenu(songs.get(position));}
        void bind(int index){
            position=index;
            row.setVisibility(index<songs.size()?VISIBLE:INVISIBLE);
            if(index>=songs.size())return;
            Track t=songs.get(index);name.setText(t.title);artist.setText(t.artist);h.loadThumb(art,t);highlight();
        }
    }
}
