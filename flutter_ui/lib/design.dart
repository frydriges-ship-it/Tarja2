import 'package:flutter/material.dart';
const bg=Color(0xff111113), surface=Color(0xff1d1d20), line=Color(0xff323236), text=Color(0xfff3f0e9), dim=Color(0xffa4a2a3);
class MuseDesign extends ChangeNotifier {
  int accent=0,layout=0, density=1, motion=1, icon=0, coverSize=92, coverRadius=8, controls=0, titleSize=28, backdrop=1, grid=2, blockOrder=123, blockGap=16, buttonSize=68, miniArt=1, miniHeight=60, selectedStyle=1;
  static const accents=[Color(0xffff8451),Color(0xffb5c8ef),Color(0xffd0adf0),Color(0xffb8d7b4),Color(0xffe6d3a8)];
  static List<int> decodeOrder(int code){final values=code.toString().padLeft(4,'0').split('').map(int.tryParse).toList();if(values.length!=4||values.toSet().length!=4||values.any((v)=>v==null||v<0||v>3))return [0,1,2,3];return values.cast<int>();}
  static int encodeOrder(List<int> order)=>int.parse(order.join());
  List<int> get blocks=>decodeOrder(blockOrder);
  Color get color=>accents[accent.clamp(0,accents.length-1).toInt()];
  Duration get duration=>Duration(milliseconds:motion==0?0:motion==2?420:280);
  void apply(Map<dynamic,dynamic> m){accent=(m['accent'] as int?)??0;layout=(m['layout'] as int?)??0;density=(m['density'] as int?)??1;motion=(m['motion'] as int?)??1;icon=((m['icon'] as int?)??0).clamp(0,15).toInt();coverSize=((m['coverSize'] as int?)??92).clamp(55,100).toInt();coverRadius=((m['coverRadius'] as int?)??8).clamp(0,32).toInt();controls=((m['controls'] as int?)??0).clamp(0,2).toInt();titleSize=((m['titleSize'] as int?)??28).clamp(20,36).toInt();backdrop=((m['backdrop'] as int?)??1).clamp(0,1).toInt();grid=((m['grid'] as int?)??2).clamp(1,3).toInt();layout=layout.clamp(0,3).toInt();blockOrder=encodeOrder(decodeOrder((m['blockOrder'] as int?)??123));blockGap=((m['blockGap'] as int?)??16).clamp(4,32).toInt();buttonSize=((m['buttonSize'] as int?)??68).clamp(48,80).toInt();miniArt=((m['miniArt'] as int?)??1).clamp(0,1).toInt();miniHeight=((m['miniHeight'] as int?)??60).clamp(48,72).toInt();selectedStyle=((m['selectedStyle'] as int?)??1).clamp(0,2).toInt();notifyListeners();}
  void set(String key,int v){switch(key){case 'accent':accent=v;break;case 'layout':layout=v.clamp(0,3).toInt();break;case 'blockOrder':blockOrder=encodeOrder(decodeOrder(v));break;case 'blockGap':blockGap=v.clamp(4,32).toInt();break;case 'buttonSize':buttonSize=v.clamp(48,80).toInt();break;case 'miniArt':miniArt=v.clamp(0,1).toInt();break;case 'miniHeight':miniHeight=v.clamp(48,72).toInt();break;case 'selectedStyle':selectedStyle=v.clamp(0,2).toInt();break;case 'density':density=v;break;case 'motion':motion=v;break;case 'coverSize':coverSize=v.clamp(55,100).toInt();break;case 'coverRadius':coverRadius=v.clamp(0,32).toInt();break;case 'controls':controls=v.clamp(0,2).toInt();break;case 'titleSize':titleSize=v.clamp(20,36).toInt();break;case 'backdrop':backdrop=v.clamp(0,1).toInt();break;case 'grid':grid=v.clamp(1,3).toInt();break;case 'icon':icon=v.clamp(0,15).toInt();break;}notifyListeners();}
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
