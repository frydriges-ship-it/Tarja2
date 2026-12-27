package com.tarjamp.music;

import android.graphics.*;
import android.os.Build;

/**
 * Atmospheric layer for the original Tsunami scene, not a replacement player.
 * The upper album and its reflection remain owned by MixBackdrop; only light,
 * water-like interference and emissive filaments are drawn around the orb.
 * Android 13+ uses a single bounded AGSL pass. Older Android and software
 * canvases use reusable paths with the same contours and timing.
 */
final class TsunamiPortal {
    private final Paint gpuPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] ribbons = new Path[7];
    private static final int SAMPLES=80;
    private static final float[] COS=new float[SAMPLES+1],SIN=new float[SAMPLES+1];
    static{for(int i=0;i<=SAMPLES;i++){double a=i*Math.PI*2/SAMPLES;COS[i]=(float)Math.cos(a);SIN[i]=(float)Math.sin(a);}}
    private final RectF bounds = new RectF();
    private Object gpu;
    private boolean gpuFailed,loggedFallback,legacy;
    void setLegacy(boolean enabled){if(legacy!=enabled){legacy=enabled;gpu=null;gpuFailed=false;gpuPaint.setShader(null);}}
    private float smoothedR, smoothedG, smoothedB;
    private boolean tintReady;
    private final float density;
    TsunamiPortal(float density) {
        this.density=density;
        for(int i=0;i<ribbons.length;i++)ribbons[i]=new Path();
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
    }
    void draw(Canvas c,float w,float h,float x,float y,float radius,float clock,
              float active,float bass,float mids,float treble,int tint,int amount,int detail) {
        if(w<=0||h<=0||radius<2||amount<=0)return;
        float r=Color.red(tint)/255f,g=Color.green(tint)/255f,b=Color.blue(tint)/255f;
        // Keep saturated covers legible and avoid black or white flashes on track change.
        r=.27f+.73f*r;g=.27f+.73f*g;b=.27f+.73f*b;
        if(!tintReady){smoothedR=r;smoothedG=g;smoothedB=b;tintReady=true;}
        else{smoothedR+=(r-smoothedR)*.09f;smoothedG+=(g-smoothedG)*.09f;smoothedB+=(b-smoothedB)*.09f;}
        float strength=Math.max(0,Math.min(1,amount/100f));
        float flow=Math.max(1,Math.min(7,detail));
        float reach=radius*(legacy?2.35f:2.1f);
        bounds.set(Math.max(0,x-reach),Math.max(0,y-reach),Math.min(w,x+reach),Math.min(h,y+reach));
        if(Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated()&&!gpuFailed)try{
            if(gpu==null){gpu=Api33.create(legacy);android.util.Log.i("TsunaPortal","renderer=AGSL");}
            Api33.paint(gpu,c,gpuPaint,bounds,x,y,radius,clock,active,bass,mids,treble,strength,flow,smoothedR,smoothedG,smoothedB);
            return;
        }catch(RuntimeException|LinkageError unavailable){
            gpuFailed=true;gpu=null;gpuPaint.setShader(null);
            android.util.Log.w("TsunaPortal","Using native atmospheric fallback",unavailable);
        }
        // Render luminous filaments instead of solid circles. The outer wake
        // bends into the reflection and fades with distance from the aperture.
        if(!loggedFallback){loggedFallback=true;android.util.Log.i("TsunaPortal","renderer=Canvas");}
        int save=c.save();c.clipRect(bounds);
        int color=Color.rgb(Math.round(smoothedR*255),Math.round(smoothedG*255),Math.round(smoothedB*255));
        for(int j=0;j<Math.round(flow);j++){
            Path p=ribbons[j];p.reset();
            float layer=j/Math.max(1f,flow-1f),phase=clock*(.42f+.08f*layer)+j*1.73f;
            float radial=radius*(.91f+.56f*layer+.13f*active+.14f*bass);
            for(int i=0;i<=SAMPLES;i++){
                double a=(i/(double)SAMPLES)*Math.PI*2;
                float n=(float)(Math.sin(a*3+phase)*.070+Math.sin(a*7-phase*.74)*.021+Math.sin(a*11+phase*.31)*.009);
                float rx=radial*(1+n*(.7f+active+bass*.3f));
                float sx=x+COS[i]*rx;
                float sy=y+SIN[i]*rx*(.79f+.21f*active);
                if(i==0)p.moveTo(sx,sy);else p.lineTo(sx,sy);
            }
            p.close();float opacity=(.33f+.67f*active)*(1-layer*.68f)*strength;
            line.setColor(color);line.setStrokeWidth(density*(6f+layer*7f+bass*8f));line.setAlpha((int)(21*opacity));c.drawPath(p,line);
            line.setStrokeWidth(density*(2.5f+layer*2f));line.setAlpha((int)(62*opacity));c.drawPath(p,line);
            line.setStrokeWidth(Math.max(.75f,density*.8f));line.setColor(Color.WHITE);line.setAlpha((int)((95+60*treble)*opacity));c.drawPath(p,line);
        }
        line.setAlpha(255);c.restoreToCount(save);
    }
    @android.annotation.TargetApi(33)
    private static final class Api33 {
        private static final String SHADER = """
            uniform float2 origin;
            uniform float radius;
            uniform float elapsed;
            uniform float activation;
            uniform float bass;
            uniform float mid;
            uniform float high;
            uniform float intensity;
            uniform float detail;
            uniform float3 tint;
            // Analytic domain warp: no repeated multi-octave random noise per pixel.
            float flowField(float2 q,float t) {
                float a=sin(dot(q,float2(2.75,3.8))+t*.38);
                float b=cos(dot(q,float2(-5.1,2.4))-t*.52+.7*a);
                float c=sin(dot(q,float2(8.7,-6.2))+t*.24+.5*b);
                return .5+.21*a+.16*b+.10*c;
            }
            half4 main(float2 pixel) {
                float2 q=(pixel-origin)/max(radius,1.0);
                float t=elapsed*.58;
                float distance=length(q*float2(1.0,1.08));
                if (distance<.47 || distance>2.08) return half4(0.0);
                float angle=atan(q.y,q.x);
                float2 flow=float2(cos(angle),sin(angle));
                float turbulence=flowField(flow*1.35,t)-.5;
                float displacement=.115*sin(angle*3.0+t)+.036*sin(angle*7.0-t*.8)+.18*turbulence;
                float aperture=.91+activation*.09+bass*.085;
                float d=distance-aperture-displacement;
                float outer=exp(-abs(d)*3.2);
                float environment=flowField(q*2.2,t);
                float wake=exp(-abs(q.y-.13*sin(q.x*4.5+t*1.1))*5.2)
                           *smoothstep(.72,1.18,abs(q.x))*(1.0-smoothstep(2.0,3.8,abs(q.x)));
                float frequency=8.0+detail*2.4;
                float phase=d*frequency+2.7*environment+sin(angle*5.0-t*.8)*.7-t*.9+.7*sin(angle*2.0+d*3.0);
                float filament=pow(.5+.5*cos(phase),9.0);
                float chroma=pow(.5+.5*cos(phase+.42),8.0);
                float band=smoothstep(-.30,-.04,d)*(1.0-smoothstep(.35,1.1,d));
                float caustic=pow(.5+.5*cos(phase*1.43+flowField(q*3.8,-t)*3.0),5.0);
                float broken=clamp(.27+.85*environment+.25*sin(angle*4.0+t),0.0,1.0);
                float halo=outer*(.12+.09*bass)*(.55+.45*environment);
                float emissive=band*broken*(filament*(.27+.25*high)+.09*caustic);
                float reflected=wake*(.07+.10*mid)*(.4+.6*caustic);
                float edge=smoothstep(.47,.67,distance)*(1.0-smoothstep(1.80,2.08,distance));
                float alpha=clamp((halo+emissive+reflected)*intensity*(.38+.62*activation)*edge,0.0,.76);
                float3 cold=clamp(tint*float3(.75,.91,1.12)+float3(.08,.07,.07),0.0,1.0);
                float3 warm=clamp(tint*float3(1.12,.88,.72)+float3(.10,.06,.03),0.0,1.0);
                float3 hue=mix(cold,warm,.5+.5*sin(angle+environment*3.0+t*.12));
                float peak=clamp(filament*band*(.45+.32*high)+caustic*.06,0.0,.83);
                float fresnel=clamp(1.0-abs(d)*1.8,0.0,1.0);
                float3 split=clamp(hue+float3(.12*chroma,.05*filament,.19*(1.0-chroma))*fresnel,0.0,1.0);
                float3 rgb=mix(split,float3(.97,.98,1.0),peak);
                return half4(half3(rgb*alpha),half(alpha));
            }
            """;
        private static final String LEGACY_SHADER = """
            uniform float2 origin;
            uniform float radius;
            uniform float elapsed;
            uniform float activation;
            uniform float bass;
            uniform float mid;
            uniform float high;
            uniform float intensity;
            uniform float detail;
            uniform float3 tint;
            float hash(float2 p) { return fract(sin(dot(p,float2(127.1,311.7)))*43758.5453); }
            float noise(float2 p) {
                float2 i=floor(p), f=fract(p);
                f=f*f*(3.0-2.0*f);
                return mix(mix(hash(i),hash(i+float2(1.0,0.0)),f.x),
                           mix(hash(i+float2(0.0,1.0)),hash(i+float2(1.0,1.0)),f.x),f.y);
            }
            float cloud(float2 p) {
                return .56*noise(p)+.28*noise(p*2.08+float2(5.3,1.9))+.16*noise(p*4.11-float2(3.1,7.2));
            }
            half4 main(float2 pixel) {
                float2 q=(pixel-origin)/max(radius,1.0);
                float t=elapsed*.58;
                float angle=atan(q.y,q.x);
                float distance=length(q*float2(1.0,1.08));
                float2 flow=float2(cos(angle),sin(angle));
                float turbulence=cloud(flow*3.4+float2(t*.31,-t*.21))-.5;
                float displacement=.075*sin(angle*3.0+t)+.04*sin(angle*7.0-t*.8)+.12*turbulence;
                float aperture=.91+activation*.09+bass*.085;
                float d=distance-aperture-displacement;
                float outer=exp(-abs(d)*3.2);
                float environment=cloud(q*2.9+float2(t*.12,-t*.08));
                float wake=exp(-abs(q.y-.13*sin(q.x*4.5+t*1.1))*5.2)
                           *smoothstep(.72,1.18,abs(q.x))*(1.0-smoothstep(2.0,3.8,abs(q.x)));
                float frequency=8.0+detail*2.4;
                float phase=d*frequency+2.7*environment+sin(angle*5.0-t*.8)*.7-t*.9+.7*sin(angle*2.0+d*3.0);
                float filament=pow(.5+.5*cos(phase),11.0);
                float band=smoothstep(-.30,-.04,d)*(1.0-smoothstep(.35,1.1,d));
                float caustic=pow(.5+.5*cos(phase*1.43+cloud(q*6.0-t*.12)*3.0),5.0);
                float broken=clamp(.27+.85*environment+.25*sin(angle*4.0+t),0.0,1.0);
                float halo=outer*(.12+.09*bass)*(.55+.45*environment);
                float emissive=band*broken*(filament*(.27+.25*high)+.09*caustic);
                float reflected=wake*(.07+.10*mid)*(.4+.6*caustic);
                float alpha=clamp((halo+emissive+reflected)*intensity*(.38+.62*activation),0.0,.76);
                float3 cold=clamp(tint*float3(.75,.91,1.12)+float3(.08,.07,.07),0.0,1.0);
                float3 warm=clamp(tint*float3(1.12,.88,.72)+float3(.10,.06,.03),0.0,1.0);
                float3 hue=mix(cold,warm,.5+.5*sin(angle+environment*3.0+t*.12));
                float peak=clamp(filament*band*(.45+.32*high)+caustic*.06,0.0,.83);
                float3 rgb=mix(hue,float3(.97,.98,1.0),peak);
                return half4(half3(rgb*alpha),half(alpha));
            }
            
""";
        static Object create(boolean legacy){return new RuntimeShader(legacy?LEGACY_SHADER:SHADER);}
        static void paint(Object shader,Canvas c,Paint p,RectF rect,float x,float y,float radius,float time,float active,float bass,float mids,float high,float intensity,float detail,float r,float g,float b){
            RuntimeShader s=(RuntimeShader)shader;
            s.setFloatUniform("origin",x,y);s.setFloatUniform("radius",radius);
            s.setFloatUniform("elapsed",time);s.setFloatUniform("activation",active);
            s.setFloatUniform("bass",bass);s.setFloatUniform("mid",mids);s.setFloatUniform("high",high);
            s.setFloatUniform("intensity",intensity);s.setFloatUniform("detail",detail);
            s.setFloatUniform("tint",r,g,b);p.setShader(s);c.drawRect(rect,p);
        }
    }
}
