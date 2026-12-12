package com.tarjamp.music;
import java.util.*;
/** Immutable-input selection: no view access or audio decoding. */
final class WaveSelection{
 static final class Result{final ArrayList<Track> tracks;final int analyzed;Result(ArrayList<Track> t,int n){tracks=t;analyzed=n;}}
 static int integer(Map<String,?> p,String k,int fallback){Object v=p.get(k);return v instanceof Number?((Number)v).intValue():fallback;}
 static long number(Map<String,?> p,String k){Object v=p.get(k);return v instanceof Number?((Number)v).longValue():0L;}
 static String key(Track t){return t.id+":"+t.duration+":"+t.uri.toString().hashCode();}
 static final String[] GENRES={"Рок","Поп","Метал","Хип-хоп / рэп","Электроника","Танцевальная","Джаз","Классика","Блюз","Фолк","Панк","R&B / соул","Шансон","Саундтреки","Кантри","Регги","Без жанра"};
 static final String RUS="Русская",FOREIGN="Зарубежная",UNKNOWN="Не определено";
 static String words(String raw){return raw==null?"":raw.toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("[^\\p{L}\\p{N}]+"," ").trim();}
 // Stable artist identity for common Russian/Latin transliteration, without changing file tags.
 static final java.util.concurrent.ConcurrentHashMap<String,String> ARTIST_KEYS=new java.util.concurrent.ConcurrentHashMap<>();
 // Normalize surname-first credits only for recognizable Russian personal names.
 static final Set<String> GIVEN_NAMES=new HashSet<>(Arrays.asList(("oleg aleksandr alexandr alexander aleksei aleksey alexey alexei andrei andrey anton artem artyom boris vadim valentin valeriy valery vasiliy vasily viktor victor vitaliy vitaly vladimir vladislav vyacheslav gennadiy gennady georgiy georgy grigoriy grigory denis dmitriy dmitry evgeniy evgeny eugene ivan igor ilya kirill konstantin leonid lev maksim maxim mikhail michael nikita nikolay nikolai pavel petr pyotr roman rodion ruslan sergei sergey stanislav stepan timur fedor fyodor yuriy yuri yury yaroslav alla alina anastasiya anastasia anna valeriya valeria vera viktoriya victoria galina daria darya ekaterina katerina elena yelena elizaveta zhanna irina kristina larisa lyudmila ludmila mariya maria marina nadezhda natalya natalia nina oksana olga polina svetlana sofia sofya tatiana tatyana yuliya yulia yana").split(" ")));
 static boolean russianSurname(String s){return s.length()>3&&(s.endsWith("ov")||s.endsWith("ova")||s.endsWith("ev")||s.endsWith("eva")||s.endsWith("in")||s.endsWith("ina")||s.endsWith("skiy")||s.endsWith("sky")||s.endsWith("skaya")||s.endsWith("enko")||s.endsWith("uk")||s.endsWith("yuk")||s.endsWith("ich")||s.endsWith("oy")||s.endsWith("ykh"));}
 static String personalNameOrder(String key){String[] parts=key.split(" ");if(parts.length==2&&!GIVEN_NAMES.contains(parts[0])&&GIVEN_NAMES.contains(parts[1])&&russianSurname(parts[0]))return parts[1]+" "+parts[0];return key;}
 static String artistKey(String raw){if(raw==null)return "";String cached=ARTIST_KEYS.get(raw);if(cached!=null)return cached;String value=words(raw);StringBuilder b=new StringBuilder();String alphabet="абвгдежзийклмнопрстуфхцчшщъыьэюя";String[] latin={"a","b","v","g","d","e","zh","z","i","y","k","l","m","n","o","p","r","s","t","u","f","kh","ts","ch","sh","shch","","y","","e","yu","ya"};for(int j=0;j<value.length();j++){char c=value.charAt(j);int n=alphabet.indexOf(c);if(n>=0)b.append(latin[n]);else b.append(c);}String key=personalNameOrder(b.toString());if(ARTIST_KEYS.size()>16000)ARTIST_KEYS.clear();ARTIST_KEYS.put(raw,key);return key;}
 static boolean sameArtist(String a,String b){return artistKey(a).equals(artistKey(b));}
 static boolean cyrillicArtist(String value){if(value==null)return false;for(int i=0;i<value.length();i++)if(Character.UnicodeScript.of(value.charAt(i))==Character.UnicodeScript.CYRILLIC)return true;return false;}
 static boolean has(String text,String... options){String hay=" "+text+" ";for(String token:options)if(hay.contains(" "+token+" "))return true;return false;}
 static String folderRule(Map<String,?> rules,String prefix,String folder){String best="";int length=-1;for(Map.Entry<String,?> entry:rules.entrySet()){String key=entry.getKey();if(!key.startsWith(prefix)||!(entry.getValue() instanceof String))continue;String path=key.substring(prefix.length());if(!path.isEmpty()&&LibraryScanner.inside(folder,path)&&path.length()>length){best=(String)entry.getValue();length=path.length();}}return best;}
 static String region(Track t,Map<String,?> rules){String assigned=folderRule(rules,"region:",t.folder);if(!assigned.isEmpty())return assigned;String g=words(t.genre);if(has(g,"russian rock","russian pop","russian metal","russian rap","russian hip hop","русский рок","русская музыка","русский рэп","русский реп","русский поп","русская поп музыка","русский метал"))return RUS;return UNKNOWN;}
 static boolean genre(Track t,String wanted,Map<String,?> rules){if(wanted.isEmpty())return true;String manual=folderRule(rules,"genre:",t.folder);if(!manual.isEmpty())return wanted.equals(manual);String g=words(t.genre);switch(wanted){
 case "Рок":return has(g,"rock","рок","grunge","гранж","rockabilly","britpop");
 case "Поп":return has(g,"pop","поп","synthpop","синтипоп","estrada","эстрада");
 case "Метал":return has(g,"metal","метал","металл","metalcore","металкор");
 case "Хип-хоп / рэп":return has(g,"hip hop","hiphop","rap","хип хоп","рэп","реп","trap","трэп");
 case "Электроника":return has(g,"electronic","electronica","электроника","synthpop","ambient","эмбиент","techno","house","trance","dubstep","drum and bass","dnb","edm","техно","хаус","транс");
 case "Танцевальная":return has(g,"dance","танцевальная","disco","диско","edm","house","хаус","trance","транс");
 case "Джаз":return has(g,"jazz","джаз","swing","свинг");
 case "Классика":return has(g,"classical","классика","opera","опера","baroque","барокко","symphony","симфония");
 case "Блюз":return has(g,"blues","блюз");
 case "Фолк":return has(g,"folk","фолк","народная","ethnic","world music");
 case "Панк":return has(g,"punk","панк","hardcore","хардкор");
 case "R&B / соул":return has(g,"r b","rnb","rhythm and blues","soul","соул","funk","фанк");
 case "Шансон":return has(g,"chanson","шансон");
 case "Саундтреки":return has(g,"soundtrack","ost","score","саундтрек","саундтреки");
 case "Кантри":return has(g,"country","кантри");
 case "Регги":return has(g,"reggae","регги","ska","ска");
 case "Без жанра":return g.isEmpty()||has(g,"unknown","неизвестный","без жанра");
 default:return g.equals(words(wanted))||has(g,words(wanted));}}
 static boolean facets(Track t,int decade,String genre,String region,Map<String,?> rules){boolean era=decade==0||decade==-1&&(t.year<=0||t.year>2100)||decade>0&&t.year>=decade&&t.year<decade+10;return era&&(region.isEmpty()||region.equals(region(t,rules)))&&genre(t,genre,rules);}
 static Result compute(List<Track> all,Set<String> liked,Map<String,?> features,Map<String,?> history,Map<String,?> moods,Map<String,?> excluded,String source,String mood,String tempo,int order,boolean sort){return compute(all,liked,features,history,moods,excluded,source,mood,tempo,order,sort,0,"","",Collections.emptyMap());}
 static Result compute(List<Track> all,Set<String> liked,Map<String,?> features,Map<String,?> history,Map<String,?> moods,Map<String,?> excluded,String source,String mood,String tempo,int order,boolean sort,int decade,String genre,String region,Map<String,?> rules){
  Set<String> popular=new HashSet<>();if(source.equals("Любимые артисты")){Map<String,Integer> counts=new HashMap<>();for(Track t:all){int n=integer(history,"count:"+t.id,0)+(liked.contains(""+t.id)?3:0);if(n>0)counts.put(artistKey(t.artist),counts.getOrDefault(artistKey(t.artist),0)+n);}ArrayList<String> names=new ArrayList<>(counts.keySet());names.sort((a,b)->Integer.compare(counts.get(b),counts.get(a)));popular.addAll(names.subList(0,Math.min(10,names.size())));}
  ArrayList<Track> out=new ArrayList<>();int analyzed=0;long now=System.currentTimeMillis();for(Track t:all){if(Thread.currentThread().isInterrupted())break;String k=key(t);int bpm=integer(features,k,-1),energy=integer(features,"energy:"+k,-1);if(features.containsKey("energy:"+k))analyzed++;if(Boolean.TRUE.equals(excluded.get(k)))continue;long last=number(history,"last:"+t.id);boolean src=source.equals("Вся коллекция")||source.equals("Любимые артисты")&&popular.contains(artistKey(t.artist))||source.equals("Избранное")&&liked.contains(""+t.id)||source.equals("Забытая музыка")&&(last==0||now-last>30L*86400000)||source.equals("Недавно слушал")&&last>0&&now-last<7L*86400000;if(!src||!facets(t,decade,genre,region,rules))continue;
  Object v=moods.get(k);String manual=v instanceof String?(String)v:"";boolean moodMatch=mood.isEmpty()||mood.equals(manual)||manual.isEmpty()&&(mood.equals("Энергичная")&&energy>=65||mood.equals("Спокойная")&&energy>=0&&energy<=35);boolean tempoMatch=tempo.isEmpty()||tempo.equals("Медленный темп")&&bpm>=55&&bpm<95||tempo.equals("Средний темп")&&bpm>=95&&bpm<130||tempo.equals("Быстрый темп")&&bpm>=130;if(moodMatch&&tempoMatch)out.add(t);}
  if(sort){if(order==0)out=TsunaIntelligence.rank(out,all,liked,history,features,System.nanoTime());else Collections.shuffle(out);if(order==1)out.sort(Comparator.comparingLong(t->number(history,"last:"+t.id)));else if(order==2)out.sort((a,b)->Integer.compare(integer(history,"count:"+b.id,0),integer(history,"count:"+a.id,0)));else if(order==3){Map<String,ArrayDeque<Track>> buckets=new LinkedHashMap<>();for(Track t:out)buckets.computeIfAbsent(artistKey(t.artist),a->new ArrayDeque<>()).add(t);out.clear();while(!buckets.isEmpty()){Iterator<ArrayDeque<Track>> it=buckets.values().iterator();while(it.hasNext()){ArrayDeque<Track> q=it.next();out.add(q.remove());if(q.isEmpty())it.remove();}}}}
  return new Result(out,analyzed);
 }
}