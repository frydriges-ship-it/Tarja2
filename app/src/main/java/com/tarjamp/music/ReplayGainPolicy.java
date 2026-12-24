package com.tarjamp.music;

import java.util.regex.*;

/** Album/track normalization, source peak protection and explicit missing-tag behaviour. */
final class ReplayGainPolicy {
    static final class Tags {
        Double trackGain,albumGain,trackPeak,albumPeak;
        void add(String key,String value){
            if(key==null||value==null)return;
            String k=key.trim().toLowerCase(java.util.Locale.ROOT).replace(' ','_');
            Matcher m=Pattern.compile("^\\s*([+-]?\\d+(?:[.,]\\d+)?)\\s*(?:dB)?\\s*$",Pattern.CASE_INSENSITIVE).matcher(value);
            if(!m.matches())return;
            try{double v=Double.parseDouble(m.group(1).replace(',','.'));if(!Double.isFinite(v))return;
                switch(k){
                    case "replaygain_track_gain": if(v>=-60&&v<=30)trackGain=v;break;
                    case "replaygain_album_gain": if(v>=-60&&v<=30)albumGain=v;break;
                    case "replaygain_track_peak": if(v>0&&v<=16)trackPeak=v;break;
                    case "replaygain_album_peak": if(v>0&&v<=16)albumPeak=v;break;
                }
            }catch(NumberFormatException ignored){}
        }
    }
    static float multiplier(Tags t,boolean album,double preamp,double missing,boolean protect){
        Double gain=album?t.albumGain:t.trackGain;
        Double peak=album?t.albumPeak:t.trackPeak;
        if(gain==null&&album){gain=t.trackGain;peak=t.trackPeak;}
        if(peak==null)peak=t.trackPeak;
        double db=Math.max(-36,Math.min(6,(gain==null?missing:gain)+preamp));
        double linear=Math.pow(10,db/20);
        if(protect&&peak!=null)linear=Math.min(linear,1/peak);
        return (float)Math.max(.001,Math.min(2,linear));
    }
}
