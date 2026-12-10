import 'package:flutter_test/flutter_test.dart';
import 'package:tarja_muse/design.dart';
import 'package:tarja_muse/audio.dart';
void main(){
 test('custom block order is reversible and rejects invalid permutations',(){expect(MuseDesign.decodeOrder(3201),[3,2,0,1]);expect(MuseDesign.decodeOrder(1111),[0,1,2,3]);expect(MuseDesign.encodeOrder([0,2,3,1]),231);});
 test('design restores and clamps persisted values',(){final d=MuseDesign();d.apply({'layout':8,'coverSize':200,'coverRadius':-10,'titleSize':3,'grid':99,'icon':25});expect(d.layout,3);expect(d.coverSize,100);expect(d.coverRadius,0);expect(d.titleSize,20);expect(d.grid,3);expect(d.icon,15);d.dispose();});
 test('design settings change independently',(){final d=MuseDesign();d.set('coverSize',65);d.set('controls',2);d.set('motion',0);expect(d.coverSize,65);expect(d.controls,2);expect(d.duration,Duration.zero);expect(d.layout,0);d.dispose();});
 test('track metadata preserves stable ID',(){final t=Track({'id':'123','title':'Song','artist':'Artist','album':'Album','folder':'Music/Album','duration':120000,'addedAt':23});expect(t.id,'123');expect(t.duration,120000);expect(t.folder,'Music/Album');expect(t.addedAt,23);});
}
