
import 'package:flutter/material.dart';
import 'design.dart';
import 'audio.dart';
import 'artwork.dart';
import 'motion.dart';
import 'player.dart';

class AppearancePage extends StatelessWidget{
 final Audio audio;final MuseDesign design;final void Function(String,int) save;
 const AppearancePage({super.key,required this.audio,required this.design,required this.save});
 Widget section(String name)=>Padding(padding:const EdgeInsets.only(top:18,bottom:10),child:Text(name.toUpperCase(),style:TextStyle(color:design.color,letterSpacing:1.7,fontSize:11,fontWeight:FontWeight.w800)));
 Widget choice(String key,List<String> items,int current,{int offset=0})=>Wrap(spacing:8,runSpacing:8,children:List.generate(items.length,(i)=>ChoiceChip(label:Text(items[i]),selected:current==i+offset,selectedColor:design.color.withValues(alpha:.28),onSelected:(_)=>save(key,i+offset))));
 Widget slider(String key,String label,int value,int low,int high)=>Column(children:[
 Row(children:[Expanded(child:Text(label)),Text('$value',style:const TextStyle(color:dim))]),
 Slider(value:value.toDouble(),min:low.toDouble(),max:high.toDouble(),activeColor:design.color,onChanged:(v)=>design.set(key,v.round()),onChangeEnd:(v)=>save(key,v.round()))
 ]);
 Widget preview()=>Container(height:192,decoration:BoxDecoration(color:surface,border:Border.all(color:line)),child:ValueListenableBuilder(valueListenable:audio.playback,builder:(c,s,_){
 final cover=SizedBox(width:118*design.coverSize/100,height:118*design.coverSize/100,child:Artwork(audio:audio,id:s['id']?.toString()??'',radius:design.coverRadius.toDouble(),pixels:320));
 return Padding(padding:const EdgeInsets.all(14),child:Row(children:[cover,const SizedBox(width:16),Expanded(child:Column(mainAxisAlignment:MainAxisAlignment.center,crossAxisAlignment:CrossAxisAlignment.start,children:[
 Text(s['title']?.toString()??'Твой трек',maxLines:1,overflow:TextOverflow.ellipsis,style:TextStyle(fontSize:design.titleSize*.62,fontWeight:FontWeight.w700)),const SizedBox(height:7),Text(s['artist']?.toString()??'TARJA MUSE',maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(color:dim,fontSize:11)),const SizedBox(height:12),Container(height:3,color:design.color),const SizedBox(height:13),Row(mainAxisAlignment:MainAxisAlignment.spaceBetween,children:[const Icon(Icons.skip_previous),Container(width:42,height:34,decoration:BoxDecoration(color:design.controls==1?Colors.transparent:design.color,border:Border.all(color:design.color),borderRadius:BorderRadius.circular(design.controls==2?24:7)),child:Icon(Icons.play_arrow,color:design.controls==1?design.color:bg)),const Icon(Icons.skip_next)])
 ]))]));
 }));
 @override Widget build(BuildContext context)=>AnimatedBuilder(animation:design,builder:(c,_){
 return Scaffold(body:SafeArea(child:Column(children:[
 Row(children:[MuseIcon(Icons.arrow_back,tap:()=>Navigator.pop(context),label:'Назад'),const Expanded(child:Text('Конструктор',style:TextStyle(fontSize:26,fontWeight:FontWeight.w700)))]),
 Padding(padding:const EdgeInsets.symmetric(horizontal:18),child:preview()),
 Expanded(child:ListView(padding:const EdgeInsets.fromLTRB(18,0,18,24),children:[
 section('Компоновка'),choice('layout',['Классика','Студия','Кино'],design.layout),
 section('Обложка'),slider('coverSize','Размер, %',design.coverSize,55,100),slider('coverRadius','Скругление',design.coverRadius,0,32),
 section('Типографика'),slider('titleSize','Размер названия',design.titleSize,20,36),
 section('Управление'),choice('controls',['Заливка','Контур','Капсула'],design.controls),
 section('Фон'),choice('backdrop',['Однотонный','Из обложки'],design.backdrop),
 section('Медиатека'),choice('grid',['Список','2 колонки','3 колонки'],design.grid,offset:1),
 section('Движение'),choice('motion',['Откл.','Обычное','Мягкое'],design.motion),
 const SizedBox(height:18),MuseAction('Открыть полный плеер',()=>Navigator.of(context).push(MusePlayerRoute(builder:(_)=>Player(audio:audio,design:design),duration:design.duration)),design.color,icon:Icons.open_in_full)
 ]))
 ])));
 });
}
