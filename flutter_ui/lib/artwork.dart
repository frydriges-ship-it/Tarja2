import 'dart:typed_data';
import 'package:flutter/material.dart';
import 'audio.dart';
import 'design.dart';
class Artwork extends StatefulWidget{
 final Audio audio; final String id; final double radius; final int pixels;
 const Artwork({super.key,required this.audio,required this.id,this.radius=3,this.pixels=768});
 @override State<Artwork> createState()=>_ArtworkState();
}
class _ArtworkState extends State<Artwork>{
 Future<Uint8List?>? future;
 void load(){future=widget.audio.art(widget.id,pixels:widget.pixels);}
 @override void initState(){super.initState();load();}
 @override void didUpdateWidget(Artwork old){super.didUpdateWidget(old);if(old.id!=widget.id||old.pixels!=widget.pixels)load();}
 @override Widget build(BuildContext context)=>ClipRRect(borderRadius:BorderRadius.circular(widget.radius),child:FutureBuilder<Uint8List?>(key:ValueKey(widget.id),future:future,builder:(c,s)=>s.data!=null?Image.memory(s.data!,fit:BoxFit.cover,gaplessPlayback:false,filterQuality:FilterQuality.medium,cacheWidth:widget.pixels):const ColoredBox(color:surface,child:Center(child:Icon(Icons.album_outlined,color:dim,size:30)))));
}
