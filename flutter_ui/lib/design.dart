import 'package:flutter/material.dart';
const bg=Color(0xff111113), surface=Color(0xff1d1d20), line=Color(0xff323236), text=Color(0xfff3f0e9), dim=Color(0xffa4a2a3);
class MuseDesign extends ChangeNotifier {
  int accent=0,layout=0, density=1, motion=1, icon=0;
  static const accents=[Color(0xffff8451),Color(0xffb5c8ef),Color(0xffd0adf0),Color(0xffb8d7b4),Color(0xffe6d3a8)];
  Color get color=>accents[accent.clamp(0,accents.length-1).toInt()];
  Duration get duration=>Duration(milliseconds:motion==0?0:motion==2?420:280);
  void apply(Map<dynamic,dynamic> m){accent=(m['accent'] as int?)??0;layout=(m['layout'] as int?)??0;density=(m['density'] as int?)??1;motion=(m['motion'] as int?)??1;icon=((m['icon'] as int?)??0).clamp(0,15).toInt();notifyListeners();}
  void set(String key,int v){switch(key){case 'accent':accent=v;break;case 'layout':layout=v;break;case 'density':density=v;break;case 'motion':motion=v;break;case 'icon':icon=v.clamp(0,15).toInt();break;}notifyListeners();}
}
class MuseIcon extends StatelessWidget{
 final IconData icon; final VoidCallback? tap;final Color color;final double size;final String label;
 const MuseIcon(this.icon,{super.key,this.tap,this.color=text,this.size=25,this.label=''});
 @override Widget build(BuildContext context)=>Semantics(button:true,label:label,child:GestureDetector(behavior:HitTestBehavior.opaque,onTap:tap,child:SizedBox(width:48,height:48,child:Center(child:Icon(icon,color:color,size:size)))));
}
class MuseAction extends StatelessWidget{
 final String label;final VoidCallback tap;final Color accent;final IconData icon;
 const MuseAction(this.label,this.tap,this.accent,{super.key,this.icon=Icons.play_arrow_rounded});
 @override Widget build(BuildContext context)=>GestureDetector(onTap:tap,child:Container(padding:const EdgeInsets.symmetric(horizontal:18,vertical:13),decoration:BoxDecoration(color:accent,borderRadius:BorderRadius.circular(4)),child:Row(mainAxisSize:MainAxisSize.min,children:[Icon(icon,color:bg,size:21),const SizedBox(width:8),Text(label,style:const TextStyle(color:bg,fontWeight:FontWeight.w800))])));
}
String timeOf(int ms){final s=ms~/1000;return '${s~/60}:${(s%60).toString().padLeft(2,'0')}';}
