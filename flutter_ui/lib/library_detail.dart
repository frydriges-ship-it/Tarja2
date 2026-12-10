import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'audio.dart';
import 'design.dart';
import 'artwork.dart';
import 'motion.dart';
import 'sound.dart';
import 'player.dart';
import 'features.dart';
class LibraryDetail extends StatelessWidget {
 final Audio audio;final MuseDesign design;final String name;final List<Track> tracks;final String? path;
 const LibraryDetail({super.key,required this.audio,required this.design,required this.name,required this.tracks,this.path});
 @override Widget build(BuildContext context){
 final direct=path==null?tracks:tracks.where((t)=>t.folder==path).toList();
 final sub=<String,List<Track>>{};
 if(path!=null){for(final t in tracks){if(!t.folder.startsWith('$path/'))continue;final part=t.folder.substring(path!.length+1).split('/').first;if(part.isNotEmpty)sub.putIfAbsent('$path/$part',()=>[]).add(t);}}
 final keys=sub.keys.toList()..sort();
 final total=tracks.fold<int>(0,(n,t)=>n+t.duration);
 return Scaffold(body:SafeArea(child:Column(children:[
 Row(children:[MuseIcon(Icons.arrow_back,tap:()=>Navigator.pop(context),label:'Назад'),Expanded(child:Text(path!=null?'Папки':'Медиатека',style:const TextStyle(color:dim))),MuseIcon(Icons.play_circle_outline,tap:tracks.isEmpty?null:()=>audio.play(tracks,0),label:'Играть всё')]),
 Expanded(child:CustomScrollView(slivers:[
 SliverToBoxAdapter(child:Padding(padding:const EdgeInsets.fromLTRB(20,12,20,18),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
 Row(children:[SizedBox(width:96,height:96,child:path!=null?ColoredBox(color:surface,child:Icon(Icons.folder_outlined,size:50,color:design.color)):Artwork(audio:audio,id:tracks.isEmpty?'':tracks.first.id,pixels:320,radius:8)),const SizedBox(width:16),Expanded(child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text(name,maxLines:3,overflow:TextOverflow.ellipsis,style:const TextStyle(fontSize:27,fontWeight:FontWeight.w700,height:1.08)),const SizedBox(height:8),Text('${tracks.length} треков • ${total~/60000} мин',style:const TextStyle(color:dim,fontSize:12))]))]),
 if(path!=null)...[const SizedBox(height:10),Text(path!,maxLines:2,overflow:TextOverflow.ellipsis,style:const TextStyle(color:dim,fontSize:11))],
 const SizedBox(height:18),Wrap(spacing:10,runSpacing:8,children:[MuseAction('Играть всё',(){if(tracks.isNotEmpty)audio.play(tracks,0);},design.color),MuseAction('Случайно',(){if(tracks.isNotEmpty){final copy=List<Track>.of(tracks)..shuffle();audio.play(copy,0);}},const Color(0xffd0cfc9),icon:Icons.shuffle)])
 ]))),
 SliverList(delegate:SliverChildBuilderDelegate((c,i){final p=keys[i];return ListTile(contentPadding:const EdgeInsets.symmetric(horizontal:20),leading:Icon(Icons.folder_outlined,color:design.color,size:31),title:Text(p.split('/').last,maxLines:1),subtitle:Text('${sub[p]!.length} треков'),trailing:const Icon(Icons.chevron_right),onTap:()=>Navigator.of(context).push(MuseDetailRoute(builder:(_)=>LibraryDetail(audio:audio,design:design,name:p.split('/').last,tracks:sub[p]!,path:p),duration:design.duration)));},childCount:keys.length)),
 SliverList(delegate:SliverChildBuilderDelegate((c,i){final t=direct[i];return ValueListenableBuilder(valueListenable:audio.activeTrack,builder:(c,id,_)=>ListTile(contentPadding:const EdgeInsets.symmetric(horizontal:20),leading:SizedBox(width:46,height:46,child:Artwork(audio:audio,id:t.id,pixels:160)),title:Text(t.title,maxLines:1,overflow:TextOverflow.ellipsis,style:TextStyle(color:id==t.id?design.color:text)),subtitle:Text(t.artist,maxLines:1),trailing:Text(timeOf(t.duration),style:const TextStyle(color:dim)),onTap:()=>audio.play(direct,i),onLongPress:()=>trackActions(context,audio,t)));},childCount:direct.length))
 ])),
 Mini(audio:audio,design:design,open:()=>Navigator.of(context).push(MusePlayerRoute(builder:(_)=>Player(audio:audio,design:design),duration:design.duration)))
 ])));
 }
}
