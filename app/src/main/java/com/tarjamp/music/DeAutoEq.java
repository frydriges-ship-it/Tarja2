package com.tarjamp.music;
import java.util.*;
import java.util.regex.*;

/** Strict import of common AutoEQ/Equalizer APO parametric text; no download or implied hardware calibration. */
final class DeAutoEq {
    static final class Band {final boolean enabled;final int type,hz,gain,width;final double q;Band(boolean on,int type,int hz,int gain,int width,double q){this.enabled=on;this.type=type;this.hz=hz;this.gain=gain;this.width=width;this.q=q;}}
    static final class Profile {int preamp;final List<Band> bands=new ArrayList<>();}
    static Profile parse(String raw){
        if(raw==null||raw.length()>32000)throw new IllegalArgumentException("Profile too large");
        Profile out=new Profile();Pattern pre=Pattern.compile("(?i)^Preamp:\\s*([+-]?\\d+(?:\\.\\d+)?)\\s*dB$");
        Pattern filter=Pattern.compile("(?i)^Filter\\s+(\\d+):\\s*(ON|OFF)\\s+(PK|LS|HS|LP|HP|LSC|HSC)\\s+Fc\\s+([0-9.]+)\\s*Hz(?:\\s+Gain\\s+([+-]?[0-9.]+)\\s*dB)?\\s+Q\\s+([0-9.]+)$");
        for(String line:raw.split("\\r?\\n")){
            line=line.trim();if(line.isEmpty()||line.startsWith("#"))continue;
            Matcher a=pre.matcher(line);if(a.matches()){double value=Double.parseDouble(a.group(1));if(!Double.isFinite(value)||value < -24 || value > 12)throw new IllegalArgumentException("Preamp outside supported range");out.preamp=(int)Math.round(value*10);continue;}
            Matcher b=filter.matcher(line);if(!b.matches())throw new IllegalArgumentException("Unsupported line: "+line.substring(0,Math.min(60,line.length())));
            if(out.bands.size()>=10)throw new IllegalArgumentException("Maximum 10 bands");String k=b.group(3).toUpperCase(Locale.ROOT);
            int type=k.equals("PK")?0:k.startsWith("LS")?1:k.startsWith("HS")?2:k.equals("LP")?3:4;
            if(type<3&&b.group(5)==null)throw new IllegalArgumentException("Gain required");
            double hz=Double.parseDouble(b.group(4)),gain=b.group(5)==null?0:Double.parseDouble(b.group(5)),q=Double.parseDouble(b.group(6));
            if(!Double.isFinite(hz)||!Double.isFinite(gain)||!Double.isFinite(q)||hz<20||hz>20000||gain< -15||gain>15||q<.1||q>12)throw new IllegalArgumentException("Parameter outside supported range");
            out.bands.add(new Band(b.group(2).equalsIgnoreCase("ON"),type,(int)Math.round(hz),(int)Math.round(gain*10),DeBiquad.widthFromQ(q),q));
        }
        if(out.bands.isEmpty())throw new IllegalArgumentException("No supported filters");return out;
    }
}
