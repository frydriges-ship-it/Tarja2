import 'package:flutter/material.dart';
import 'audio.dart';
import 'design.dart';

class SoundPage extends StatefulWidget {
 final MuseDesign design;
 const SoundPage({super.key,required this.design});
 @override State<SoundPage> createState()=>_SoundPageState();
}
class _SoundPageState extends State<SoundPage>{
 Map<dynamic,dynamic>? data;
 String? error;
 @override void initState(){super.initState();load();}
 Future<void> load() async {try{final m=await Audio.channel.invokeMapMethod<dynamic,dynamic>('sound');if(mounted)setState(()=>data=m);}catch(e){if(mounted)setState(()=>error=e.toString());}}
 Future<void> setValue(String key,int v,[int? band]) async{try{await Audio.channel.invokeMethod('soundSet',{'key':key,'value':v,if(band!=null)'band':band});}catch(e){if(mounted)setState(()=>error=e.toString());}}
 List<int> values(String key)=>List<int>.from(data![key] as Iterable);
 void update(String key,int v,{int? band,bool toggle=false}){setState((){if(band!=null){final list=values(key);list[band]=v;data![key]=list;}else{data![key]=toggle?v!=0:v;}});}
 Widget toggle(String label,String key)=>SwitchListTile(contentPadding:EdgeInsets.zero,title:Text(label),value:data![key]==true,activeThumbColor:widget.design.color,onChanged:(v){update(key,v?1:0,toggle:true);setValue(key,v?1:0);});
 Widget slider(String label,String key,int low,int high,{int? band,double scale=1,String suffix=''}){final value=band==null?(data![key] as num).toInt():values(key)[band];return Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Row(children:[Expanded(child:Text(label,style:const TextStyle(color:dim))),Text('${(value/scale).toStringAsFixed(scale==1?0:1)}$suffix',style:const TextStyle(fontWeight:FontWeight.w600))]),Slider(value:value.clamp(low,high).toDouble(),min:low.toDouble(),max:high.toDouble(),activeColor:widget.design.color,onChanged:(v)=>update(key,v.round(),band:band),onChangeEnd:(v)=>setValue(key,v.round(),band))]);}
 Widget section(String name)=>Padding(padding:const EdgeInsets.only(top:22,bottom:12),child:Text(name,style:TextStyle(color:widget.design.color,fontSize:12,fontWeight:FontWeight.w800,letterSpacing:2)));
 @override Widget build(BuildContext context)=>Scaffold(body:SafeArea(child:Column(children:[Row(children:[MuseIcon(Icons.arrow_back,tap:()=>Navigator.pop(context),label:'Назад'),const Expanded(child:Text('Звуковая студия',style:TextStyle(fontSize:25,fontWeight:FontWeight.w700)))]),Expanded(child:data==null?Center(child:error==null?const CircularProgressIndicator():Text(error!)):ListView(padding:const EdgeInsets.fromLTRB(20,0,20,28),children:[
 if(error!=null)Text(error!,style:TextStyle(color:widget.design.color)),
 section('ДВИЖОК'),Text(data!['engine']?.toString()??'BASS',style:const TextStyle(fontSize:16)),const Text('Эквалайзер и DSP действуют при активном BASS.',style:TextStyle(color:dim,fontSize:12)),
 section('ПАРАМЕТРИЧЕСКИЙ EQ'),toggle('Обработка включена','enabled'),
 for(int i=0;i<10;i++)...[
 Padding(padding:const EdgeInsets.only(top:8),child:Text('ПОЛОСА ${i+1}  /  ${values('hz')[i]} Гц',style:const TextStyle(fontSize:12,fontWeight:FontWeight.w700))),
 slider('Усиление','gain',-150,150,band:i,scale:10,suffix:' дБ'),
 ExpansionTile(tilePadding:EdgeInsets.zero,childrenPadding:EdgeInsets.zero,title:const Text('Частота и ширина',style:TextStyle(color:dim,fontSize:12)),children:[slider('Частота','hz',20,20000,band:i,suffix:' Гц'),slider('Ширина','width',1,36,band:i,scale:10)]),
 const Divider(color:line,height:1)],
 section('DSP'),slider('Предусиление','preamp',-240,120,scale:10,suffix:' дБ'),toggle('Автоматический запас','headroom'),toggle('Лимитер','limiter'),toggle('ReplayGain','replayGain'),slider('Баланс','balance',-100,100),
 section('ПЕРЕХОДЫ ТРЕКОВ'),Wrap(spacing:8,children:List.generate(3,(i)=>ChoiceChip(label:Text(['Обычный','Без пауз','Crossfade'][i]),selected:data!['transition']==i,onSelected:(_){update('transition',i);setValue('transition',i);}))),slider('Crossfade','crossfade',1,10,suffix:' с')
 ]))])));
}
