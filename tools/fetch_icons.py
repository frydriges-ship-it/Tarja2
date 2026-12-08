"""Convert pinned upstream SVG icon families into native Android vector drawables."""
import concurrent.futures
import math
import pathlib
import re
import time
import urllib.request
import xml.etree.ElementTree as ET
from functools import lru_cache

KEYS = "play pause prev next shuffle repeat repeatOne home eq mix search editor library artist album folder lyrics queue heart heartFill timer info more menu back forward check edit download close add sort refresh player".split()
PH = "play pause skip-back skip-forward shuffle repeat repeat-once squares-four equalizer waveform magnifying-glass sliders-horizontal books user-circle vinyl-record folder file-text playlist heart heart timer info dots-three-vertical list caret-left caret-right check pencil-simple download-simple x plus sort-descending arrow-clockwise play-circle".split()
LUCIDE = "play pause skip-back skip-forward shuffle repeat repeat-1 layout-grid audio-lines activity search sliders-horizontal library user-round disc-3 folder file-text list-music heart heart timer info ellipsis-vertical menu chevron-left chevron-right check pencil download x plus list-filter refresh-cw circle-play".split()
TABLER = "player-play player-pause player-skip-back player-skip-forward arrows-shuffle repeat repeat-once layout-grid adjustments-horizontal activity search adjustments books user disc folder file-text playlist heart heart clock info-circle dots-vertical menu-2 chevron-left chevron-right check pencil download x plus sort-descending refresh circle-caret-right".split()
MDI = "play pause skip-previous skip-next shuffle-variant repeat repeat-once view-grid equalizer waveform magnify tune bookshelf account-music album folder text-box playlist-music heart-outline heart timer-outline information-outline dots-vertical menu chevron-left chevron-right check pencil download close plus sort refresh play-circle".split()
ION = "play pause play-skip-back play-skip-forward shuffle repeat repeat grid options pulse search settings library person disc folder document-text list heart heart timer information-circle ellipsis-vertical menu chevron-back chevron-forward checkmark pencil download close add filter refresh play-circle".split()

SOURCES = {
    "phosphor": ("phosphor-icons/core", "2b75f3ad12b420c9504ef05df8d2564a28f8500e"),
    "lucide": ("lucide-icons/lucide", "e284334dbe0a2d4ec1d6656f829b9c86355b9d8a"),
    "tabler": ("tabler/tabler-icons", "bad6a483b1a7293061f2c9990fb4d5feb95025f2"),
    "material": ("Templarian/MaterialDesign", "2424e748e0cc63ab7b9c095a099b9fe239b737c0"),
    "ionicons": ("ionic-team/ionicons", "89cba595a74a36596b7e3a461474bb517a9685a1"),
}
def path_for(pack, key, i):
    if pack in (0, 5):
        fill = (pack == 5 and key != "heart") or key in ("heartFill","play","pause","prev","next")
        style = "fill" if fill else "regular"
        return "phosphor", "assets/" + style + "/" + PH[i] + ("-fill" if fill else "") + ".svg"
    if pack == 1: return "lucide", "icons/" + LUCIDE[i] + ".svg"
    if pack == 2: return "tabler", "icons/" + ("filled" if key == "heartFill" else "outline") + "/" + TABLER[i] + ".svg"
    if pack == 3: return "material", "svg/" + MDI[i] + ".svg"
    if pack == 4:
        suffix = "-outline" if key == "heart" else "-sharp"
        return "ionicons", "src/svg/" + ION[i] + suffix + ".svg"
    return "ionicons", "src/svg/" + ION[i] + ("" if key == "heartFill" else "-outline") + ".svg"

@lru_cache(maxsize=256)
def fetch(source, path):
    repo, ref = SOURCES[source]
    url = f"https://raw.githubusercontent.com/{repo}/{ref}/{path}"
    for attempt in range(3):
        try:
            request = urllib.request.Request(url, headers={"User-Agent":"TarjaMP vector assets"})
            with urllib.request.urlopen(request, timeout=30) as response:
                data = response.read(500000)
            if not data: raise ValueError("Empty asset")
            return data
        except Exception:
            if attempt == 2: raise
            time.sleep(attempt+1)

NS="http://schemas.android.com/apk/res/android"
ET.register_namespace("android",NS)
def a(k): return "{"+NS+"}"+k
def node(parent, tag, attrs):
    return ET.SubElement(parent,tag,{a(k):str(v) for k,v in attrs.items()})
NUM = r"[-+]?(?:\d*\.\d+|\d+\.?)(?:[eE][-+]?\d+)?"
def nums(s): return [float(x) for x in re.findall(NUM,s or "")]
def num(s,default=0):
    v=nums(str(s));return v[0] if v else default
def fmt(x):return f"{x:.5f}".rstrip("0").rstrip(".") or "0"
def pstr(*values):return " ".join(fmt(v) if isinstance(v,(int,float)) else v for v in values)
def tagname(e):return e.tag.rsplit("}",1)[-1]
def parse_style(e, inherited):
    result=dict(inherited)
    for k in ("fill","stroke","stroke-width","stroke-linecap","stroke-linejoin","stroke-miterlimit","fill-rule","fill-opacity","stroke-opacity","visibility","display"):
        if k in e.attrib:result[k]=e.attrib[k]
    styles={}
    for part in e.get("style","").split(";"):
        if ":" in part:
            k,v=part.split(":",1);styles[k.strip()]=v.strip()
    result.update(styles)
    opacity=num(inherited.get("_opacity",1),1)*num(styles.get("opacity",e.get("opacity","1")),1)
    result["_opacity"]=opacity
    return result
def color(v):
    return "#00000000" if v in ("none","transparent") else "#FFFFFFFF"
def apply_transform(parent,trans):
    for name,args in re.findall(r"([a-zA-Z]+)\s*\(([^)]*)\)",trans or ""):
        v=nums(args);attrs={}
        if name=="translate" and v:attrs={"translateX":v[0],"translateY":v[1] if len(v)>1 else 0}
        elif name=="scale" and v:attrs={"scaleX":v[0],"scaleY":v[1] if len(v)>1 else v[0]}
        elif name=="rotate" and v:attrs={"rotation":v[0],"pivotX":v[1] if len(v)>2 else 0,"pivotY":v[2] if len(v)>2 else 0}
        elif name=="matrix" and len(v)==6:
            aa,bb,cc,dd,ee,ff=v;sx=math.hypot(aa,bb)
            if sx==0 or abs(aa*cc+bb*dd)>0.0001*max(1,sx*math.hypot(cc,dd)):raise ValueError("Unsupported SVG skew")
            attrs={"scaleX":sx,"scaleY":(aa*dd-bb*cc)/sx,"rotation":math.degrees(math.atan2(bb,aa)),"translateX":ee,"translateY":ff}
        else: raise ValueError("Unsupported SVG transform "+name)
        parent=node(parent,"group",{k:fmt(x) for k,x in attrs.items()})
    return parent

def geometry(e):
    t=tagname(e);g=lambda k,d=0:num(e.get(k,d),d)
    if t=="path": return " ".join(e.get("d","").split())
    if t=="line": return pstr("M",g("x1"),g("y1"),"L",g("x2"),g("y2"))
    if t in ("polyline","polygon"):
        v=nums(e.get("points"));parts=[]
        for i in range(0,len(v)-1,2):parts.append(pstr("M" if i==0 else "L",v[i],v[i+1]))
        return " ".join(parts)+(" Z" if t=="polygon" else "")
    if t in ("circle","ellipse"):
        x,y=g("cx"),g("cy");rx=g("r") if t=="circle" else g("rx");ry=g("r") if t=="circle" else g("ry")
        return pstr("M",x-rx,y,"A",rx,ry,0,1,0,x+rx,y,"A",rx,ry,0,1,0,x-rx,y,"Z")
    if t=="rect":
        x,y,w,h=g("x"),g("y"),g("width"),g("height")
        rx=min(w/2,g("rx",g("ry")));ry=min(h/2,g("ry",rx))
        if not rx or not ry:return pstr("M",x,y,"H",x+w,"V",y+h,"H",x,"Z")
        return pstr("M",x+rx,y,"H",x+w-rx,"A",rx,ry,0,0,1,x+w,y+ry,"V",y+h-ry,"A",rx,ry,0,0,1,x+w-rx,y+h,"H",x+rx,"A",rx,ry,0,0,1,x,y+h-ry,"V",y+ry,"A",rx,ry,0,0,1,x+rx,y,"Z")
    return None

def convert(svg,key,pack):
    s=ET.fromstring(svg)
    view=nums(s.get("viewBox"))
    if len(view)!=4:raise ValueError("No SVG viewBox")
    x,y,w,h=view
    root=ET.Element("vector",{a("width"):"24dp",a("height"):"24dp",a("viewportWidth"):fmt(w),a("viewportHeight"):fmt(h)})
    canvas=root
    if x or y:canvas=node(root,"group",{"translateX":fmt(-x),"translateY":fmt(-y)})
    def walk(e,parent,prev):
        st=parse_style(e,prev)
        if st.get("display")=="none" or st.get("visibility")=="hidden":return
        t=tagname(e)
        if t in ("title","desc","metadata","defs"):return
        parent=apply_transform(parent,e.get("transform"))
        if t in ("svg","g"):
            for child in e:walk(child,parent,st)
            return
        d=geometry(e)
        if d is None:raise ValueError("Unsupported SVG element "+t)
        if not d:return
        fill=st.get("fill","black");stroke=st.get("stroke","none")
        if t=="line":fill="none"
        if pack==1 and key=="heartFill" and t=="path":fill="currentColor"
        if fill=="none" and stroke=="none":return
        attrs={"pathData":d,"fillColor":color(fill),"fillAlpha":fmt(max(0,min(1,st["_opacity"]*num(st.get("fill-opacity",1),1))))}
        if st.get("fill-rule")=="evenodd":attrs["fillType"]="evenOdd"
        if stroke!="none":
            attrs.update({"strokeColor":color(stroke),"strokeWidth":fmt(num(st.get("stroke-width",1),1)),"strokeAlpha":fmt(max(0,min(1,st["_opacity"]*num(st.get("stroke-opacity",1),1))))})
            if st.get("stroke-linecap") in ("butt","round","square"):attrs["strokeLineCap"]=st["stroke-linecap"]
            if st.get("stroke-linejoin") in ("miter","round","bevel"):attrs["strokeLineJoin"]=st["stroke-linejoin"]
            if "stroke-miterlimit" in st:attrs["strokeMiterLimit"]=fmt(num(st["stroke-miterlimit"],4))
        node(parent,"path",attrs)
    walk(s,canvas,{"_opacity":1})
    if pack in (4,6) and key=="repeatOne":
        node(canvas,"path",{"pathData":pstr("M",w*.46,h*.46,"L",w*.52,h*.42,"V",h*.60),"fillColor":"#00000000","strokeColor":"#FFFFFFFF","strokeWidth":fmt(w*.035),"strokeLineCap":"round","strokeLineJoin":"round"})
    if not any(t.tag=="path" for t in root.iter()):raise ValueError("Empty vector")
    return ET.tostring(root,encoding="utf-8",xml_declaration=True)

OUT=pathlib.Path("app/src/main/res/drawable")
LICENSES=pathlib.Path("app/src/main/assets/icon-licenses")
OUT.mkdir(parents=True,exist_ok=True)
LICENSES.mkdir(parents=True,exist_ok=True)

def build_one(pack,key,i):
    source,path=path_for(pack,key,i)
    raw=fetch(source,path)
    try:converted=convert(raw,key,pack)
    except Exception as e:raise RuntimeError(f"{source}/{path}: {e}") from e
    (OUT/f"ic_pack_{pack}_{key.lower()}.xml").write_bytes(converted)

if __name__=="__main__":
    for source in SOURCES:
        license_bytes=fetch(source,"LICENSE")
        (LICENSES/f"{source}.txt").write_bytes(license_bytes)
    jobs=[(pack,key,i) for pack in range(7) for i,key in enumerate(KEYS)]
    with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:
        for f in [pool.submit(build_one,*job) for job in jobs]:f.result()
    print(f"Bundled {len(jobs)} native vector icons in 7 families")
