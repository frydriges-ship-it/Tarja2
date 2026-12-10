import 'dart:math' as math;
import 'dart:typed_data';
import 'dart:ui' show FontFeature;
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'audio.dart';
import 'design.dart';
import 'sound.dart';
import 'motion.dart';

void main(){WidgetsFlutterBinding.ensureInitialized();SystemChrome.setSystemUIOverlayStyle(const SystemUiOverlayStyle(statusBarColor:Colors.transparent,statusBarIconBrightness:Brightness.light,systemNavigationBarColor:Colors.transparent,systemNavigationBarIconBrightness:Brightness.light));runApp(const MuseApp());}
class MuseApp extends StatelessWidget{
 const MuseApp({super.key});
 @override Widget build(BuildContext context)=>MaterialApp(debugShowCheckedModeBanner:false,title:'TARJA MUSE',theme:ThemeData(useMaterial3:false,brightness:Brightness.dark,scaffoldBackgroundColor:bg,splashFactory:NoSplash.splashFactory,colorScheme:ColorScheme.fromSeed(seedColor:MuseDesign.accents.first,brightness:Brightness.dark,surface:bg)),home:const Home());
}
class Artwork extends StatefulWidget{
 final Audio audio; final String id; final double radius;
 const Artwork({super.key,required this.audio,required this.id,this.radius=3});
 @override State<Artwork> createState()=>_ArtworkState();
}
class _ArtworkState extends State<Artwork>{
 Future<Uint8List?>? future;
 void load(){future=widget.audio.art(widget.id);}
 @override void initState(){super.initState();load();}
 @override void didUpdateWidget(Artwork old){super.didUpdateWidget(old);if(old.id!=widget.id)load();}
 @override Widget build(BuildContext context)=>ClipRRect(borderRadius:BorderRadius.circular(widget.radius),child:FutureBuilder<Uint8List?>(key:ValueKey(widget.id),future:future,builder:(c,s)=>s.data!=null?Image.memory(s.data!,fit:BoxFit.cover,gaplessPlayback:false,filterQuality:FilterQuality.medium):const ColoredBox(color:surface,child:Center(child:Icon(Icons.album_outlined,color:dim,size:30)))));
}
class Home extends StatefulWidget{const Home({super.key});@override State<Home> createState()=>_HomeState();}
class _HomeState extends State<Home>{
 final audio=Audio();final design=MuseDesign();int tab=0,category=0,sort=0;String query='';String? group;bool search=false;final folderHistory=<String?>[];
 static const categories=['Треки','Альбомы','Артисты','Папки','Избранное'];
 @override void initState(){super.initState();audio.start();Audio.channel.invokeMapMethod<dynamic,dynamic>('getDesign').then((m){if(mounted&&m!=null)design.apply(m);}).catchError((Object _){});}
 @override void dispose(){audio.dispose();design.dispose();super.dispose();}
 void openFolder(String path){setState((){folderHistory.add(group);group=path;});}
 void backGroup(){setState((){group=category==3&&folderHistory.isNotEmpty?folderHistory.removeLast():null;});}
 void preference(String key,int value){design.set(key,value);audio.command('setDesign',{'key':key,'value':value});}
 void openPlayer(){Navigator.of(context).push(MusePlayerRoute(builder:(c)=>Player(audio:audio,design:design),duration:design.duration));}
 void openSound(){Navigator.of(context).push(PageRouteBuilder(pageBuilder:(c,a,b)=>SoundPage(design:design),transitionDuration:Duration.zero,reverseTransitionDuration:Duration.zero));}
 Future<void> chooseIcon(int value) async{try{await Audio.channel.invokeMethod('setIcon',{'value':value});if(mounted)design.set('icon',value);}catch(e){if(mounted)ScaffoldMessenger.of(context).showSnackBar(SnackBar(content:Text('Не удалось сменить иконку: $e')));}}
 List<Track> filtered(){final q=query.toLowerCase();final list=audio.tracks.where((t)=>(category!=4||audio.favorites.value.contains(t.id))&&(category==3||group==null||groupKey(t)==group)&&(q.isEmpty||'${t.title} ${t.artist} ${t.album}'.toLowerCase().contains(q))).toList();if(sort==1)list.sort((a,b)=>b.addedAt.compareTo(a.addedAt));if(sort==2)list.sort((a,b)=>a.artist.toLowerCase().compareTo(b.artist.toLowerCase()));return list;}
 String groupKey(Track t)=>category==1?'${t.album} • ${t.artist}':category==2?t.artist:t.folder;
 String groupTitle(String s)=>category==3?(s.isEmpty?'Музыка':s.split('/').last):category==1?s.split(' • ').first:s;
 Widget top()=>Padding(padding:const EdgeInsets.fromLTRB(20,8,10,8),child:Row(children:[Expanded(child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text('T A R J A   /   M U S E',style:TextStyle(color:design.color,fontSize:10,fontWeight:FontWeight.w800)),const SizedBox(height:8),Text(tab==1?'Волна':tab==2?'Студия':group!=null?groupTitle(group!):'Медиатека',maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(fontSize:31,letterSpacing:-1.3,fontWeight:FontWeight.w700,color:text))])),if(group!=null)MuseIcon(Icons.arrow_back,tap:backGroup,label:'Назад'),if(tab==0)MuseIcon(Icons.search,tap:()=>setState((){search=!search;query='';}),label:'Поиск'),if(tab==0)MuseIcon(Icons.sort,tap:()=>setState(()=>sort=(sort+1)%3),label:'Сортировка')]));
 Widget tabs()=>SizedBox(height:44,child:ListView.separated(scrollDirection:Axis.horizontal,padding:const EdgeInsets.symmetric(horizontal:20),itemCount:categories.length,separatorBuilder:(c,i)=>const SizedBox(width:24),itemBuilder:(c,i)=>GestureDetector(behavior:HitTestBehavior.opaque,onTap:()=>setState((){category=i;group=null;folderHistory.clear();query='';}),child:Column(mainAxisAlignment:MainAxisAlignment.end,children:[Text(categories[i],style:TextStyle(color:category==i?text:dim,fontWeight:category==i?FontWeight.w700:FontWeight.w400,fontSize:14)),const SizedBox(height:12),Container(height:2,width:category==i?42:0,color:design.color)]))));
 Widget trackList(List<Track> list)=>ValueListenableBuilder(valueListenable:audio.activeTrack,builder:(c,activeId,_)=>ListView.builder(key:PageStorageKey('list-$category-$group'),padding:const EdgeInsets.fromLTRB(20,0,20,14),itemCount:list.length,itemBuilder:(c,i){final t=list[i];final active=activeId==t.id;return GestureDetector(behavior:HitTestBehavior.opaque,onTap:()=>audio.play(list,i),onLongPress:()=>audio.favorite(t.id),child:Container(height:design.density==0?57:design.density==2?79:67,decoration:const BoxDecoration(border:Border(bottom:BorderSide(color:line,width:.5))),child:Row(children:[SizedBox(width:45,height:45,child:Artwork(audio:audio,id:t.id)),const SizedBox(width:12),Expanded(child:Column(mainAxisAlignment:MainAxisAlignment.center,crossAxisAlignment:CrossAxisAlignment.start,children:[Text(t.title,maxLines:1,overflow:TextOverflow.ellipsis,style:TextStyle(color:active?design.color:text,fontWeight:FontWeight.w600,fontSize:15)),const SizedBox(height:4),Text(t.artist,maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(color:dim,fontSize:12))])),if(audio.favorites.value.contains(t.id))Padding(padding:const EdgeInsets.only(right:8),child:Icon(Icons.favorite,color:design.color,size:15)),if(active)Icon(Icons.equalizer,color:design.color,size:19)else Text(timeOf(t.duration),style:const TextStyle(color:dim,fontSize:12)),const SizedBox(width:8)])));}));
 Widget folders(List<Track> list){
   final direct=<Track>[],children=<String,int>{};
   final root=group;
   for(final t in list){
     final path=t.folder;
     if(root!=null){
       if(path==root){direct.add(t);continue;}
       if(!path.startsWith('$root/'))continue;
     }else if(path.isEmpty){direct.add(t);continue;}
     final relative=root==null?path:path.substring(root.length+1);
     final parts=relative.split('/').where((p)=>p.isNotEmpty).toList();
     if(parts.isEmpty){direct.add(t);continue;}
     final next=root==null?(path.startsWith('/')?'/':'')+parts.first:'$root/${parts.first}';
     children.update(next,(v)=>v+1,ifAbsent:()=>1);
   }
   final keys=children.keys.toList()..sort((a,b)=>a.toLowerCase().compareTo(b.toLowerCase()));
   return Column(children:[
     if(root!=null)Padding(padding:const EdgeInsets.fromLTRB(20,8,20,10),child:Row(children:[MuseIcon(Icons.arrow_upward,tap:backGroup,label:'Уровень выше'),Expanded(child:Text(root,style:const TextStyle(color:dim,fontSize:12),maxLines:2,overflow:TextOverflow.ellipsis))])),
     Expanded(child:ListView.builder(key:PageStorageKey('folders-$root'),padding:const EdgeInsets.fromLTRB(20,0,20,16),itemCount:keys.length+direct.length,itemBuilder:(c,i){
       if(i<keys.length){final path=keys[i];return GestureDetector(behavior:HitTestBehavior.opaque,onTap:()=>openFolder(path),child:Container(height:69,decoration:const BoxDecoration(border:Border(bottom:BorderSide(color:line,width:.5))),child:Row(children:[Icon(Icons.folder_outlined,color:design.color,size:31),const SizedBox(width:15),Expanded(child:Column(mainAxisAlignment:MainAxisAlignment.center,crossAxisAlignment:CrossAxisAlignment.start,children:[Text(path.split('/').last,maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(fontSize:15,fontWeight:FontWeight.w600)),Text('${children[path]} треков',style:const TextStyle(color:dim,fontSize:12))])),const Icon(Icons.chevron_right,color:dim)])));}
       final at=i-keys.length;final t=direct[at];
       return ListTile(contentPadding:EdgeInsets.zero,leading:SizedBox(width:46,height:46,child:Artwork(audio:audio,id:t.id)),title:Text(t.title,maxLines:1,overflow:TextOverflow.ellipsis),subtitle:Text(t.artist,maxLines:1,overflow:TextOverflow.ellipsis),trailing:Text(timeOf(t.duration),style:const TextStyle(color:dim,fontSize:12)),onTap:()=>audio.play(direct,at),onLongPress:()=>audio.favorite(t.id));
     }))
   ]);
 }
 Widget library(){
 if(audio.loading)return Center(child:CircularProgressIndicator(color:design.color));
 if(!audio.allowed)return Center(child:MuseAction('Доступ к музыке',audio.scan,design.color,icon:Icons.folder_open));
 final list=filtered();
 if(category==3)return folders(list);
 if(category>0&&category<4&&group==null){final groups=<String,List<Track>>{};for(final t in list){groups.putIfAbsent(groupKey(t),()=>[]).add(t);}final entries=groups.entries.toList()..sort((a,b)=>a.key.toLowerCase().compareTo(b.key.toLowerCase()));
 if(category==1)return GridView.builder(padding:const EdgeInsets.all(20),gridDelegate:const SliverGridDelegateWithFixedCrossAxisCount(crossAxisCount:2,crossAxisSpacing:16,mainAxisSpacing:18,childAspectRatio:.79),itemCount:entries.length,itemBuilder:(c,i){final e=entries[i];return GestureDetector(onTap:()=>setState(()=>group=e.key),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Expanded(child:SizedBox(width:double.infinity,child:Artwork(audio:audio,id:e.value.first.id))),const SizedBox(height:8),Text(groupTitle(e.key),maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(fontWeight:FontWeight.w700,color:text)),Text(e.value.first.artist,maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(color:dim,fontSize:12))]));});
 return ListView.builder(padding:const EdgeInsets.symmetric(horizontal:20),itemCount:entries.length,itemBuilder:(c,i){final e=entries[i];return GestureDetector(behavior:HitTestBehavior.opaque,onTap:()=>setState(()=>group=e.key),child:Container(height:74,decoration:const BoxDecoration(border:Border(bottom:BorderSide(color:line))),child:Row(children:[if(category==3)Icon(Icons.folder_outlined,color:design.color,size:34)else SizedBox(width:46,height:46,child:Artwork(audio:audio,id:e.value.first.id)),const SizedBox(width:16),Expanded(child:Column(mainAxisAlignment:MainAxisAlignment.center,crossAxisAlignment:CrossAxisAlignment.start,children:[Text(groupTitle(e.key),maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(fontSize:16,fontWeight:FontWeight.w600)),Text('${e.value.length} треков',style:const TextStyle(color:dim,fontSize:12))])),const Icon(Icons.chevron_right,color:dim)])));});}
 return Column(children:[Padding(padding:const EdgeInsets.fromLTRB(20,12,20,10),child:Row(children:[Expanded(child:Text('${list.length} треков / ${['А–Я','Новые','Артисты'][sort]}',style:const TextStyle(color:dim,fontSize:12))),if(list.isNotEmpty)MuseAction('Играть',()=>audio.play(list,0),design.color)])),Expanded(child:list.isEmpty?const Center(child:Text('Нет треков',style:TextStyle(color:dim))):trackList(list))]);
 }
 Widget wave()=>Center(child:Padding(padding:const EdgeInsets.all(28),child:Column(mainAxisAlignment:MainAxisAlignment.center,children:[CustomPaint(size:const Size(220,160),painter:WaveArt(design.color)),const SizedBox(height:28),const Text('Твоя волна',style:TextStyle(fontSize:35,fontWeight:FontWeight.w700,letterSpacing:-1.5)),const SizedBox(height:10),const Text('Локальные треки в случайном порядке. Умные подборки ещё не перенесены.',textAlign:TextAlign.center,style:TextStyle(color:dim,height:1.5)),const SizedBox(height:24),MuseAction('Запустить',(){final tracks=List<Track>.of(audio.tracks)..shuffle();if(tracks.isNotEmpty){audio.play(tracks,0);openPlayer();}},design.color) ])));
 Widget setting(String name,String key,List<String> options,int selected)=>Padding(padding:const EdgeInsets.only(bottom:24),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text(name,style:const TextStyle(fontSize:17,fontWeight:FontWeight.w700)),const SizedBox(height:12),Wrap(spacing:8,runSpacing:8,children:List.generate(options.length,(i)=>GestureDetector(onTap:()=>preference(key,i),child:Container(padding:const EdgeInsets.symmetric(horizontal:12,vertical:10),decoration:BoxDecoration(border:Border.all(color:selected==i?design.color:line)),child:Text(options[i],style:TextStyle(color:selected==i?design.color:dim,fontWeight:FontWeight.w600))))))]));
 static const iconBackgrounds=[Color(0xff202126),Color(0xff18141e),Color(0xff1a2832),Color(0xffe9e7e2)];
 static const iconForegrounds=[Color(0xffffffff),Color(0xffffbc36),Color(0xffff465c),Color(0xff15171b)];
 int? draftIcon;
 bool iconBusy=false;
 Widget iconColors(String title,List<Color> colors,int chosen,ValueChanged<int> pick)=>Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
   Text(title,style:const TextStyle(color:dim,fontSize:13)),const SizedBox(height:8),
   Row(children:List.generate(colors.length,(i)=>Expanded(child:GestureDetector(onTap:()=>pick(i),child:Container(height:42,margin:const EdgeInsets.only(right:8),decoration:BoxDecoration(color:colors[i],border:Border.all(color:chosen==i?design.color:line,width:chosen==i?3:1)),child:chosen==i?Icon(Icons.check,color:colors[i].computeLuminance()>.5?Colors.black:Colors.white):null))))),
 ]);
 Widget iconEditor(){
   final i=draftIcon??design.icon;
   return Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
     Center(child:SizedBox(width:144,height:144,child:Image.asset(i==0?'assets/muse_icon.webp':'assets/muse_icon_$i.webp',fit:BoxFit.contain))),
     const SizedBox(height:16),
     iconColors('Фон',iconBackgrounds,i~/4,(b)=>setState(()=>draftIcon=b*4+i%4)),
     const SizedBox(height:16),
     iconColors('Логотип',iconForegrounds,i%4,(f)=>setState(()=>draftIcon=(i~/4)*4+f)),
     const SizedBox(height:16),
     Row(children:[Expanded(child:Text(i==design.icon?'Текущая иконка':'Предпросмотр',style:const TextStyle(color:dim,fontSize:12))),if(i!=design.icon&&!iconBusy)MuseAction('Применить',() async {setState(()=>iconBusy=true);await chooseIcon(i);if(mounted)setState(()=>iconBusy=false);},design.color,icon:Icons.check),if(iconBusy)const SizedBox(width:24,height:24,child:CircularProgressIndicator(strokeWidth:2))]),
   ]);
 }
 Widget studio()=>ListView(padding:const EdgeInsets.fromLTRB(20,20,20,24),children:[const Text('ВНЕШНИЙ ВИД',style:TextStyle(color:dim,fontSize:11,letterSpacing:2)),const SizedBox(height:24),const Text('Акцент',style:TextStyle(fontSize:17,fontWeight:FontWeight.w700)),const SizedBox(height:12),Row(children:List.generate(MuseDesign.accents.length,(i)=>Expanded(child:GestureDetector(onTap:()=>preference('accent',i),child:Container(height:43,margin:const EdgeInsets.only(right:8),color:MuseDesign.accents[i],child:design.accent==i?const Icon(Icons.check,color:bg):null))))),const SizedBox(height:28),setting('Компоновка плеера','layout',['Обложка','Студия'],design.layout),setting('Плотность медиатеки','density',['Компактно','Средне','Свободно'],design.density),setting('Переход плеера','motion',['Выкл.','Обычный','Мягкий'],design.motion),const Text('Иконка приложения',style:TextStyle(fontSize:17,fontWeight:FontWeight.w700)),const SizedBox(height:12),iconEditor(),const SizedBox(height:24),const Divider(color:line),ListTile(contentPadding:EdgeInsets.zero,title:const Text('Обновить медиатеку'),trailing:const Icon(Icons.refresh),onTap:audio.scan),ListTile(contentPadding:EdgeInsets.zero,title:const Text('Эквалайзер и DSP'),subtitle:const Text('BASS • 10 полос / DSP'),trailing:const Icon(Icons.chevron_right),onTap:openSound),const SizedBox(height:24),const Text('TARJA MUSE  /  1.4.0',style:TextStyle(color:dim,letterSpacing:2,fontSize:11))]);
 Widget navigation()=>Container(decoration:const BoxDecoration(border:Border(top:BorderSide(color:line))),height:58,child:Row(children:List.generate(3,(i)=>Expanded(child:GestureDetector(behavior:HitTestBehavior.opaque,onTap:()=>setState((){tab=i;group=null;folderHistory.clear();query='';search=false;}),child:Column(mainAxisAlignment:MainAxisAlignment.center,children:[Icon([Icons.library_music_outlined,Icons.waves,Icons.tune][i],color:tab==i?design.color:dim,size:23),const SizedBox(height:4),Text(['Музыка','Волна','Студия'][i],style:TextStyle(color:tab==i?design.color:dim,fontSize:11,fontWeight:FontWeight.w600))]))))));
 @override Widget build(BuildContext context)=>AnimatedBuilder(animation:Listenable.merge([audio,design,audio.favorites]),builder:(c,_)=>PopScope(canPop:group==null,onPopInvokedWithResult:(didPop,result){if(!didPop&&group!=null)backGroup();},child:Scaffold(body:SafeArea(child:Column(children:[top(),if(tab==0)tabs(),if(tab==0&&search)Padding(padding:const EdgeInsets.fromLTRB(20,12,20,0),child:TextField(autofocus:true,onChanged:(v)=>setState(()=>query=v),decoration:const InputDecoration(hintText:'Поиск по медиатеке',prefixIcon:Icon(Icons.search),enabledBorder:UnderlineInputBorder(borderSide:BorderSide(color:line))))),if(audio.error!=null)Padding(padding:const EdgeInsets.symmetric(horizontal:20),child:Text(audio.error!,maxLines:2,overflow:TextOverflow.ellipsis,style:TextStyle(color:design.color))),Expanded(child:KeyedSubtree(key:ValueKey('$tab-$category-$group'),child:tab==1?wave():tab==2?studio():library())),Mini(audio:audio,design:design,open:openPlayer),navigation()])))));
}
class WaveArt extends CustomPainter{
 final Color color;WaveArt(this.color);
 @override void paint(Canvas canvas,Size size){for(int i=0;i<14;i++){final path=Path();for(int x=0;x<=220;x++){final t=x/220;final y=size.height/2+math.sin(t*math.pi*3.1+i*.28)*math.sin(t*math.pi)* (17+i*2.7);if(x==0){path.moveTo(0,y);}else{path.lineTo(t*size.width,y);}}canvas.drawPath(path,Paint()..color=color.withValues(alpha:.25+i*.045)..style=PaintingStyle.stroke..strokeWidth=1.6);}}
 @override bool shouldRepaint(WaveArt old)=>old.color!=color;
}
class Mini extends StatelessWidget{
 final Audio audio;final MuseDesign design;final VoidCallback open;
 const Mini({super.key,required this.audio,required this.design,required this.open});
 @override Widget build(BuildContext context)=>ValueListenableBuilder(valueListenable:audio.playback,builder:(c,s,_){
 final total=(s['duration'] as num?)?.toDouble()??0;
 return GestureDetector(behavior:HitTestBehavior.opaque,onTap:open,onVerticalDragEnd:(d){if((d.primaryVelocity??0)<-80)open();},onHorizontalDragEnd:(d){final v=d.primaryVelocity??0;if(v.abs()>150)audio.command(v<0?'next':'previous');},
 child:ColoredBox(color:surface,child:Column(children:[
 ValueListenableBuilder(valueListenable:audio.position,builder:(c,p,_)=>LinearProgressIndicator(value:total>0?(p/total).clamp(0.0,1.0).toDouble():0,minHeight:2,color:design.color,backgroundColor:line)),
 Padding(padding:const EdgeInsets.fromLTRB(12,9,6,9),child:Row(children:[
 SizedBox(width:52,height:52,child:RepaintBoundary(child:Artwork(audio:audio,id:s['id']?.toString()??''))),
 const SizedBox(width:12),Expanded(child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
 Text(s['title']?.toString()??'Выбери музыку',maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(fontWeight:FontWeight.w700,color:text)),
 const SizedBox(height:4),Text(s['artist']?.toString()??'TARJA MUSE',maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(color:dim,fontSize:12))])),
 MuseIcon(s['playing']==true?Icons.pause_rounded:Icons.play_arrow_rounded,tap:()=>audio.command('toggle'),size:30,label:'Играть / пауза'),
 MuseIcon(Icons.skip_next_rounded,tap:()=>audio.command('next'),label:'Следующий')]))])));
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
 void queue()=>Navigator.of(context).push(PageRouteBuilder(pageBuilder:(c,a,b)=>QueuePage(audio:widget.audio,design:widget.design),transitionDuration:Duration.zero,reverseTransitionDuration:Duration.zero));
 void sound()=>Navigator.of(context).push(PageRouteBuilder(pageBuilder:(c,a,b)=>SoundPage(design:widget.design),transitionDuration:Duration.zero,reverseTransitionDuration:Duration.zero));
 @override Widget build(BuildContext context)=>AnimatedBuilder(animation:widget.design,builder:(c,_)=>Scaffold(body:SafeArea(child:ValueListenableBuilder(valueListenable:widget.audio.playback,builder:(c,s,_){
 final duration=(s['duration'] as num?)?.toInt()??0;final color=widget.design.color;final id=s['id']?.toString()??'';
 final cover=GestureDetector(behavior:HitTestBehavior.opaque,onHorizontalDragStart:(_)=>dx=0,onHorizontalDragUpdate:(d)=>dx+=d.delta.dx,onHorizontalDragEnd:(_){if(dx.abs()>60)widget.audio.command(dx<0?'next':'previous');},onVerticalDragStart:(_)=>dy=0,onVerticalDragUpdate:(d)=>dy+=d.delta.dy,onVerticalDragEnd:(_){if(dy>65)Navigator.pop(context);else if(dy < -65)queue();},child:AspectRatio(aspectRatio:1,child:RepaintBoundary(child:Artwork(audio:widget.audio,id:id,radius:2))));
 final info=Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text(s['title']?.toString()??'Нет трека',maxLines:2,overflow:TextOverflow.ellipsis,style:const TextStyle(color:text,fontSize:30,fontWeight:FontWeight.w700,height:1.08,letterSpacing:-1.2)),const SizedBox(height:8),Text(s['artist']?.toString()??'Выбери музыку',maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(color:dim,fontSize:16)),const SizedBox(height:5),Text(s['album']?.toString()??'',maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(color:dim,fontSize:12))]);
 return LayoutBuilder(builder:(c,b)=>SingleChildScrollView(child:ConstrainedBox(constraints:BoxConstraints(minHeight:b.maxHeight),child:Padding(padding:const EdgeInsets.fromLTRB(22,4,22,18),child:Column(crossAxisAlignment:CrossAxisAlignment.stretch,children:[
 Row(children:[MuseIcon(Icons.keyboard_arrow_down,tap:()=>Navigator.pop(context),label:'Свернуть'),Expanded(child:GestureDetector(behavior:HitTestBehavior.opaque,onVerticalDragStart:(_)=>motionRoute?.beginDrag(),onVerticalDragUpdate:(d)=>motionRoute?.dragBy(d.delta.dy,MediaQuery.sizeOf(context).height),onVerticalDragEnd:(d)=>motionRoute?.finish(context,d.primaryVelocity??0,MediaQuery.sizeOf(context).height),onVerticalDragCancel:()=>motionRoute?.cancel(),child:Column(children:[Container(width:30,height:3,color:dim),const SizedBox(height:8),Text('T A R J A   /   M U S E',style:TextStyle(color:color,fontSize:10,fontWeight:FontWeight.w700)),const SizedBox(height:3),Text('${(s['index'] as num? ?? -1)+1} / ${s['count']??0}',style:const TextStyle(color:dim,fontSize:12))]))),MuseIcon(Icons.queue_music,tap:queue,label:'Очередь')]),
 const SizedBox(height:14),if(widget.design.layout==1)...[info,const SizedBox(height:22),cover]else...[cover,const SizedBox(height:23),info],
 const SizedBox(height:20),SeekPanel(audio:widget.audio,duration:duration,color:color,id:id),
 const SizedBox(height:18),Row(mainAxisAlignment:MainAxisAlignment.spaceBetween,children:[
 MuseIcon(Icons.shuffle,tap:()=>widget.audio.command('shuffle'),color:s['shuffle']==true?color:dim,label:'Случайный порядок'),
 MuseIcon(Icons.skip_previous_rounded,tap:()=>widget.audio.command('previous'),size:36,label:'Предыдущий'),
 GestureDetector(onTap:()=>widget.audio.command('toggle'),child:Container(width:76,height:68,color:color,child:Center(child:Icon(s['playing']==true?Icons.pause_rounded:Icons.play_arrow_rounded,color:bg,size:40)))),
 MuseIcon(Icons.skip_next_rounded,tap:()=>widget.audio.command('next'),size:36,label:'Следующий'),
 MuseIcon(s['repeat']==true?Icons.repeat_one:Icons.repeat,tap:()=>widget.audio.command('repeat'),color:s['repeat']==true||s['repeatAll']==true?color:dim,label:'Повтор')]),
 const SizedBox(height:18),const Divider(color:line),Row(children:[MuseIcon(Icons.graphic_eq,tap:sound,color:color,label:'Эквалайзер'),ValueListenableBuilder(valueListenable:widget.audio.favorites,builder:(c,ids,_)=>MuseIcon(ids.contains(id)?Icons.favorite:Icons.favorite_border,tap:()=>widget.audio.favorite(id),color:ids.contains(id)?color:dim,label:'Избранное')),Expanded(child:Text(s['engine']?.toString()??'BASS',textAlign:TextAlign.center,style:const TextStyle(color:dim,fontSize:11,letterSpacing:1))),MuseIcon(Icons.queue_music,tap:queue,label:'Очередь')])
 ])))));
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
