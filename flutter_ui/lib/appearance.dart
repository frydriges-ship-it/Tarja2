
import 'package:flutter/material.dart';
import 'design.dart';
import 'audio.dart';
import 'artwork.dart';
import 'motion.dart';
import 'player.dart';

class AppearancePage extends StatefulWidget {
 final Audio audio;final MuseDesign design;final void Function(String,int) save;final int initialSection;
 const AppearancePage({super.key,required this.audio,required this.design,required this.save,this.initialSection=-1});
 @override State<AppearancePage> createState()=>_AppearancePageState();
}
class _AppearancePageState extends State<AppearancePage>{
 Audio get audio=>widget.audio;
 MuseDesign get design=>widget.design;
 void save(String key,int v)=>widget.save(key,v);
 late int selected=widget.initialSection;
 String query='';
 static const sections=[
 ('Компоновка','Порядок блоков, размер отступов, расположение',Icons.dashboard_customize_outlined),
 ('Обложка','Размер, скругление, фоновое изображение',Icons.album_outlined),
 ('Оформление','Акцент, фон, цвет',Icons.palette_outlined),
 ('Типографика','Размер названия трека, текст',Icons.text_fields),
 ('Управление','Форма и размер кнопки воспроизведения',Icons.play_circle_outline),
 ('Медиатека','Сетка, плотность списка, выделение трека',Icons.library_music_outlined),
 ('Навигация','Мини-плеер, обложка, высота',Icons.view_agenda_outlined),
 ('Движение','Скорость переходов, отключение анимации',Icons.animation)
 ];
 static const blockNames=['Обложка','Название и исполнитель','Перемотка','Управление'];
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

 Widget blockEditor(){
 final order=design.blocks;
 return Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
 const Text('Перетаскивай блоки за ручки. Порядок применяется в режиме «Свободная».',style:TextStyle(color:dim,fontSize:13)),
 const SizedBox(height:10),
 ReorderableListView.builder(shrinkWrap:true,physics:const NeverScrollableScrollPhysics(),buildDefaultDragHandles:false,itemCount:order.length,onReorder:(oldIndex,newIndex){final next=List<int>.of(order);if(newIndex>oldIndex)newIndex--;next.insert(newIndex,next.removeAt(oldIndex));save('blockOrder',MuseDesign.encodeOrder(next));},itemBuilder:(c,i)=>Container(key:ValueKey(order[i]),margin:const EdgeInsets.only(bottom:6),color:surface,child:ListTile(title:Text(blockNames[order[i]]),leading:Text('${i+1}',style:TextStyle(color:design.color)),trailing:ReorderableDragStartListener(index:i,child:const Padding(padding:EdgeInsets.all(8),child:Icon(Icons.drag_handle)))))),
 ]);
 }
 List<Widget> options(int index){
 switch(index){
 case 0:return [section('Компоновка'),choice('layout',['Классика','Студия','Кино','Свободная'],design.layout),if(design.layout==3)...[section('Порядок блоков'),blockEditor()],slider('blockGap','Отступ между блоками',design.blockGap,4,32)];
 case 1:return [section('Обложка'),slider('coverSize','Размер, %',design.coverSize,55,100),slider('coverRadius','Скругление',design.coverRadius,0,32)];
 case 2:return [section('Акцент'),Wrap(spacing:8,children:List.generate(MuseDesign.accents.length,(i)=>GestureDetector(onTap:()=>save('accent',i),child:Container(width:48,height:48,color:MuseDesign.accents[i],child:design.accent==i?const Icon(Icons.check,color:bg):null)))),section('Фон'),choice('backdrop',['Однотонный','Из обложки'],design.backdrop)];
 case 3:return [section('Типографика'),slider('titleSize','Размер названия',design.titleSize,20,36)];
 case 4:return [section('Управление'),choice('controls',['Заливка','Контур','Капсула'],design.controls),slider('buttonSize','Размер кнопки воспроизведения',design.buttonSize,48,80)];
 case 5:return [section('Медиатека'),choice('grid',['Список','2 колонки','3 колонки'],design.grid,offset:1),section('Плотность'),choice('density',['Компактно','Средне','Свободно'],design.density),section('Выбранный трек'),choice('selectedStyle',['Текст','Подложка','Линия'],design.selectedStyle)];
 case 6:return [section('Мини-плеер'),choice('miniArt',['Без обложки','С обложкой'],design.miniArt),slider('miniHeight','Высота',design.miniHeight,48,72)];
 case 7:return [section('Движение'),choice('motion',['Откл.','Обычное','Мягкое'],design.motion)];
 default:return [];
 }
 }
 Widget directory()=>ListView(padding:const EdgeInsets.fromLTRB(18,8,18,24),children:[
 TextField(onChanged:(v)=>setState(()=>query=v.trim().toLowerCase()),decoration:const InputDecoration(prefixIcon:Icon(Icons.search),hintText:'Поиск по оформлению',border:OutlineInputBorder())),
 const SizedBox(height:14),
 for(int i=0;i<sections.length;i++)if(query.isEmpty||('${sections[i].$1} ${sections[i].$2}').toLowerCase().contains(query))
 ListTile(contentPadding:const EdgeInsets.symmetric(vertical:6,horizontal:6),leading:Icon(sections[i].$3,color:design.color,size:28),title:Text(sections[i].$1,style:const TextStyle(fontWeight:FontWeight.w700)),subtitle:Text(sections[i].$2,style:const TextStyle(color:dim,fontSize:12)),trailing:const Icon(Icons.chevron_right),onTap:()=>setState(()=>selected=i)),
 ]);
 @override Widget build(BuildContext context)=>AnimatedBuilder(animation:design,builder:(c,_){
 return PopScope(canPop:selected<0,onPopInvokedWithResult:(didPop,result){if(!didPop&&selected>=0)setState(()=>selected=-1);},child:Scaffold(body:SafeArea(child:Column(children:[
 Row(children:[MuseIcon(Icons.arrow_back,tap:(){if(selected>=0){setState(()=>selected=-1);}else{Navigator.pop(context);}},label:'Назад'),Expanded(child:Text(selected<0?'Оформление':sections[selected].$1,style:const TextStyle(fontSize:26,fontWeight:FontWeight.w700))),MuseIcon(Icons.open_in_full,tap:()=>Navigator.of(context).push(MusePlayerRoute(builder:(_)=>Player(audio:audio,design:design),duration:design.duration)),label:'Полный плеер')]),
 if(selected>=0&&selected<5)Padding(padding:const EdgeInsets.symmetric(horizontal:18),child:preview()),
 Expanded(child:selected<0?directory():ListView(key:ValueKey(selected),padding:const EdgeInsets.fromLTRB(18,0,18,24),children:options(selected)))
 ]))));
 });
}
