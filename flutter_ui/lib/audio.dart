import 'dart:async';
import 'dart:typed_data';
import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

class Track {
  final String id, title, artist, album, folder;
  final int duration, addedAt;
  Track(Map<dynamic,dynamic> m): id=m['id'].toString(),title=m['title'] as String,artist=m['artist'] as String,album=m['album'] as String,folder=m['folder'] as String,duration=(m['duration'] as num).toInt(),addedAt=(m['addedAt'] as num?)?.toInt()??0;
}
class Audio extends ChangeNotifier {
  static const channel=MethodChannel('tarja.muse/audio');
  final playback=ValueNotifier<Map<dynamic,dynamic>>({});
  final position=ValueNotifier<int>(0);
  final activeTrack=ValueNotifier<String>('');
  final favorites=ValueNotifier<Set<String>>(<String>{});
  Future<void> loadFavorites() async{try{final list=await channel.invokeListMethod<String>('favorites');if(!_disposed&&list!=null)favorites.value=list.toSet();}catch(_){}}
  Future<void> favorite(String id) async{if(id.isEmpty)return;final selected=!favorites.value.contains(id);try{await channel.invokeMethod('favoriteSet',{'id':id,'enabled':selected});await loadFavorites();}catch(e){if(!_disposed){error=e.toString();notifyListeners();}}}
  List<Track> tracks=[];
  bool loading=false, allowed=false;
  String? error;
  Timer? _timer;
  bool _polling=false;
  bool _disposed=false;
  void start(){_timer=Timer.periodic(const Duration(milliseconds: 350),(_)=>poll());poll();scan();loadFavorites();}
  Future<void> poll() async {
    if(_polling||_disposed)return;_polling=true;
    try{final state=await channel.invokeMapMethod<dynamic,dynamic>('state');if(state!=null&&!_disposed){final metadata=Map<dynamic,dynamic>.of(state);final at=(metadata.remove('position') as num?)?.toInt()??0;final id=metadata['id']?.toString()??'';if(activeTrack.value!=id){position.value=at;activeTrack.value=id;}else if(position.value!=at){position.value=at;}if(!mapEquals(playback.value,metadata))playback.value=metadata;}}catch(_){}finally{_polling=false;}
  }
  Future<void> scan() async{
    if(loading)return;loading=true;error=null;notifyListeners();
    try{allowed=await channel.invokeMethod<bool>('permission')??false;if(allowed){final data=await channel.invokeListMethod<dynamic>('library')??[];tracks=data.map((e)=>Track(e as Map)).toList();_art.clear();}}
    catch(e){error=e.toString();}finally{loading=false;if(!_disposed)notifyListeners();}
  }
  Future<void> command(String name,[Map<String,dynamic>? args]) async{
    try{await channel.invokeMethod(name,args);await poll();}catch(e){error=e.toString();if(!_disposed)notifyListeners();}
  }
  Future<void> play(List<Track> queue,int index)=>command('play',{'ids':queue.map((t)=>t.id).toList(),'index':index});
  final _art=<String,Future<Uint8List?>>{};
  Future<Uint8List?> art(String id,{int pixels=768}){
    if(id.isEmpty)return Future.value(null);
    final key='$id:$pixels';
    final old=_art.remove(key);
    final next=old??channel.invokeMethod<Uint8List>('art',{'id':id,'pixels':pixels}).catchError((Object e)=>null);
    _art[key]=next;
    if(_art.length>80)_art.remove(_art.keys.first);
    return next;
  }
  @override void dispose(){_disposed=true;_timer?.cancel();playback.dispose();position.dispose();activeTrack.dispose();favorites.dispose();super.dispose();}
}
