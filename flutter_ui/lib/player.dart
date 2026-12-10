import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'audio.dart';
import 'design.dart';
import 'artwork.dart';
import 'motion.dart';
import 'sound.dart';
import 'dart:ui' show FontFeature;
class Mini extends StatelessWidget{
 final Audio audio;final MuseDesign design;final VoidCallback open;
 const Mini({super.key,required this.audio,required this.design,required this.open});
 @override Widget build(BuildContext context)=>ValueListenableBuilder(valueListenable:audio.playback,builder:(c,s,_){
 final total=(s['duration'] as num?)?.toDouble()??0;
 return GestureDetector(behavior:HitTestBehavior.opaque,onTap:open,onVerticalDragEnd:(d){if((d.primaryVelocity??0)<-80)open();},onHorizontalDragEnd:(d){final v=d.primaryVelocity??0;if(v.abs()>150)audio.command(v<0?'next':'previous');},
 child:ColoredBox(color:surface,child:Column(children:[
 ValueListenableBuilder(valueListenable:audio.position,builder:(c,p,_)=>LinearProgressIndicator(value:total>0?(p/total).clamp(0.0,1.0).toDouble():0,minHeight:2,color:design.color,backgroundColor:line)),
 Padding(padding:const EdgeInsets.fromLTRB(12,6,6,6),child:SizedBox(height:math.max(48.0,design.miniHeight.toDouble()-12),child:Row(children:[
 if(design.miniArt==1)SizedBox(width:math.max(48.0,design.miniHeight.toDouble()-12),height:math.max(48.0,design.miniHeight.toDouble()-12),child:RepaintBoundary(child:Artwork(audio:audio,id:s['id']?.toString()??'',pixels:160))),
 const SizedBox(width:12),Expanded(child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
 Text(s['title']?.toString()??'Выбери музыку',maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(fontWeight:FontWeight.w700,color:text)),
 const SizedBox(height:4),Text(s['artist']?.toString()??'TARJA MUSE',maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(color:dim,fontSize:12))])),
 MuseIcon(s['playing']==true?Icons.pause_rounded:Icons.play_arrow_rounded,tap:()=>audio.command('toggle'),size:30,label:'Играть / пауза'),
 MuseIcon(Icons.skip_next_rounded,tap:()=>audio.command('next'),label:'Следующий')])))])));
 });
}
class SeekPanel extends StatefulWidget {
 final Audio audio;final int duration;final Color color;final String id;
 const SeekPanel({super.key,required this.audio,required this.duration,required this.color,required this.id});
 @override State<SeekPanel> createState()=>_SeekPanelState();
}
class _SeekPanelState extends State<SeekPanel>{
 double? drag;
 @override void didUpdateWidget(SeekPanel old){super.didUpdateWidget(old);if(old.id!=widget.id)drag=null;}
 @override Widget build(BuildContext context)=>ValueListenableBuilder(valueListenable:widget.audio.position,builder:(c,p,_){
 final max=math.max(1,widget.duration).toDouble();final value=(drag??p.toDouble()).clamp(0.0,max).toDouble();
 return Column(children:[SliderTheme(data:SliderTheme.of(context).copyWith(trackHeight:3,activeTrackColor:widget.color,inactiveTrackColor:line,thumbColor:widget.color,thumbShape:const RoundSliderThumbShape(enabledThumbRadius:5),overlayShape:const RoundSliderOverlayShape(overlayRadius:16)),child:Slider(value:value,max:max,onChanged:widget.duration>0?(v)=>setState(()=>drag=v):null,onChangeEnd:(v) async {final id=widget.id;await widget.audio.command('seek',{'ms':v.round()});if(mounted&&id==widget.id)setState(()=>drag=null);})),Row(mainAxisAlignment:MainAxisAlignment.spaceBetween,children:[Text(timeOf(value.round()),style:const TextStyle(color:dim,fontFeatures:[FontFeature.tabularFigures()])),Text('-${timeOf(math.max(0,widget.duration-value.round()))}',style:const TextStyle(color:dim,fontFeatures:[FontFeature.tabularFigures()]))])]);
 });
}
class Player extends StatefulWidget{
 final Audio audio;final MuseDesign design;
 const Player({super.key,required this.audio,required this.design});
 @override State<Player> createState()=>_PlayerState();
}
class _PlayerState extends State<Player>{
 double dy=0,dx=0;
 MusePlayerRoute? get motionRoute {final route=ModalRoute.of(context);return route is MusePlayerRoute?route:null;}
 void queue()=>Navigator.of(context).push(PageRouteBuilder(pageBuilder:(c,a,b)=>QueuePage(audio:widget.audio,design:widget.design),transitionDuration:widget.design.duration,reverseTransitionDuration:widget.design.duration));
 void sound()=>Navigator.of(context).push(PageRouteBuilder(pageBuilder:(c,a,b)=>SoundPage(design:widget.design),transitionDuration:widget.design.duration,reverseTransitionDuration:widget.design.duration));
 @override Widget build(BuildContext context)=>AnimatedBuilder(animation:widget.design,builder:(c,_)=>Scaffold(body:SafeArea(child:ValueListenableBuilder(valueListenable:widget.audio.playback,builder:(c,s,_){
 final duration=(s['duration'] as num?)?.toInt()??0;final color=widget.design.color;final id=s['id']?.toString()??'';
 final cover=GestureDetector(behavior:HitTestBehavior.opaque,onHorizontalDragStart:(_)=>dx=0,onHorizontalDragUpdate:(d)=>dx+=d.delta.dx,onHorizontalDragEnd:(_){if(dx.abs()>60)widget.audio.command(dx<0?'next':'previous');},onVerticalDragStart:(_)=>dy=0,onVerticalDragUpdate:(d)=>dy+=d.delta.dy,onVerticalDragEnd:(_){if(dy>65)Navigator.pop(context);else if(dy < -65)queue();},child:FractionallySizedBox(widthFactor:widget.design.coverSize/100,child:AspectRatio(aspectRatio:1,child:RepaintBoundary(child:Artwork(audio:widget.audio,id:id,radius:widget.design.coverRadius.toDouble(),pixels:1024)))));
 final info=Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text(s['title']?.toString()??'Нет трека',maxLines:2,overflow:TextOverflow.ellipsis,style:TextStyle(color:text,fontSize:widget.design.titleSize.toDouble(),fontWeight:FontWeight.w700,height:1.08,letterSpacing:-1.2)),const SizedBox(height:8),Text(s['artist']?.toString()??'Выбери музыку',maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(color:dim,fontSize:16)),const SizedBox(height:5),Text(s['album']?.toString()??'',maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(color:dim,fontSize:12))]);
 return LayoutBuilder(builder:(c,b)=>Stack(fit:StackFit.expand,children:[if(widget.design.backdrop==1&&id.isNotEmpty)...[Positioned.fill(child:RepaintBoundary(child:Artwork(audio:widget.audio,id:id,radius:0,pixels:320))),const Positioned.fill(child:DecoratedBox(decoration:BoxDecoration(gradient:LinearGradient(begin:Alignment.topCenter,end:Alignment.bottomCenter,colors:[Color(0xe6111113),Color(0xf2111113),Color(0xff111113)]))))],SingleChildScrollView(child:ConstrainedBox(constraints:BoxConstraints(minHeight:b.maxHeight),child:Padding(padding:const EdgeInsets.fromLTRB(22,4,22,18),child:Column(crossAxisAlignment:CrossAxisAlignment.stretch,children:[
 Row(children:[MuseIcon(Icons.keyboard_arrow_down,tap:()=>Navigator.pop(context),label:'Свернуть'),Expanded(child:GestureDetector(behavior:HitTestBehavior.opaque,onVerticalDragStart:(_)=>motionRoute?.beginDrag(),onVerticalDragUpdate:(d)=>motionRoute?.dragBy(d.delta.dy,MediaQuery.sizeOf(context).height),onVerticalDragEnd:(d)=>motionRoute?.finish(context,d.primaryVelocity??0,MediaQuery.sizeOf(context).height),onVerticalDragCancel:()=>motionRoute?.cancel(),child:Column(children:[Container(width:30,height:3,color:dim),const SizedBox(height:8),Text('T A R J A   /   M U S E',style:TextStyle(color:color,fontSize:10,fontWeight:FontWeight.w700)),const SizedBox(height:3),Text('${(s['index'] as num? ?? -1)+1} / ${s['count']??0}',style:const TextStyle(color:dim,fontSize:12))]))),MuseIcon(Icons.queue_music,tap:queue,label:'Очередь')]),
 const SizedBox(height:14),
 if(widget.design.layout==3)...[
 for(final block in widget.design.blocks)...[
 if(block==0)cover,
 if(block==1)info,
 if(block==2)SeekPanel(audio:widget.audio,duration:duration,color:color,id:id),
 if(block==3)Row(mainAxisAlignment:MainAxisAlignment.spaceBetween,children:[
 MuseIcon(Icons.shuffle,tap:()=>widget.audio.command('shuffle'),color:s['shuffle']==true?color:dim,label:'Случайный порядок'),
 MuseIcon(Icons.skip_previous_rounded,tap:()=>widget.audio.command('previous'),size:36,label:'Предыдущий'),
 GestureDetector(onTap:()=>widget.audio.command('toggle'),child:Container(width:widget.design.buttonSize.toDouble(),height:widget.design.buttonSize.toDouble(),decoration:BoxDecoration(color:widget.design.controls==1?Colors.transparent:color,border:Border.all(color:color,width:1.5),borderRadius:BorderRadius.circular(widget.design.controls==2?40:10)),child:Center(child:Icon(s['playing']==true?Icons.pause_rounded:Icons.play_arrow_rounded,color:widget.design.controls==1?color:bg,size:40)))),
 MuseIcon(Icons.skip_next_rounded,tap:()=>widget.audio.command('next'),size:36,label:'Следующий'),
 MuseIcon(s['repeat']==true?Icons.repeat_one:Icons.repeat,tap:()=>widget.audio.command('repeat'),color:s['repeat']==true||s['repeatAll']==true?color:dim,label:'Повтор')]),
 SizedBox(height:widget.design.blockGap.toDouble()),
 ]
 ]else...[
 if(widget.design.layout==1)...[info,SizedBox(height:widget.design.blockGap.toDouble()),cover]else if(widget.design.layout==2)...[Stack(alignment:Alignment.bottomCenter,children:[cover,Positioned(left:14,right:14,bottom:0,child:Container(padding:const EdgeInsets.fromLTRB(12,32,12,12),decoration:const BoxDecoration(gradient:LinearGradient(begin:Alignment.topCenter,end:Alignment.bottomCenter,colors:[Colors.transparent,Color(0xf0111113)])),child:info))])]else...[cover,SizedBox(height:widget.design.blockGap.toDouble()),info],
 SizedBox(height:widget.design.blockGap.toDouble()),SeekPanel(audio:widget.audio,duration:duration,color:color,id:id),
 SizedBox(height:widget.design.blockGap.toDouble()),Row(mainAxisAlignment:MainAxisAlignment.spaceBetween,children:[
 MuseIcon(Icons.shuffle,tap:()=>widget.audio.command('shuffle'),color:s['shuffle']==true?color:dim,label:'Случайный порядок'),
 MuseIcon(Icons.skip_previous_rounded,tap:()=>widget.audio.command('previous'),size:36,label:'Предыдущий'),
 GestureDetector(onTap:()=>widget.audio.command('toggle'),child:Container(width:widget.design.buttonSize.toDouble(),height:widget.design.buttonSize.toDouble(),decoration:BoxDecoration(color:widget.design.controls==1?Colors.transparent:color,border:Border.all(color:color,width:1.5),borderRadius:BorderRadius.circular(widget.design.controls==2?40:10)),child:Center(child:Icon(s['playing']==true?Icons.pause_rounded:Icons.play_arrow_rounded,color:widget.design.controls==1?color:bg,size:40)))),
 MuseIcon(Icons.skip_next_rounded,tap:()=>widget.audio.command('next'),size:36,label:'Следующий'),
 MuseIcon(s['repeat']==true?Icons.repeat_one:Icons.repeat,tap:()=>widget.audio.command('repeat'),color:s['repeat']==true||s['repeatAll']==true?color:dim,label:'Повтор')])
 ],
 const SizedBox(height:18),const Divider(color:line),Row(children:[MuseIcon(Icons.graphic_eq,tap:sound,color:color,label:'Эквалайзер'),ValueListenableBuilder(valueListenable:widget.audio.favorites,builder:(c,ids,_)=>MuseIcon(ids.contains(id)?Icons.favorite:Icons.favorite_border,tap:()=>widget.audio.favorite(id),color:ids.contains(id)?color:dim,label:'Избранное')),Expanded(child:Text(s['engine']?.toString()??'BASS',textAlign:TextAlign.center,style:const TextStyle(color:dim,fontSize:11,letterSpacing:1))),MuseIcon(Icons.queue_music,tap:queue,label:'Очередь')])
 ]))))]));
 }))));
}
class QueuePage extends StatefulWidget {
 final Audio audio;final MuseDesign design;
 const QueuePage({super.key,required this.audio,required this.design});
 @override State<QueuePage> createState()=>_QueuePageState();
}
class _QueuePageState extends State<QueuePage>{
 late final Future<List<dynamic>> data=Audio.channel.invokeListMethod<dynamic>('queue').then((v)=>v??[]);
 @override Widget build(BuildContext context)=>Scaffold(body:SafeArea(child:Column(children:[
 Row(children:[MuseIcon(Icons.arrow_back,tap:()=>Navigator.pop(context),label:'Назад'),const Expanded(child:Text('Очередь',style:TextStyle(fontSize:25,fontWeight:FontWeight.w700)))]),
 Expanded(child:FutureBuilder<List<dynamic>>(future:data,builder:(c,s){if(s.hasError)return Center(child:Text(s.error.toString()));if(!s.hasData)return const Center(child:CircularProgressIndicator());final rows=s.data!;return ValueListenableBuilder(valueListenable:widget.audio.activeTrack,builder:(c,id,_)=>ListView.builder(itemCount:rows.length,itemBuilder:(c,i){final t=Track(rows[i] as Map);return ListTile(leading:SizedBox(width:48,height:48,child:Artwork(audio:widget.audio,id:t.id)),title:Text(t.title,maxLines:1,overflow:TextOverflow.ellipsis,style:TextStyle(color:id==t.id?widget.design.color:text)),subtitle:Text(t.artist,maxLines:1),onTap:()=>widget.audio.command('queuePlay',{'index':i}));}));}))
 ])));
}
