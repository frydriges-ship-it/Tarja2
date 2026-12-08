package com.tarjamp.music;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
/** Compact portrait and inline bio share the same library actions and track list. */
final class MuseLibraryArtist{
 static void card(MainActivity h){String who=h.selectedGroup;h.bannerKey="artist:"+who;LinearLayout hero=h.vertical();hero.setGravity(Gravity.CENTER_HORIZONTAL);hero.setPadding(h.dp(12),h.dp(6),h.dp(12),h.dp(8));int size=Math.max(80,Math.min(124,h.getResources().getConfiguration().screenHeightDp/6));ImageView art=h.artistImage(size);h.bannerImage=art;h.bindArtistImage(art,who);art.setOnClickListener(v->h.coverMenu("artist:"+who));art.setOnLongClickListener(v->{h.coverMenu("artist:"+who);return true;});hero.addView(art,new LinearLayout.LayoutParams(h.dp(size),h.dp(size)));h.gap(hero,7);TextView name=h.text(who,30,h.fg);name.setTypeface(FontCatalog.type(h.fontStyle,Typeface.BOLD));name.setGravity(Gravity.CENTER);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);h.add(hero,name);h.gap(hero,3);h.bannerStats=h.text(h.artistSummary(who),12,h.muted);h.bannerStats.setGravity(Gravity.CENTER);h.bannerStats.setMaxLines(2);h.add(hero,h.bannerStats);h.add(h.body,hero);h.add(h.body,MuseLibrary.artistActions(h));}
}
