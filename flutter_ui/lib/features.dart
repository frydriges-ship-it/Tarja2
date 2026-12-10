import 'package:flutter/material.dart';
import 'audio.dart';
import 'design.dart';
import 'artwork.dart';

Future<dynamic> api(String method,[Map<String,dynamic>? args])=>Audio.channel.invokeMethod(method,args);
void fail(BuildContext c,Object e){if(c.mounted)ScaffoldMessenger.of(c).showSnackBar(SnackBar(content:Text(e.toString())));}
Widget heading(BuildContext c,String name)=>Row(children:[MuseIcon(Icons.arrow_back,tap:()=>Navigator.pop(c),label:'Назад'),Expanded(child:Text(name,maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(fontSize:24,fontWeight:FontWeight.w700)))]);
Future<String?> askName(BuildContext c) async {String value='';return showDialog<String>(context:c,builder:(d)=>AlertDialog(title:const Text('Новый плейлист'),content:TextField(autofocus:true,maxLength:120,onChanged:(v)=>value=v,decoration:const InputDecoration(hintText:'Название')),actions:[TextButton(onPressed:()=>Navigator.pop(d),child:const Text('Отмена')),TextButton(onPressed:()=>Navigator.pop(d,value.trim()),child:const Text('Создать'))]));}
Future<void> trackActions(BuildContext context,Audio audio,Track t) async{
 final a=await showModalBottomSheet<int>(context:context,backgroundColor:surface,builder:(c)=>SafeArea(child:Column(mainAxisSize:MainAxisSize.min,children:[
 ListTile(leading:SizedBox(width:48,height:48,child:Artwork(audio:audio,id:t.id,pixels:160)),title:Text(t.title,maxLines:1),subtitle:Text(t.artist)),
 ListTile(leading:const Icon(Icons.favorite_border),title:Text(audio.favorites.value.contains(t.id)?'Убрать из избранного':'В избранное'),onTap:()=>Navigator.pop(c,0)),
 ListTile(leading:const Icon(Icons.queue_music),title:const Text('Добавить в очередь'),onTap:()=>Navigator.pop(c,1)),
 ListTile(leading:const Icon(Icons.playlist_add),title:const Text('Добавить в плейлист'),onTap:()=>Navigator.pop(c,2)),
 ListTile(leading:const Icon(Icons.info_outline),title:const Text('Информация о файле'),onTap:()=>Navigator.pop(c,3))
 ])));
 if(!context.mounted||a==null)return;
 try{
 if(a==0)await audio.favorite(t.id);
 if(a==1){await api('queueAdd',{'id':t.id});await audio.poll();}
 if(a==2){final m=Map<dynamic,dynamic>.from(await api('playlists') as Map);if(!context.mounted)return;String? n=await showDialog<String>(context:context,builder:(c)=>SimpleDialog(title:const Text('Плейлист'),children:[SimpleDialogOption(onPressed:()=>Navigator.pop(c,''),child:const Text('+ Новый')),for(final k in m.keys)SimpleDialogOption(onPressed:()=>Navigator.pop(c,k.toString()),child:Text(k.toString()))]));if(n==''&&context.mounted)n=await askName(context);if(n!=null&&n.isNotEmpty)await api('playlistEdit',{'name':n,'id':t.id,'op':'add'});}
 if(a==3&&context.mounted)await showDialog<void>(context:context,builder:(c)=>AlertDialog(title:Text(t.title),content:Text('${t.artist}\n${t.album}\n${t.folder}\n${timeOf(t.duration)}'),actions:[TextButton(onPressed:()=>Navigator.pop(c),child:const Text('Закрыть'))]));
 }catch(e){if(context.mounted)fail(context,e);}
}
class CollectionTools extends StatefulWidget {
 final Audio audio;final MuseDesign design;final bool history;
 const CollectionTools({super.key,required this.audio,required this.design,this.history=false});
 @override State<CollectionTools> createState()=>_CollectionToolsState();
}
class _CollectionToolsState extends State<CollectionTools>{
 Map<dynamic,dynamic> data={};String? selected;int mode=0;bool busy=true;String? error;
 @override void initState(){super.initState();load();}
 Future<void> load()async{try{final m=await api(widget.history?'history':'playlists');if(mounted)setState((){data=Map<dynamic,dynamic>.from(m as Map);busy=false;error=null;});}catch(e){if(mounted)setState((){error=e.toString();busy=false;});}}
 Future<void> edit(String op,String name,[String? id])async{try{await api('playlistEdit',{'op':op,'name':name,'id':id});await load();}catch(e){if(mounted)fail(context,e);}}
 int stat(String k,Track t)=>(data['$k:${t.id}'] as num?)?.toInt()??0;
 @override Widget build(BuildContext context){
 final all=widget.audio.tracks;
 final tracks=widget.history?(all.where((t)=>stat('last',t)>0).toList()..sort((a,b)=>stat(mode==0?'last':'count',b).compareTo(stat(mode==0?'last':'count',a)))):all.where((t)=>(data[selected] as List? ?? []).contains(t.id)).toList();
 Widget content;
 if(busy){content=const Center(child:CircularProgressIndicator());}
 else if(error!=null){content=Center(child:Text(error!));}
 else if(!widget.history&&selected==null){content=ListView(children:[for(final k in data.keys)ListTile(leading:Icon(Icons.playlist_play,color:widget.design.color),title:Text(k.toString()),subtitle:Text('${(data[k] as List).length} треков'),onTap:()=>setState(()=>selected=k.toString()),trailing:MuseIcon(Icons.delete_outline,tap:()async{final ok=await showDialog<bool>(context:context,builder:(c)=>AlertDialog(title:Text('Удалить $k?'),actions:[TextButton(onPressed:()=>Navigator.pop(c,false),child:const Text('Отмена')),TextButton(onPressed:()=>Navigator.pop(c,true),child:const Text('Удалить'))]));if(ok==true)await edit('delete',k.toString());},label:'Удалить'))]);}
 else{content=ListView.builder(itemCount:tracks.length,itemBuilder:(c,i){final t=tracks[i];return ListTile(leading:SizedBox(width:46,height:46,child:Artwork(audio:widget.audio,id:t.id,pixels:160)),title:Text(t.title,maxLines:1,overflow:TextOverflow.ellipsis),subtitle:Text(t.artist,maxLines:1),trailing:widget.history?Text('${stat('count',t)}'):MuseIcon(Icons.remove_circle_outline,tap:()=>edit('remove',selected!,t.id),label:'Убрать'),onTap:()=>widget.audio.play(tracks,i),onLongPress:()=>trackActions(context,widget.audio,t));});}
 return PopScope(canPop:selected==null,onPopInvokedWithResult:(didPop,r){if(!didPop&&selected!=null)setState(()=>selected=null);},child:Scaffold(body:SafeArea(child:Column(children:[
 Row(children:[MuseIcon(Icons.arrow_back,tap:(){if(selected!=null){setState(()=>selected=null);}else{Navigator.pop(context);}},label:'Назад'),Expanded(child:Text(widget.history?'Прослушивания':selected??'Плейлисты',maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(fontSize:25,fontWeight:FontWeight.w700))),if(!widget.history&&selected==null)MuseIcon(Icons.add,tap:()async{final n=await askName(context);if(n!=null&&n.isNotEmpty)await edit('create',n);},label:'Создать')]),
 if(widget.history)Padding(padding:const EdgeInsets.all(14),child:Column(children:[Text('${all.fold<int>(0,(n,t)=>n+stat('ms',t))~/60000} мин  •  ${all.fold<int>(0,(n,t)=>n+stat('count',t))} прослушиваний',style:TextStyle(color:widget.design.color,fontSize:18)),Wrap(spacing:8,children:[ChoiceChip(label:const Text('Недавние'),selected:mode==0,onSelected:(_)=>setState(()=>mode=0)),ChoiceChip(label:const Text('Частые'),selected:mode==1,onSelected:(_)=>setState(()=>mode=1))])])),
 if(tracks.isNotEmpty)Padding(padding:const EdgeInsets.all(12),child:MuseAction('Играть всё',()=>widget.audio.play(tracks,0),widget.design.color)),
 Expanded(child:content)
 ]))));
 }
}
class TransportTools extends StatefulWidget {
 final MuseDesign design;const TransportTools({super.key,required this.design});
 @override State<TransportTools> createState()=>_TransportToolsState();
}
class _TransportToolsState extends State<TransportTools>{
 Map<dynamic,dynamic>? data;String? error;
 @override void initState(){super.initState();load();}
 Future<void> load()async{try{final m=await api('transport');if(mounted)setState(()=>data=Map<dynamic,dynamic>.from(m as Map));}catch(e){if(mounted)setState(()=>error=e.toString());}}
 Future<void> setValue(String k,int v)async{try{await api('transportSet',{'key':k,'value':v});await load();}catch(e){if(mounted)fail(context,e);}}
 Widget slider(String k,String label,int min,int max){final v=(data![k] as num).toDouble().clamp(min.toDouble(),max.toDouble()).toDouble();return Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text('$label  ${k=="speed"?(v/100).toStringAsFixed(2):v.round()}'),Slider(value:v,min:min.toDouble(),max:max.toDouble(),activeColor:widget.design.color,onChanged:(n)=>setState(()=>data![k]=n.round()),onChangeEnd:(n)=>setValue(k,n.round()))]);}
 @override Widget build(BuildContext context)=>Scaffold(body:SafeArea(child:Column(children:[heading(context,'Воспроизведение'),Expanded(child:data==null?Center(child:error==null?const CircularProgressIndicator():Text(error!)):ListView(padding:const EdgeInsets.all(20),children:[slider('volume','Громкость',0,100),slider('speed','Скорость',50,200),const SizedBox(height:20),const Text('Таймер сна',style:TextStyle(fontSize:20,fontWeight:FontWeight.w700)),Text('Осталось ${(data!['sleep'] as num).toInt()~/60000} мин'),Wrap(spacing:8,children:[for(final n in [0,15,30,45,60,90])ActionChip(label:Text(n==0?'Выкл.':'$n мин'),onPressed:()=>setValue('sleep',n))]),const SizedBox(height:20),Text(data!['format']?.toString()??'')]))])));
}
class LyricsView extends StatefulWidget{
 final Audio audio;final MuseDesign design;const LyricsView({super.key,required this.audio,required this.design});
 @override State<LyricsView> createState()=>_LyricsViewState();
}
class _LyricsViewState extends State<LyricsView>{
 String? raw;String id='';bool busy=true;int serial=0;
 @override void initState(){super.initState();widget.audio.activeTrack.addListener(changed);changed();}
 @override void dispose(){widget.audio.activeTrack.removeListener(changed);super.dispose();}
 void changed(){id=widget.audio.activeTrack.value;load(false);}
 Future<void> load(bool online)async{final token=++serial;setState(()=>busy=true);try{final r=await api(online?'lyricsOnline':'lyrics',{'id':id});if(mounted&&token==serial)setState((){raw=r as String?;busy=false;});}catch(e){if(mounted&&token==serial){setState(()=>busy=false);fail(context,e);}}}
 @override Widget build(BuildContext context){
 final parsed=<({int ms,String text})>[];final regex=RegExp(r'\[(\d+):(\d+)(?:[.:](\d+))?\]');
 for(final line in (raw??'').split('\n')){for(final m in regex.allMatches(line)){final frac=(m.group(3)??'0').padRight(3,'0');parsed.add((ms:int.parse(m.group(1)!)*60000+int.parse(m.group(2)!)*1000+int.parse(frac.substring(0,3)),text:line.replaceAll(regex,'').trim()));}}
 parsed.sort((a,b)=>a.ms.compareTo(b.ms));
 Widget body;
 if(busy){body=const Center(child:CircularProgressIndicator());}else if(parsed.isEmpty){body=SingleChildScrollView(padding:const EdgeInsets.all(24),child:Text(raw?.isNotEmpty==true?raw!:'Текст не найден',style:const TextStyle(fontSize:23,height:1.55)));}else{body=ValueListenableBuilder(valueListenable:widget.audio.position,builder:(c,p,_){int active=parsed.lastIndexWhere((l)=>l.ms<=p);return ListView.builder(itemCount:parsed.length,padding:const EdgeInsets.all(20),itemBuilder:(c,i)=>GestureDetector(onTap:()=>widget.audio.command('seek',{'ms':parsed[i].ms}),child:Padding(padding:const EdgeInsets.symmetric(vertical:10),child:Text(parsed[i].text,style:TextStyle(fontSize:23,height:1.3,fontWeight:i==active?FontWeight.w800:FontWeight.w500,color:i==active?widget.design.color:dim)))));});}
 return Scaffold(body:SafeArea(child:Column(children:[heading(context,'Текст песни'),ListTile(title:Text(widget.audio.playback.value['title']?.toString()??''),trailing:TextButton(onPressed:busy?null:()=>load(true),child:const Text('Найти текст'))),Expanded(child:body),MuseIcon(Icons.play_circle_outline,tap:()=>widget.audio.command('toggle'),label:'Играть / пауза')])));
 }
}
class SmartWave extends StatefulWidget{
 final Audio audio;final MuseDesign design;final VoidCallback open;
 const SmartWave({super.key,required this.audio,required this.design,required this.open});
 @override State<SmartWave> createState()=>_SmartWaveState();
}
class _SmartWaveState extends State<SmartWave>{
 String source='Вся коллекция',mood='',tempo='';int order=0;bool busy=false,analyzing=false;int analyzed=0;String status='';
 Future<void> start()async{setState(()=>busy=true);try{final m=await api('waveSelect',{'source':source,'mood':mood,'tempo':tempo,'order':order}) as Map;final tracks=(m['tracks'] as List).map((e)=>Track(e as Map)).toList();if(!mounted)return;setState((){analyzed=(m['analyzed'] as num).toInt();status='${tracks.length} треков в подборке';});if(tracks.isNotEmpty){await widget.audio.play(tracks,0);if(mounted)widget.open();}}catch(e){if(mounted)fail(context,e);}finally{if(mounted)setState(()=>busy=false);}}
 Future<void> analyze()async{setState(()=>analyzing=true);try{while(mounted&&analyzing){final n=(await api('waveAnalyze') as num).toInt();if(!mounted)break;setState(()=>analyzed+=n);if(n==0)break;}}catch(e){if(mounted)fail(context,e);}finally{if(mounted)setState(()=>analyzing=false);}}
 Widget choices(String title,List<String> items,String current,ValueChanged<String> set)=>Padding(padding:const EdgeInsets.only(bottom:18),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text(title,style:const TextStyle(fontWeight:FontWeight.w700,fontSize:16)),const SizedBox(height:8),Wrap(spacing:7,runSpacing:4,children:[for(final v in items)ChoiceChip(label:Text(v.isEmpty?'Любой':v),selected:v==current,onSelected:(_)=>set(v))])]));
 @override Widget build(BuildContext context)=>ListView(padding:const EdgeInsets.all(20),children:[Container(padding:const EdgeInsets.all(22),decoration:BoxDecoration(gradient:LinearGradient(colors:[widget.design.color.withValues(alpha:.28),surface],begin:Alignment.topLeft,end:Alignment.bottomRight),borderRadius:BorderRadius.circular(20)),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[const Icon(Icons.waves,size:48),const Text('Моя волна',style:TextStyle(fontSize:32,fontWeight:FontWeight.w800)),const SizedBox(height:12),MuseAction(busy?'Подбор…':'Слушать',(){if(!busy)start();},widget.design.color),Text(status)])),const SizedBox(height:22),choices('Коллекция',['Вся коллекция','Избранное','Любимые артисты','Забытая музыка','Недавно слушал'],source,(v)=>setState(()=>source=v)),choices('Настроение',['','Энергичная','Спокойная'],mood,(v)=>setState(()=>mood=v)),choices('Темп',['','Медленный темп','Средний темп','Быстрый темп'],tempo,(v)=>setState(()=>tempo=v)),choices('Порядок',['Случайно','Давно не слушал','Частые','Чередовать артистов'],['Случайно','Давно не слушал','Частые','Чередовать артистов'][order],(v)=>setState(()=>order=['Случайно','Давно не слушал','Частые','Чередовать артистов'].indexOf(v))),Text('Анализ: $analyzed треков (настроение и темп требуют анализа)'),TextButton(onPressed:analyzing?()=>setState(()=>analyzing=false):analyze,child:Text(analyzing?'Остановить после текущей группы':'Анализировать коллекцию'))]);
}
