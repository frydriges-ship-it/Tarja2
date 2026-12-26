package com.tarjamp.music;
import android.content.Context;import android.graphics.*;import android.view.*;import android.widget.ImageView;
final class CoverCarousel extends ImageView {
 static final class Item {final long id;final Bitmap bitmap;Item(long id,Bitmap b){this.id=id;bitmap=b;}}
 interface Navigation {Item adjacent(int dir);boolean commit(long from,long to,int dir);void tap();void vertical(int dir);}
 Runnable onLanded;View reflectionLayer;boolean fullBleed=false;int fadeColor=0xff06101b;Shader fade;final Paint fadePaint=new Paint(3);float cachedFadeStart=Float.NaN,cachedFadeEdge=Float.NaN;LinearGradient cachedBottomFade;final Paint mirrorPaint=new Paint(3);final PorterDuffXfermode mirrorMode=new PorterDuffXfermode(PorterDuff.Mode.DST_IN);LinearGradient mirrorFade;float mirrorStart=-1,mirrorEnd=-1;int mirrorOpacity=55,mirrorDepth=22,mirrorDiffusion=70,mirrorBlur=0;boolean externalReflection=false;int mirrorOffset=0,pauseEffect=0;float bottomFade=0;
 Navigation navigation;int gestureStyle=2;float strength=.65f,depth=.5f;final Matrix transform=new Matrix();final float[] mesh=new float[9*9*2];float corner=0,opacity=1,tileFraction=.92f,spacing=12;boolean animationEnabled=true,shadow=true;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);private final Path clip=new Path();private Bitmap current,next;private long currentId=-2,expected=-2;private Item target,pendingItem;private int pendingDirection,pendingStyle,pendingDuration;private int direction=1,style=2,gesture=0;private float fraction=0,startX,startY;private float pauseAmount=0;private ColorMatrixColorFilter pauseFilter;private NativeMotion.Handle animator;private boolean settling=false,drag=false,ignoreSequence=false,fingerSettling=false;private final GestureIntent gestureIntent=new GestureIntent();private VelocityTracker velocity;private final int slop;
 CoverCarousel(Context c){super(c);slop=ViewConfiguration.get(c).getScaledTouchSlop();setLayerType(View.LAYER_TYPE_NONE,null);setClickable(true);}
 void expect(long id){expected=id;if(pendingItem!=null&&pendingItem.id!=id)pendingItem=null;if(currentId!=id&&drag&&(target==null||target.id!=id)){stopAnimation();clearMotion();invalidate();}}
 void present(long id,Bitmap b,int dir,int mode,int duration){expected=id;if(b==null)return;if(drag&&id==currentId){pendingItem=new Item(id,b);pendingDirection=dir;pendingStyle=mode;pendingDuration=duration;return;}if(settling&&target!=null){
    if(target.id==id){next=b;target=new Item(id,b);pendingItem=null;}
    else{pendingItem=new Item(id,b);pendingDirection=dir;pendingStyle=mode;pendingDuration=duration;}
    invalidate();return;
 }if(id==currentId){current=b;pendingItem=null;invalidate();if(onLanded!=null)onLanded.run();return;}pendingItem=null;stopAnimation();clearMotion();if(current==null||mode==0||!isAttachedToWindow()){current=b;currentId=id;invalidate();if(onLanded!=null)onLanded.run();return;}next=b;target=new Item(id,b);direction=dir>=0?1:-1;style=mode;settling=true;animateTo(1,Math.max(240,Math.min(1400,duration)),()->{current=next==null?b:next;currentId=id;clearMotion();invalidate();if(onLanded!=null)onLanded.run();Item pending=pendingItem;pendingItem=null;if(pending!=null&&pending.id==expected)present(pending.id,pending.bitmap,pendingDirection,pendingStyle,pendingDuration);});}
 private void stopAnimation(){if(animator!=null){animator.cancel();animator=null;}}
 private void clearMotion(){next=null;target=null;fraction=0;settling=false;fingerSettling=false;drag=false;gesture=0;}
 boolean stableForMorph(){return current!=null&&!drag&&!settling&&fraction==0;}
 Bitmap currentBitmap(){return current;} float artSide(){return side();} void artworkBounds(RectF out){float side=side(),cx=getWidth()/2f,cy=fullBleed?side/2f:getHeight()/2f;if(current==null||current.isRecycled()){out.set(cx-side/2,cy-side/2,cx+side/2,cy+side/2);return;}float k=ArtworkGeometry.fitScale(current.getWidth(),current.getHeight(),fullBleed?getWidth()*tileFraction:side,fullBleed?mirrorEdge()*tileFraction:side),w=current.getWidth()*k,h=current.getHeight()*k;out.set(cx-w/2,fullBleed?0:cy-h/2,cx+w/2,fullBleed?h:cy+h/2);} private float side(){return Math.max(1,ArtworkGeometry.imageHeight(getWidth(),getHeight(),1f)*tileFraction);} void setPauseAmount(float amount){pauseAmount=Math.max(0,Math.min(1,amount));if(pauseAmount<=.001f||pauseEffect==1){pauseFilter=null;return;}float p=pauseAmount,s=pauseEffect==2?1-p:pauseEffect==0?1-.55f*p:1f,k=pauseEffect==3?1-.42f*p:1-.08f*p,lift=pauseEffect==0?25*p:0;float warm=pauseEffect==4?22*p:pauseEffect==5?-16*p:0;ColorMatrix m=new ColorMatrix();m.setSaturation(s);m.postConcat(new ColorMatrix(new float[]{k,0,0,0,lift+warm,0,k,0,0,lift,0,0,k,0,lift-warm,0,0,0,1,0}));pauseFilter=new ColorMatrixColorFilter(m);}
 private float travel(){return Math.max(1,Math.min(side()*.72f,getWidth()*.72f));}
 @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);if(w>0&&h>0)fade=new LinearGradient(0,h*.57f,0,h,new int[]{0xffffffff,0xc0ffffff,0x00ffffff},new float[]{0,.52f,1},Shader.TileMode.CLAMP);}
 @Override public void invalidate(){super.invalidate();if(reflectionLayer!=null)reflectionLayer.invalidate();if(externalReflection&&getParent() instanceof View&&((View)getParent()).getParent() instanceof View)((View)((View)getParent()).getParent()).invalidate();}
 private final ReflectionEngine.Source mirroredScene=this::renderArtwork;
 void drawReflection(Canvas c,float bottom){
    if(!externalReflection||current==null||mirrorOpacity<=0||mirrorDepth<=0)return;
    float edge=fullBleed?mirrorEdge():(getHeight()+side())*.5f;
    float end=ArtworkGeometry.reflectionEnd(edge+mirrorOffset,fullBleed?mirrorEdge():side(),bottom,mirrorDepth);
    // Mirror the same clipped and transformed scene once, including both tiles during a swipe.
    if(end>edge+mirrorOffset){int saved=c.save();c.translate(0,mirrorOffset);reflectionEngine.draw(c,0,getWidth(),edge,end-mirrorOffset,mirrorOpacity,255,mirrorDiffusion,mirrorBlur,mirroredScene);c.restoreToCount(saved);}
 }
 @Override protected void onDraw(Canvas c){if(bottomFade<=0||fullBleed){renderArtwork(c);return;}int layer=c.saveLayer(0,0,getWidth(),getHeight(),null);renderArtwork(c);float edge=(getHeight()+side())*.5f;float start=edge-side()*bottomFade*.55f;if(cachedBottomFade==null||Math.abs(cachedFadeStart-start)>.5f||Math.abs(cachedFadeEdge-edge)>.5f){cachedFadeStart=start;cachedFadeEdge=edge;cachedBottomFade=new LinearGradient(0,start,0,Math.max(start+1,edge),Color.WHITE,0x00ffffff,Shader.TileMode.CLAMP);}fadePaint.setShader(cachedBottomFade);fadePaint.setXfermode(mirrorMode);c.drawRect(0,Math.max(0,start),getWidth(),getHeight(),fadePaint);fadePaint.setXfermode(null);fadePaint.setShader(null);c.restoreToCount(layer);}
 private void renderArtwork(Canvas c){
    int save=c.save();
    try{
        if(fullBleed)c.clipRect(0,0,getWidth(),mirrorEdge());
        renderLayers(c);
    }finally{c.restoreToCount(save);}
 }
 private float mirrorEdge(){return Math.min(getWidth(),getHeight());}
 private final Path window=new Path();
 private final float[] src=new float[8],dst=new float[8];
 private void renderLayers(Canvas c){
    fittedGlass(current,glassOld);
    float p=Math.max(0,Math.min(1,fraction)),q=1-p;
    if(next==null||p<=0){glassImage(c,current,glassOld,1,1);return;}
    fittedGlass(next,glassNew);
    if(p>=1){glassImage(c,next,glassNew,1,1);return;}
    float d=direction*getWidth(),arc=4*p*q,amount=Math.max(0,Math.min(1,strength));
    float sweep=d*(1+spacing/Math.max(1f,getWidth()));
    switch(style){
      case 2:
        layer(c,false,-sweep*p,0,1,0,1);
        layer(c,true,sweep*q,0,1,0,1);break;
      case 3:
        layer(c,false,0,0,1-.06f*p,0,1-smoothGlass((p-.64f)/.36f));
        layer(c,true,0,0,1+(.05f+.11f*amount)*q,0,p);break;
      case 4:
        face(c,false,p,-direction);face(c,true,q,direction);break;
      case 5:
        float width=(float)Math.abs(Math.cos(Math.PI*p));
        if(width>.001f){
            int save=c.save();
            c.scale(width,1-.06f*arc,getWidth()*.5f,mirrorEdge()*.5f);
            layer(c,p>=.5f,0,0,1,0,1);c.restoreToCount(save);
        }
        break;
      case 6:
        float angle=direction*(10+20*amount);
        layer(c,false,-sweep*p,-side()*.08f*arc,1-.14f*p,-angle*p,Math.min(1,q*4));
        layer(c,true,sweep*q,side()*.08f*arc,1-.14f*q,angle*q,Math.min(1,p*4));break;
      case 7:
        curved(c,false,-sweep*p,p);curved(c,true,sweep*q,q);break;
      case 8:glassMorph(c);break;
      case 9:
        layer(c,false,-d*.22f*p,0,1-.1f*p,0,q);
        layer(c,true,d*q,0,1,0,1);break;
      case 10:
        layer(c,false,0,0,1-.04f*p,0,1-smoothGlass((p-.8f)*5));
        int save=c.save();window.reset();
        float x=getWidth()*(direction>0?.68f:.32f),y=mirrorEdge()*.5f;
        window.addCircle(x,y,(float)Math.hypot(getWidth()*.68f,y)*p,Path.Direction.CW);
        c.clipPath(window);layer(c,true,0,0,1+.12f*q,0,1);c.restoreToCount(save);break;
      case 11:
        layer(c,true,d*.12f*q,0,1-.18f*q,0,Math.min(1,p*4));
        layer(c,false,-d*1.25f*p,side()*.14f*p,1,-direction*17*p,Math.min(1,q*4));break;
      default:
        layer(c,false,0,0,1,0,1-smoothGlass((p-.75f)*4));
        layer(c,true,0,0,1,0,p);
    }
 }
 private void layer(Canvas c,boolean incoming,float x,float y,float zoom,float roll,float alpha){
    int save=c.save();RectF box=incoming?glassNew:glassOld;
    c.translate(x,y);if(roll!=0)c.rotate(roll,box.centerX(),box.centerY());
    glassImage(c,incoming?next:current,box,zoom,alpha);
    c.restoreToCount(save);
 }
 // Map the two faces to one moving seam. A shared edge avoids camera singularities.
 private void face(Canvas c,boolean incoming,float t,int sign){
    if(t>=.9999f)return;
    float w=getWidth(),h=mirrorEdge(),inset=t*h*(.06f+.14f*depth);
    float left=sign<0?0:w*t,right=sign<0?w*(1-t):w;
    float a=sign<0?inset:0,b=sign<0?0:inset;
    src[0]=src[1]=src[3]=src[6]=0;src[2]=src[4]=w;src[5]=src[7]=h;
    dst[0]=dst[6]=left;dst[2]=dst[4]=right;
    dst[1]=a;dst[3]=b;dst[5]=h-b;dst[7]=h-a;
    if(!transform.setPolyToPoly(src,0,dst,0,4))return;
    int save=c.save();c.concat(transform);
    layer(c,incoming,0,0,1,0,1-.24f*t);c.restoreToCount(save);
 }
 private void curved(Canvas c,boolean incoming,float x,float t){
    RectF box=incoming?glassNew:glassOld;Bitmap art=incoming?next:current;
    if(art==null||art.isRecycled())return;
    int save=c.save();c.translate(x,0);
    clip.reset();clip.addRoundRect(box,corner,corner,Path.Direction.CW);c.clipPath(clip);
    int k=0;
    for(int j=0;j<=8;j++)for(int i=0;i<=8;i++){
        float u=i/8f,v=j/8f,wave=(float)Math.sin(u*Math.PI)*t*strength*box.width()*.14f;
        mesh[k++]=box.left+u*box.width()+(incoming?direction:-direction)*wave;
        mesh[k++]=box.top+v*box.height()+(v-.5f)*wave*depth;
    }
    paint.setColorFilter(pauseFilter);paint.setAlpha(Math.round(255*opacity));
    c.drawBitmapMesh(art,8,8,mesh,0,null,0,paint);
    paint.setAlpha(255);paint.setColorFilter(null);c.restoreToCount(save);
 }
 private final Paint glintPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
 private final RectF glassOld=new RectF(),glassNew=new RectF(),glassOuter=new RectF(),glassInner=new RectF();
 private final Path glassClip=new Path(),glassRing=new Path();private final Matrix glassMatrix=new Matrix();
 private final LinearGradient glassLight=new LinearGradient(0,0,1,1,new int[]{0x9cffffff,0x24ffffff,0x0cffffff,0x70b9e8ff,0x92ffffff},new float[]{0,.25f,.48f,.78f,1},Shader.TileMode.CLAMP);
 private final LinearGradient glassRim=new LinearGradient(0,0,1,1,new int[]{0xf4ffffff,0x3effffff,0x9fd2eeff,0xc0ffffff},null,Shader.TileMode.CLAMP);
 private static float smoothGlass(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
 private static float glassReveal(float f){return smoothGlass(f);}
 private void fittedGlass(Bitmap bitmap,RectF out){float size=side(),cx=getWidth()/2f,cy=fullBleed?size/2:getHeight()/2f;if(bitmap==null||bitmap.isRecycled()){out.set(cx-size/2,cy-size/2,cx+size/2,cy+size/2);return;}float k=ArtworkGeometry.fitScale(bitmap.getWidth(),bitmap.getHeight(),fullBleed?getWidth()*tileFraction:size,fullBleed?mirrorEdge()*tileFraction:size),w=bitmap.getWidth()*k,h=bitmap.getHeight()*k;out.set(cx-w/2,fullBleed?0:cy-h/2,cx+w/2,fullBleed?h:cy+h/2);}
 private float glassScale(RectF box,float scale){return fullBleed?scale:Math.min(scale,Math.min(getWidth()*1.12f/Math.max(1f,box.width()),getHeight()*1.12f/Math.max(1f,box.height())));} private void glassImage(Canvas c,Bitmap bitmap,RectF box,float scale,float alpha){if(bitmap==null||bitmap.isRecycled()||alpha<=0)return;int saved=c.save();glassClip.reset();scale=glassScale(box,scale);
 if(shadow&&!fullBleed){paint.setColor(0x35000000);paint.setAlpha(Math.round(53*alpha));c.drawRoundRect(box.left+2,box.top+4,box.right+2,box.bottom+4,corner,corner,paint);paint.setColor(Color.WHITE);}c.scale(scale,scale,box.centerX(),fullBleed?box.top:box.centerY());glassClip.addRoundRect(box,corner,corner,Path.Direction.CW);c.clipPath(glassClip);paint.setShader(null);paint.setColorFilter(pauseFilter);paint.setAlpha(Math.round(255*opacity*alpha));c.drawBitmap(bitmap,null,box,paint);paint.setAlpha(255);paint.setColorFilter(null);c.restoreToCount(saved);}
 // Liquid optical wipe: one moving boundary with a refracted image band.
 // Unlike two independent alpha animations, the seam always has exactly one
 // base image behind it. The same geometry is reused by the mirror renderer.
 private final Path opticalMask=new Path(),opticalBand=new Path(),opticalLine=new Path();
 private final Matrix opticalMatrix=new Matrix();
 private final LinearGradient opticalLight=new LinearGradient(0,0,1,0,
      new int[]{0x00141828,0x85101b30,0x32b4e8ff,0xdbeaf9ff,0x35fff2da,0x00141828},
      new float[]{0,.25f,.40f,.51f,.64f,1},Shader.TileMode.CLAMP);
 private float opticalX(float y,float height,float seam,float bend,float p){
    float u=Math.max(0,Math.min(1,y/Math.max(1,height)));
    return seam+(float)(Math.sin(u*Math.PI*2+p*2.7)*.64+Math.sin(u*Math.PI*4-p*2.1)*.19)*bend;
 }
 private void glassMorph(Canvas c){
    float p=Math.max(0,Math.min(1,fraction));if(p<=0){glassImage(c,current,glassOld,1,1);return;}if(p>=1){glassImage(c,next,glassNew,1,1);return;}
    float reveal=smoothGlass(p),w=getWidth(),h=fullBleed?mirrorEdge():getHeight(),arc=4*p*(1-p);
    float margin=w*.13f,travel=w+2*margin,sign=direction>0?1:-1;
    float seam=direction>0?w+margin-travel*reveal:-margin+travel*reveal;
    float bend=w*.085f*strength*arc,bandWidth=Math.max(2,w*(.028f+.034f*strength)*arc);
    float near=direction>0?w+margin:-margin;
    glassImage(c,current,glassOld,1-.026f*arc,1);
    opticalMask.reset();opticalMask.moveTo(near,0);
    for(int i=0;i<=36;i++){float y=h*i/36f;opticalMask.lineTo(opticalX(y,h,seam,bend,p),y);}
    opticalMask.lineTo(near,h);opticalMask.close();
    int saved=c.save();c.clipPath(opticalMask);
    // Keep the new image anchored; only its focus and tiny depth shift change.
    glassImage(c,next,glassNew,1+.055f*(1-reveal),1);
    c.restoreToCount(saved);
    opticalBand.reset();opticalLine.reset();
    for(int i=0;i<=36;i++){float y=h*i/36f,x=opticalX(y,h,seam,bend,p);if(i==0){opticalBand.moveTo(x-bandWidth,y);opticalLine.moveTo(x,y);}else{opticalBand.lineTo(x-bandWidth,y);opticalLine.lineTo(x,y);}}
    for(int i=36;i>=0;i--){float y=h*i/36f;opticalBand.lineTo(opticalX(y,h,seam,bend,p)+bandWidth,y);}opticalBand.close();
    // Warp the actual next artwork inside the incoming half of the lens.
    if(next!=null&&!next.isRecycled()&&arc>.02f){
        int lens=c.save();c.clipPath(opticalMask);c.clipPath(opticalBand);glassClip.reset();glassClip.addRoundRect(glassNew,corner,corner,Path.Direction.CW);c.clipPath(glassClip);
        int k=0;float zoom=1+.055f*(1-reveal);
        for(int j=0;j<=8;j++)for(int i=0;i<=8;i++){
            float x=glassNew.centerX()+(glassNew.left+glassNew.width()*i/8f-glassNew.centerX())*zoom;
            float y=glassNew.centerY()+(glassNew.top+glassNew.height()*j/8f-glassNew.centerY())*zoom;
            float d=(x-opticalX(y,h,seam,bend,p))/Math.max(1,bandWidth*2);
            float push=(float)Math.exp(-d*d)*bandWidth*.35f*sign;
            mesh[k++]=x+push;mesh[k++]=y+(float)Math.sin(y/h*Math.PI*2+p*3)*push*.22f;
        }
        paint.setColorFilter(pauseFilter);paint.setAlpha(Math.round(255*opacity));c.drawBitmapMesh(next,8,8,mesh,0,null,0,paint);paint.setColorFilter(null);paint.setAlpha(255);c.restoreToCount(lens);
    }
    int clipSave=c.save();glassClip.reset();glassClip.addRoundRect(glassNew,corner,corner,Path.Direction.CW);c.clipPath(glassClip);
    opticalMatrix.reset();opticalMatrix.setScale(bandWidth*2,1);opticalMatrix.postTranslate(seam-bandWidth,0);opticalLight.setLocalMatrix(opticalMatrix);
    glintPaint.setStyle(Paint.Style.FILL);glintPaint.setShader(opticalLight);glintPaint.setAlpha(Math.round(205*arc));c.drawPath(opticalBand,glintPaint);
    glintPaint.setShader(null);glintPaint.setStyle(Paint.Style.STROKE);glintPaint.setStrokeWidth(Math.max(1,w*.0042f));glintPaint.setColor(0xffebf6ff);glintPaint.setAlpha(Math.round(175*arc));c.drawPath(opticalLine,glintPaint);
    glintPaint.setStrokeWidth(Math.max(1,w*.012f));glintPaint.setAlpha(Math.round(28*arc));c.drawPath(opticalLine,glintPaint);
    glintPaint.setStyle(Paint.Style.FILL);glintPaint.setAlpha(255);c.restoreToCount(clipSave);
 }
 final ReflectionEngine reflectionEngine=new ReflectionEngine();
 private void animateTo(float end,long duration,Runnable done){stopAnimation();animator=NativeMotion.tweenFloat(fraction,end,(int)duration,p->{fraction=p;invalidate();},()->{animator=null;fraction=end;done.run();});}
 int transitionMs=540;
 private void settleFinger(float end,float speed,Runnable done){
    stopAnimation();
    float start=fraction,delta=end-start;
    int duration=Math.max(100,Math.min(460,Math.round(transitionMs*(float)Math.sqrt(Math.abs(delta))*.79f)));
    float tangent=Math.signum(delta)*Math.min(2.5f*Math.abs(delta),Math.max(0,Math.signum(delta)*speed)*duration/1000f);
    animator=NativeMotion.linearFloat(0,1,duration,p->{
        float rest=1-p;
        fraction=start+delta*smoothGlass(p)+tangent*p*rest*rest;
        invalidate();
    },()->{animator=null;fraction=end;done.run();});
 }
 @Override public boolean onTouchEvent(MotionEvent e){if(navigation==null)return super.onTouchEvent(e);switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:ignoreSequence=false;gestureIntent.reset();startX=e.getRawX();startY=e.getRawY();
 if(settling&&fingerSettling&&target!=null){stopAnimation();settling=false;fingerSettling=false;gesture=1;drag=true;startX+=fraction*travel()*direction;getParent().requestDisallowInterceptTouchEvent(true);}
 else{if(settling&&target!=null){stopAnimation();current=next==null?target.bitmap:next;currentId=target.id;clearMotion();if(pendingItem!=null&&pendingItem.id==expected){current=pendingItem.bitmap;currentId=pendingItem.id;pendingItem=null;}invalidate();}gesture=0;drag=false;}if(velocity!=null)velocity.recycle();velocity=VelocityTracker.obtain();velocity.addMovement(e);return true;case MotionEvent.ACTION_MOVE:if(ignoreSequence||settling)return true;if(velocity!=null)velocity.addMovement(e);float dx=e.getRawX()-startX,dy=e.getRawY()-startY;if(gesture==0){gesture=gestureIntent.update(dx,dy,slop);if(gesture==1)getParent().requestDisallowInterceptTouchEvent(true);}if(gesture==1){int dir=dx<0?1:-1;if(target==null||dir!=direction){target=navigation.adjacent(dir);direction=dir;next=target==null?null:target.bitmap;}drag=true;style=gestureStyle;fraction=!animationEnabled||style==0||next==null?0:Math.min(1,Math.abs(dx)/travel());invalidate();}return true;case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:if(ignoreSequence){ignoreSequence=false;return true;}if(settling)return true;boolean cancelled=e.getActionMasked()==MotionEvent.ACTION_CANCEL;float x=e.getRawX()-startX,y=e.getRawY()-startY,vx=0;if(velocity!=null){velocity.addMovement(e);velocity.computeCurrentVelocity(1000);vx=velocity.getXVelocity();velocity.recycle();velocity=null;}getParent().requestDisallowInterceptTouchEvent(false);if(drag&&target!=null){final Item item=target;final long from=currentId;final int dir=direction;boolean commit=!cancelled&&(Math.abs(x)>side()*.24f||(Math.abs(vx)>700&&vx*dir<0));if(!animationEnabled||style==0){clearMotion();if(commit)navigation.commit(from,item.id,dir);invalidate();return true;}settling=true;fingerSettling=true;settleFinger(commit?1:0,-vx*dir/Math.max(1,travel()),()->{if(commit){Bitmap old=current;current=next!=null?next:item.bitmap;currentId=item.id;clearMotion();if(!navigation.commit(from,item.id,dir)){current=old;currentId=from;}}else clearMotion();Item pending=pendingItem;pendingItem=null;if(pending!=null&&pending.id==expected&&(!commit||pending.id!=from))present(pending.id,pending.bitmap,pendingDirection,pendingStyle,pendingDuration);else if(onLanded!=null)onLanded.run();invalidate();});}else{int finishedGesture=gesture;clearMotion();if(!cancelled&&finishedGesture==2&&Math.abs(y)>slop*3)navigation.vertical(y<0?-1:1);else if(!cancelled&&Math.abs(x)<slop&&Math.abs(y)<slop){performClick();navigation.tap();}invalidate();}return true;default:return true;}}
 @Override public boolean performClick(){super.performClick();return true;}
 @Override protected void onDetachedFromWindow(){stopAnimation();clearMotion();pendingItem=null;ignoreSequence=false;if(velocity!=null){velocity.recycle();velocity=null;}super.onDetachedFromWindow();}
}