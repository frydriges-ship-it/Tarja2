package com.tarjamp.music;

import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Distinguishes source data, mixer status, and Android's enumerated rather than claimed active routes. */
final class DeAudioDiagnostics {
    static void open(MainActivity h){
        LinearLayout c=h.vertical();c.setPadding(h.dp(16),h.dp(12),h.dp(16),h.dp(12));
        PlayerService s=h.service;Track t=s==null?null:s.current();BassEngine e=s==null?null:s.bassEngine;
        section(h,c,"ИСХОДНЫЙ ФАЙЛ",t==null?"Нет текущей композиции":t.title+"\n"+t.formatName()+" · "+(s.audioDescription.isEmpty()?"Метаданные ещё не получены":s.audioDescription));
        section(h,c,"ДЕКОДЕР / ВНУТРЕННЯЯ ОБРАБОТКА",s==null?"Не подключён":s.engineStatus);
        if(e!=null){
            section(h,c,"BASSmix", "Источник: "+(e.current==null?"не определён":e.current.frequency+" Гц")+"\nМикшер: "+e.rate+" Гц · 2 канала · Float32\n"+e.tuningStatus);
            AudioTuning.Processor p=e.processor;
            section(h,c,"DSP",p==null?"Не подключен":p.failed?"Ошибка обработки":p.running?String.format(java.util.Locale.ROOT,"Пиковый уровень: %.1f dBFS\nОслабление лимитера: %.1f dB",20*Math.log10(Math.max(.000001,p.peak)),p.reductionDb):"Нет измерений");
        }
        if(s!=null)section(h,c,"REPLAYGAIN",s.replayGain?String.format(java.util.Locale.ROOT,"Текущий коэффициент: %.2f dB",20*Math.log10(Math.max(.000001,s.gain))):"Выключен");
        AudioManager a=h.getSystemService(AudioManager.class);StringBuilder names=new StringBuilder();
        if(a!=null)for(AudioDeviceInfo d:a.getDevices(AudioManager.GET_DEVICES_OUTPUTS))names.append(d.getProductName()).append(" · тип ").append(d.getType()).append("\n");
        section(h,c,"ДОСТУПНЫЕ УСТРОЙСТВА ANDROID",names.length()==0?"Не обнаружены":names.toString());
        section(h,c,"ОГРАНИЧЕНИЯ","Доступные устройства не подтверждают фактический маршрут. Частота микшера не гарантирует частоту аппаратного вывода, Hi-Res или bit-perfect.");
        ScrollView scroll=new ScrollView(h);scroll.addView(c);
        new MuseDialogs.Builder(h).setTitle("Диагностика аудиотракта").setView(scroll).setPositiveButton("Закрыть",null).show();
    }
    static void replayGain(MainActivity h){
        android.content.SharedPreferences p=h.getSharedPreferences("audio",0);
        LinearLayout c=h.vertical();c.setPadding(h.dp(12),0,h.dp(12),0);
        android.widget.Switch album=h.museSwitch();album.setText("Усиление альбома (иначе трека)");album.setTextColor(h.fg);album.setChecked(p.getBoolean("rgAlbum",false));h.add(c,album);
        android.widget.Switch protect=h.museSwitch();protect.setText("Ограничивать по записанному Peak");protect.setTextColor(h.fg);protect.setChecked(p.getBoolean("rgProtect",true));h.add(c,protect);
        final int[] pre={p.getInt("rgPreamp",0)},missing={p.getInt("rgMissing",0)};
        h.audioValueSlider(c,"Предусиление",-120,120,pre[0],v->String.format(java.util.Locale.ROOT,"%.1f дБ",v/10f),v->pre[0]=v);
        h.audioValueSlider(c,"При отсутствии тега",-240,0,missing[0],v->String.format(java.util.Locale.ROOT,"%.1f дБ",v/10f),v->missing[0]=v);
        h.add(c,h.text("ID3 TXXX и FLAC Vorbis comments. Если Album Gain отсутствует, используется Track Gain. Peak-защита работает только при наличии корректного тега.",12,h.muted));
        new MuseDialogs.Builder(h).setTitle("ReplayGain").setView(c).setPositiveButton("Применить",(d,i)->{
            p.edit().putBoolean("rgAlbum",album.isChecked()).putBoolean("rgProtect",protect.isChecked()).putInt("rgPreamp",pre[0]).putInt("rgMissing",missing[0]).apply();
            if(h.service!=null)h.service.setReplayGain(h.service.replayGain);
        }).setNegativeButton("Отмена",null).show();
    }
    static void section(MainActivity h,LinearLayout c,String title,String body){h.add(c,h.label(title));h.add(c,h.text(body,14,h.fg));h.gap(c,14);}
}
