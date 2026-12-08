package com.tarjamp.music;
import java.util.*;
import org.json.*;
/** User-selected Wikipedia result; no automatic attribution to similarly named artists. */
final class ArtistBio{
 static final class Entry{final String lang,title,description,url;final long page;Entry(String l,String t,String d,String u,long p){lang=l;title=t;description=d;url=u;page=p;}}
 static ArrayList<Entry> search(String name)throws Exception{ArrayList<Entry> out=new ArrayList<>();String[] langs=name.matches(".*[А-Яа-яЁё].*")?new String[]{"ru","en"}:new String[]{"en","ru"};for(String lang:langs){try{JSONObject data=OnlineArt.json("https://"+lang+".wikipedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrlimit=5&gsrsearch="+OnlineArt.encode(name+" music")+"&prop=description%7Cinfo&inprop=url");JSONObject q=data.optJSONObject("query");JSONArray pages=q==null?null:q.optJSONArray("pages");if(pages==null)continue;for(int i=0;i<pages.length();i++){JSONObject p=pages.getJSONObject(i);long id=p.optLong("pageid");String u=p.optString("fullurl"),t=p.optString("title");if(id>0&&!t.isEmpty()&&u.startsWith("https://"+lang+".wikipedia.org/"))out.add(new Entry(lang,t,p.optString("description",lang),u,id));}}catch(Exception ignored){}}return out;}
 static String summary(Entry e)throws Exception{JSONObject data=OnlineArt.json("https://"+e.lang+".wikipedia.org/w/api.php?action=query&format=json&formatversion=2&prop=extracts&exintro=1&explaintext=1&exchars=1250&pageids="+e.page);JSONObject q=data.optJSONObject("query");JSONArray p=q==null?null:q.optJSONArray("pages");String s=p==null||p.length()==0?"":p.getJSONObject(0).optString("extract").trim();if(s.isEmpty())throw new java.io.IOException("No biography");return s;}
}
