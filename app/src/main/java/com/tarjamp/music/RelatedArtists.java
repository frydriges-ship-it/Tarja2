package com.tarjamp.music;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

/** Fetch only artist names. Local play counts and file locations stay on the device. */
final class RelatedArtists {
    private static JSONArray get(String endpoint)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.deezer.com/"+endpoint).openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(5000);
        c.setInstanceFollowRedirects(false);
        try{
            if(c.getResponseCode()!=200)return null;
            try(InputStream in=c.getInputStream();ByteArrayOutputStream data=new ByteArrayOutputStream()){
                byte[] chunk=new byte[4096];int read;
                while((read=in.read(chunk))!=-1){
                    if(data.size()+read>512000||Thread.currentThread().isInterrupted())return null;
                    data.write(chunk,0,read);
                }
                return new JSONObject(data.toString("UTF-8")).optJSONArray("data");
            }
        }finally{c.disconnect();}
    }
    static List<String> find(Context c,String seed,Set<String> owned){
        ArrayList<String> names=new ArrayList<>();
        if(!TsunaCatalog.enabled(c))return names;
        String key="related:"+WaveSelection.artistKey(seed);
        JSONArray result=TsunaCatalog.read(c,key);
        try{
            if(System.currentTimeMillis()-TsunaCatalog.prefs(c).getLong(key+":time",0)>604800000L){
                JSONArray matches=get("search/artist?limit=5&q="+URLEncoder.encode(seed,"UTF-8"));
                if(matches!=null)for(int i=0;i<matches.length();i++){
                    JSONObject match=matches.getJSONObject(i);
                    long id=match.optLong("id");
                    if(id<=0||!WaveSelection.sameArtist(seed,match.optString("name")))continue;
                    if(!TsunaCatalog.enabled(c))return names;
                    JSONArray related=get("artist/"+id+"/related?limit=20");
                    if(related==null)break;
                    JSONArray fresh=new JSONArray();
                    for(int j=0;j<related.length();j++){
                        String name=related.getJSONObject(j).optString("name").trim();
                        if(!name.isEmpty()&&name.length()<128)fresh.put(name);
                    }
                    if(fresh.length()>0){
                        result=fresh;
                        TsunaCatalog.prefs(c).edit().putString(key,result.toString()).putLong(key+":time",System.currentTimeMillis()).apply();
                    }
                    break;
                }
            }
        }catch(Exception ignored){/* cached suggestions remain available */}
        for(int i=0;i<result.length();i++){
            String name=result.optString(i);
            if(!owned.contains(WaveSelection.artistKey(name))&&!names.contains(name))names.add(name);
        }
        Collections.shuffle(names);
        return names;
    }
}
