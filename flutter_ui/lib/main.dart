import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'design.dart';
import 'home.dart';
void main(){WidgetsFlutterBinding.ensureInitialized();SystemChrome.setSystemUIOverlayStyle(const SystemUiOverlayStyle(statusBarColor:Colors.transparent,statusBarIconBrightness:Brightness.light,systemNavigationBarColor:Colors.transparent,systemNavigationBarIconBrightness:Brightness.light));runApp(const MuseApp());}
class MuseApp extends StatelessWidget{
 const MuseApp({super.key});
 @override Widget build(BuildContext context)=>MaterialApp(debugShowCheckedModeBanner:false,title:'TARJA MUSE',theme:ThemeData(useMaterial3:false,brightness:Brightness.dark,scaffoldBackgroundColor:bg,splashFactory:NoSplash.splashFactory,colorScheme:ColorScheme.fromSeed(seedColor:MuseDesign.accents.first,brightness:Brightness.dark,surface:bg)),home:const Home());
}
