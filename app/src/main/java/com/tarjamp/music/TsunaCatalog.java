package com.tarjamp.music;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;
import java.net.*;
import java.io.*;
/** Public iTunes metadata and promotional preview links. No audio is stored. */
final class TsunaCatalog {
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("tsuna-discovery",0);}
 static boolean enabled(Context c){return prefs(c).getBoolean("networkEnabled",true);}
 static void setEnabled(Context c,boolean enabled){prefs(c).edit().putBoolean("networkEnabled",enabled).apply();TsunaReleaseJob.schedule(c);}
 static String country(){String c=Locale.getDefault().getCountry().toLowerCase(Locale.ROOT);return c.matches("[a-z]{2}")?c:"us";}
 static String normalize(String s){return WaveSelection.words(s);}
 static String key(String artist,String name){return normalize(artist)+"|"+normalize(name);}
 // Treat alternate editions and featured-artist credits as the same underlying song.
 static final java.util.regex.Pattern EDITION=java.util.regex.Pattern.compile("(?iu)\\s*(?:[\\(\\[][^\\)\\]]*(?:remaster(?:ed)?|radio edit|album version|single version|deluxe|bonus track|explicit|clean version|mono|stereo|ремастер)[^\\)\\]]*[\\)\\]]|\\s+[-–—]\\s+[^\\n]*(?:remaster(?:ed)?|radio edit|album version|single version|deluxe|bonus track|explicit|clean version|mono|stereo|ремастер)[^\\n]*)\\s*$");
 static final java.util.regex.Pattern FEAT=java.util.regex.Pattern.compile("(?iu)\\s*(?:[\\(\\[]\\s*)?\\b(?:feat\\.?|ft\\.?|featuring)\\s+.*$");
 static String songTitle(String title){String value=title==null?"":title.trim();for(int i=0;i<3;i++){String next=FEAT.matcher(EDITION.matcher(value).replaceFirst("")).replaceFirst("");if(next.equals(value))break;value=next;}return normalize(value);}
 static String songArtist(String artist){return WaveSelection.artistKey(FEAT.matcher(artist==null?"":artist).replaceFirst(""));}
 static String songKey(String artist,String title){return songArtist(artist)+"|"+songTitle(title);}

 static JSONArray search(String term,boolean albums)throws Exception{return search(term,albums,country());}
 static JSONArray search(String term,boolean albums,String region)throws Exception{return search(term,albums,region,true);}
 static JSONArray search(String term,boolean albums,String region,boolean artistOnly)throws Exception{
   String url="https://itunes.apple.com/search?term="+URLEncoder.encode(term,"UTF-8")+"&media=music&entity="+(albums?"album":"song")+(artistOnly?"&attribute=artistTerm":"")+"&limit=100&country="+region;
   return fetch(url);
 }
 static JSONArray fetch(String url)throws Exception{return fetch(url,"results");}
 static JSONArray fetch(String url,String field)throws Exception{
   HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();conn.setConnectTimeout(10000);conn.setReadTimeout(12000);conn.setRequestProperty("User-Agent","Tsuna/1.1 (https://github.com/frydriges-ship-it/Tarja2)");conn.setRequestProperty("Accept","application/json");
   try{if(conn.getResponseCode()!=200)throw new IOException("HTTP "+conn.getResponseCode());try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(out.size()+n>1500000)throw new IOException("Catalog response too large");out.write(b,0,n);}return new JSONObject(out.toString("UTF-8")).optJSONArray(field);}}
   finally{conn.disconnect();}
 }
 static JSONArray read(Context c,String key){try{return new JSONArray(prefs(c).getString(key,"[]"));}catch(Exception e){return new JSONArray();}}
 static synchronized void remember(Context c,JSONObject item){JSONArray prior=read(c,"saved"),next=new JSONArray();String id=item.optString("trackId");next.put(item);for(int i=0;i<prior.length()&&next.length()<250;i++){JSONObject x=prior.optJSONObject(i);if(x!=null&&!id.equals(x.optString("trackId")))next.put(x);}prefs(c).edit().putString("saved",next.toString()).apply();}
 static synchronized void forget(Context c,JSONObject item){JSONArray prior=read(c,"saved"),next=new JSONArray();String id=item.optString("trackId");for(int i=0;i<prior.length();i++){JSONObject x=prior.optJSONObject(i);if(x!=null&&!id.equals(x.optString("trackId")))next.put(x);}prefs(c).edit().putString("saved",next.toString()).apply();}
 static boolean saved(Context c,JSONObject item){JSONArray a=read(c,"saved");for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x!=null&&item.optString("trackId").equals(x.optString("trackId")))return true;}return false;}
 static Set<String> followed(Context c){return new HashSet<>(prefs(c).getStringSet("artists",Collections.emptySet()));}
 static boolean isFollowing(Context c,String name){for(String a:followed(c))if(WaveSelection.sameArtist(a,name))return true;return false;}
 static synchronized boolean toggle(Context c,String name){Set<String> artists=followed(c);String existing=null;for(String a:artists)if(WaveSelection.sameArtist(a,name)){existing=a;break;}boolean follow=existing==null;if(follow)artists.add(name);else artists.removeIf(a->WaveSelection.sameArtist(a,name));prefs(c).edit().putStringSet("artists",artists).apply();TsunaReleaseJob.schedule(c);return follow;}
 static String releaseStatus(Context c,String name){return prefs(c).getString("releaseStatus:"+normalize(name),"Ещё не проверено");}
 static long releaseTime(JSONObject x){String raw=x.optString("releaseDate");try{return java.time.Instant.parse(raw).toEpochMilli();}catch(Exception e){return 0;}}
 static synchronized void mergeReleases(Context c,List<JSONObject> found){JSONArray prior=read(c,"releases");Map<String,JSONObject> unique=new HashMap<>();for(int i=0;i<prior.length();i++){JSONObject x=prior.optJSONObject(i);if(x!=null)unique.put(x.optString("collectionId"),x);}for(JSONObject x:found)unique.put(x.optString("collectionId"),x);ArrayList<JSONObject> all=new ArrayList<>(unique.values());all.sort((a,b)->Long.compare(releaseTime(b),releaseTime(a)));JSONArray out=new JSONArray();for(JSONObject x:all){if(out.length()>=250)break;out.put(x);}prefs(c).edit().putString("releases",out.toString()).apply();}
}
