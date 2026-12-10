import 'package:flutter/material.dart';
import 'package:flutter/physics.dart';

/// One transition controller per player route. Artwork is never a separate flight.
class MusePlayerRoute extends PageRouteBuilder<void> {
  MusePlayerRoute({required WidgetBuilder builder,required Duration duration}): super(
    pageBuilder:(context,a,b)=>builder(context),
    transitionDuration:duration, reverseTransitionDuration:duration,
    transitionsBuilder:(context,a,b,child)=>SlideTransition(
      position:Tween<Offset>(begin:const Offset(0,1),end:Offset.zero).animate(a),
      child:child),
  );
  bool dragging=false;
  bool get motionEnabled=>transitionDuration!=Duration.zero;
  void beginDrag(){if(!motionEnabled||!isCurrent)return;controller?.stop();dragging=true;}
  void dragBy(double delta,double height){final c=controller;if(!dragging||c==null)return;c.value=(c.value-delta/height).clamp(0.0,1.0).toDouble();}
  void finish(BuildContext context,double velocity,double height){final c=controller;if(!dragging||c==null)return;dragging=false;
    if(c.value<.65||velocity>650){Navigator.of(context).pop();return;}
    restore(velocity,height);
  }
  void cancel(){if(!dragging)return;dragging=false;restore(0,1);}
  void restore(double velocity,double height){final c=controller;if(c==null)return;
    c.animateWith(SpringSimulation(const SpringDescription(mass:1,stiffness:300,damping:34),c.value,1,-velocity/height));
  }
}

class MuseDetailRoute extends PageRouteBuilder<void>{
 MuseDetailRoute({required WidgetBuilder builder,required Duration duration}):super(
 pageBuilder:(c,a,b)=>builder(c),transitionDuration:duration,reverseTransitionDuration:duration,
 transitionsBuilder:(c,a,b,child)=>SlideTransition(position:Tween<Offset>(begin:const Offset(1,0),end:Offset.zero).animate(CurvedAnimation(parent:a,curve:Curves.easeOutCubic,reverseCurve:Curves.easeInCubic)),child:child));
}
