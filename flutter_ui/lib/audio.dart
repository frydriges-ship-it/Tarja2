import 'dart:async';
import 'dart:typed_data';
import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

class Track {
  final String id, title, artist, album, folder;
  final int duration;
  Track(Map<dynamic,dynamic> m): id=m['id'].toString(),title=m['title'] as String,artist=m['artist'] as String,album=m['album'] as String,folder=m['folder'] as String,duration=(m['duration'] as num).toInt();
}
class Audio extends ChangeNotifier {
  static const channel=MethodChannel('tarja.muse/audio');
  final playback=ValueNotifier<Map<dynamic,dynamic>>({});
  List<Track> tracks=[];
  bool loading=false, allowed=false;
  String? error;
  Timer? _timer;
  bool _polling=false;
  bool _disposed=false;
  void start(){_timer=Timer.periodic(const Duration(milliseconds: 350),(_)=>poll());poll();scan();}
  Future<void> poll() async {
    if(_polling||_disposed)return;_polling=true;
    try{final state=await channel.invokeMapMethod<dynamic,dynamic>('state');if(state!=null&&!_disposed&&!mapEquals(playback.value,state))playback.value=state;}catch(_){}finally{_polling=false;}
  }
  Future<void> scan() async{
    if(loading)return;loading=true;error=null;notifyListeners();
    try{allowed=await channel.invokeMethod<bool>('permission')??false;if(allowed){final data=await channel.invokeListMethod<dynamic>('library')??[];tracks=data.map((e)=>Track(e as Map)).toList();}}
    catch(e){error=e.toString();}finally{loading=false;if(!_disposed)notifyListeners();}
  }
  Future<void> command(String name,[Map<String,dynamic>? args]) async{
    try{await channel.invokeMethod(name,args);await poll();}catch(e){error=e.toString();if(!_disposed)notifyListeners();}
  }
  Future<void> play(List<Track> queue,int index)=>command('play',{'ids':queue.map((t)=>t.id).toList(),'index':index});
  Future<Uint8List?> art(String id)=>channel.invokeMethod<Uint8List>('art',{'id':id});
  @override void dispose(){_disposed=true;_timer?.cancel();playback.dispose();super.dispose();}
}
