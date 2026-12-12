package com.tarjamp.music;
import java.util.*;
/** JVM fixtures for the real WaveSelection model, independent of Android decoding. */
public final class WaveSelectionTest {
 static void check(boolean value,String name){if(!value)throw new AssertionError(name);}
 public static void main(String[] args){
  check(WaveSelection.sameArtist("Олег Газманов","Oleg Gazmanov"),"Russian and Latin artist alias");
  check(WaveSelection.sameArtist("Олег Газманов","Gazmanov Oleg"),"surname first Latin");
  check(WaveSelection.sameArtist("Олег Газманов","Газманов, Олег"),"surname first Cyrillic");
  check(!WaveSelection.sameArtist("Linkin Park","Park Linkin"),"band word order stays intact");
  check(WaveSelection.sameArtist("  ОЛЕГ  ГАЗМАНОВ ","oleg gazmanov"),"case and spacing");
  check(WaveSelection.sameArtist("Алла Пугачёва","Alla Pugacheva"),"yo normalization");
  check(WaveSelection.sameArtist("Виктор Цой","Viktor Tsoy"),"common transliteration");
  check(!WaveSelection.sameArtist("Олег Газманов","Родион Газманов"),"distinct artists remain distinct");
  Track rock=new Track(1,1989,"Russian Rock","/Music/Russian/Rock");
  Track pop=new Track(2,1995,"Pop","/Music/Russian/Pop");
  Track metal=new Track(3,1999,"Heavy Metal","/Music/Foreign/Metal");
  Track unknown=new Track(4,0,"","/Music/RussianOther");
  Track edge=new Track(5,1990,"Alternative Rock","/Music/Russian/Rock/Foreign");
  Map<String,Object> rules=new HashMap<>();
  rules.put("region:/Music/Russian",WaveSelection.RUS);
  rules.put("region:/Music/Foreign",WaveSelection.FOREIGN);
  rules.put("region:/Music/Russian/Rock/Foreign",WaveSelection.FOREIGN);
  check(WaveSelection.facets(rock,1980,"Рок",WaveSelection.RUS,rules),"Russian rock 1980s");
  check(!WaveSelection.facets(rock,1990,"Рок",WaveSelection.RUS,rules),"decade boundary");
  check(WaveSelection.facets(pop,1990,"Поп",WaveSelection.RUS,rules),"Russian pop 1990s");
  check(WaveSelection.facets(metal,1990,"Метал",WaveSelection.FOREIGN,rules),"foreign metal");
  check(WaveSelection.facets(edge,1990,"Рок",WaveSelection.FOREIGN,rules),"longest folder wins");
  check(WaveSelection.facets(unknown,-1,"Без жанра",WaveSelection.UNKNOWN,rules),"unknown stays unknown");
  rules.put("genre:/Music/Russian/Pop","Рок");
  check(WaveSelection.facets(pop,1990,"Рок",WaveSelection.RUS,rules),"manual genre override");
  check(!WaveSelection.facets(pop,1990,"Поп",WaveSelection.RUS,rules),"override precedes tag");
  Map<String,Object> excluded=Map.of(WaveSelection.key(rock),true);
  WaveSelection.Result r=WaveSelection.compute(Arrays.asList(rock,pop,metal,unknown,edge),Collections.emptySet(),Collections.emptyMap(),Collections.emptyMap(),Collections.emptyMap(),excluded,"Вся коллекция","","",0,false,1990,"Рок",WaveSelection.RUS,rules);
  check(r.tracks.size()==1&&r.tracks.get(0)==pop,"combined filters use actual track selection");
  ArrayList<Track> samples=new ArrayList<>(Arrays.asList(rock,pop,metal,unknown,edge));
  Map<String,Object> history=new HashMap<>();history.put("count:"+metal.id,50);history.put("ms:"+metal.id,1200000L);
  ArrayList<Track> ranked=TsunaIntelligence.rank(samples,samples,Set.of(""+metal.id),history,Collections.emptyMap(),91);
  check(ranked.size()==samples.size()&&new HashSet<>(ranked).size()==samples.size(),"all candidates appear exactly once");
  check(ranked.get(0)==metal,"strong listening preference influences rank");
  check(TsunaIntelligence.preferredArtists(samples,Set.of(""+metal.id),history,1).get(0).equals(metal.artist),"preferred artist based on actual history");
  check(TsunaIntelligence.rank(samples,samples,Set.of(""+metal.id),history,Collections.emptyMap(),91).equals(ranked),"repeatable rank with fixed seed");
  ArrayList<Track> discovery=TsunaIntelligence.discovery(ranked,Set.of(""+metal.id),2);
  check(discovery.size()==2&&!discovery.contains(metal),"unseen recommendations precede previously exposed track");
  check(!TsunaIntelligence.discovery(ranked,Collections.emptySet(),5).isEmpty(),"discovery has usable fallback");
  System.out.println("Wave selection, recommendation diversity and exposure checks passed");
 }
}
// Minimal stand-ins for the Android-dependent input classes; production model is compiled unchanged.
final class Track {
 final long id,duration=120000;final int year;final String genre,folder,artist,uri,album;
 Track(long id,int year,String genre,String folder){this.id=id;this.year=year;this.genre=genre;this.folder=folder;artist=folder.endsWith("Rock")?"Rock artist":folder.endsWith("Metal")?"Metal artist":"Artist "+id;uri="fixture:"+id;album="Album "+id;}
}
final class LibraryScanner {
 static boolean inside(String folder,String root){return root.isEmpty()||folder.equals(root)||folder.startsWith(root+"/");}
}
