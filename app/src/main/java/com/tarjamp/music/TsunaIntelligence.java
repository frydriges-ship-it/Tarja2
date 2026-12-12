package com.tarjamp.music;
import java.util.*;
/** Local adaptive ranking. No network, decoding, or neural inference on the playback path. */
final class TsunaIntelligence {
 static long n(Map<String,?> p,String k){Object v=p.get(k);return v instanceof Number?((Number)v).longValue():0;}
 static String artist(Track t){return WaveSelection.artistKey(t.artist);}
 static String genre(Track t){return WaveSelection.words(t.genre);}
 static final class Profile{
   final Map<String,Double> artists=new HashMap<>(),genres=new HashMap<>();
   final Map<Long,Double> tracks=new HashMap<>();final double[] acoustic=new double[AcousticProfile.DIM];double acousticWeight;double total,tempoTotal,tempoWeight,energyTotal,energyWeight;
   Profile(List<Track> all,Set<String> liked,Map<String,?> history){this(all,liked,history,Collections.emptyMap());}
   Profile(List<Track> all,Set<String> liked,Map<String,?> history,Map<String,?> features){
     for(Track t:all){double weight=Math.log1p(n(history,"count:"+t.id))+.4*Math.log1p(n(history,"ms:"+t.id)/60000.0)+(liked.contains(""+t.id)?3:0);weight=Math.max(0,weight-.55*Math.log1p(n(history,"skip:"+t.id)));
       if(weight<=0)continue;tracks.put(t.id,weight);artists.merge(artist(t),weight,Double::sum);String g=genre(t);if(!g.isEmpty())genres.merge(g,weight,Double::sum);total+=weight;String key=WaveSelection.key(t);double[] shape=AcousticProfile.parse(features.get("acoustic:"+key));if(shape!=null){for(int i=0;i<shape.length;i++)acoustic[i]+=shape[i]*weight;acousticWeight+=weight;}long bpm=n(features,key);Object e=features.get("energy:"+key);if(bpm>=55&&bpm<=210){tempoTotal+=bpm*weight;tempoWeight+=weight;}if(e instanceof Number&&((Number)e).intValue()>=0){energyTotal+=((Number)e).intValue()*weight;energyWeight+=weight;}}
     if(acousticWeight>0)for(int i=0;i<acoustic.length;i++)acoustic[i]/=acousticWeight;
   }
   double soundAffinity(Track t,Map<String,?> features){String key=WaveSelection.key(t);double similarity=0;long bpm=n(features,key);if(tempoWeight>0&&bpm>=55&&bpm<=210){double target=tempoTotal/tempoWeight;double distance=Math.min(Math.abs(bpm-target),Math.min(Math.abs(bpm*2-target),Math.abs(bpm-target*2)));similarity+=.7*Math.exp(-distance/24);}Object value=features.get("energy:"+key);if(energyWeight>0&&value instanceof Number&&((Number)value).intValue()>=0)similarity+=.8*Math.exp(-Math.abs(((Number)value).doubleValue()-energyTotal/energyWeight)/26);if(acousticWeight>0)similarity+=1.8*AcousticProfile.similarity(acoustic,AcousticProfile.parse(features.get("acoustic:"+key)));return similarity;}
   double affinity(Track t){return Math.min(2.6,.85*Math.log1p(artists.getOrDefault(artist(t),0.0)))+Math.min(1.2,.35*Math.log1p(genres.getOrDefault(genre(t),0.0)))+Math.min(1.5,.5*Math.log1p(tracks.getOrDefault(t.id,0.0)));}
 }
 static ArrayList<Track> rank(List<Track> candidates,List<Track> all,Set<String> liked,Map<String,?> history,Map<String,?> features,long seed){
   Profile profile=new Profile(all,liked,history,features);Random random=new Random(seed);long now=System.currentTimeMillis();Map<Long,Double> score=new HashMap<>();
   for(Track t:candidates){long last=n(history,"last:"+t.id);double days=last==0?90:Math.max(0,(now-last)/86400000.0);
     double freshness=Math.min(3.0,Math.log1p(days)*.75),repeatPenalty=last==0?0:4.4*Math.exp(-days/2.5);
     double exposure=profile.affinity(t);double novelty=profile.tracks.containsKey(t.id)?0:.75;
     score.put(t.id,exposure+profile.soundAffinity(t,features)+freshness+novelty-repeatPenalty-.85*Math.log1p(n(history,"skip:"+t.id))+random.nextDouble()*1.8);}
   Map<String,ArrayDeque<Track>> buckets=new HashMap<>();ArrayList<Track> sorted=new ArrayList<>(candidates);sorted.sort((a,b)->Double.compare(score.get(b.id),score.get(a.id)));
   for(Track t:sorted)buckets.computeIfAbsent(artist(t),k->new ArrayDeque<>()).add(t);
   Comparator<String> comparator=(a,b)->{int cmp=Double.compare(score.get(buckets.get(b).peek().id),score.get(buckets.get(a).peek().id));return cmp==0?a.compareTo(b):cmp;};
   PriorityQueue<String> heap=new PriorityQueue<>(comparator);heap.addAll(buckets.keySet());ArrayDeque<String> cooldown=new ArrayDeque<>();ArrayList<Track> result=new ArrayList<>(sorted.size());
   while(!heap.isEmpty()||!cooldown.isEmpty()){
     if(heap.isEmpty())heap.add(cooldown.removeFirst());
     String key=heap.remove();ArrayDeque<Track> queue=buckets.get(key);result.add(queue.removeFirst());if(!queue.isEmpty())cooldown.addLast(key);
     if(cooldown.size()>2)heap.add(cooldown.removeFirst());
   }
   return result;
 }
 static ArrayList<Track> related(Track seed,List<Track> all,Map<String,?> features,Map<String,?> history,boolean byArtist){
   String key=WaveSelection.key(seed);double[] shape=AcousticProfile.parse(features.get("acoustic:"+key));long bpm=n(features,key);String g=genre(seed),artist=artist(seed);ArrayList<Track> out=new ArrayList<>();Map<Long,Double> score=new HashMap<>();for(Track t:all){if(t.id==seed.id)continue;String k=WaveSelection.key(t);double v=AcousticProfile.similarity(shape,AcousticProfile.parse(features.get("acoustic:"+k)))*3.5;long tempo=n(features,k);if(bpm>0&&tempo>0)v+=.7*Math.exp(-Math.abs(bpm-tempo)/25.0);if(!g.isEmpty()&&g.equals(genre(t)))v+=1.6;if(artist.equals(artist(t)))v+=byArtist?2.3:.65;v-=.4*Math.log1p(n(history,"skip:"+t.id));if(v<=0)continue;out.add(t);score.put(t.id,v);}out.sort((a,b)->Double.compare(score.get(b.id),score.get(a.id)));ArrayList<Track> result=new ArrayList<>();Map<String,Integer> counts=new HashMap<>();for(Track t:out){String a=artist(t);int count=counts.getOrDefault(a,0);if(count>=(!byArtist?3:6))continue;counts.put(a,count+1);result.add(t);if(result.size()>=30)break;}return result;
 }
 static ArrayList<Track> discovery(List<Track> ranked,Set<String> seen,int limit){
   ArrayList<Track> out=new ArrayList<>();Set<String> albums=new HashSet<>();Map<String,Integer> artists=new HashMap<>();Set<Long> ids=new HashSet<>();
   for(int pass=0;pass<3;pass++){for(Track t:ranked){String artist=artist(t);if(ids.contains(t.id)||(pass<2&&seen.contains(""+t.id))||artists.getOrDefault(artist,0)>=(pass==0?1:2))continue;String album=artist+"|"+WaveSelection.words(t.album);if(!albums.add(album))continue;ids.add(t.id);artists.merge(artist,1,Integer::sum);out.add(t);if(out.size()>=limit)return out;}}
   return out;
 }
 static ArrayList<String> preferredArtists(List<Track> all,Set<String> liked,Map<String,?> history,int limit){
   Profile profile=new Profile(all,liked,history);Map<String,String> names=new LinkedHashMap<>();for(Track t:all)if(!artist(t).isEmpty())names.merge(artist(t),t.artist,(a,b)->!WaveSelection.cyrillicArtist(a)&&WaveSelection.cyrillicArtist(b)?b:a);
   ArrayList<String> keys=new ArrayList<>(names.keySet());keys.sort((a,b)->Double.compare(profile.artists.getOrDefault(b,0.0),profile.artists.getOrDefault(a,0.0)));
   ArrayList<String> out=new ArrayList<>();for(String key:keys){out.add(names.get(key));if(out.size()>=limit)break;}return out;
 }
}
