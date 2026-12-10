"""Render high-resolution, antialiased launcher icons from contours of the supplied 1254x1254 artwork."""
import base64,zlib,struct,sys
from pathlib import Path
from PIL import Image,ImageDraw,ImageChops
ICONS=[
("muse_icon","#1d2129","#fdaf08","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"),
("muse_icon_alt","#211529","#fc394a","eNodkM1LlFEUxn+vM6OjKDO9+JFSoyJhZm5CUQwXuiiEIIhWkVsX7tq0Ef+AZuMmXApuKmzRLomghbhQEalFYYkf5JhFKpOlTja+j09yOdxz73nuOb/7lHCF7vgv/iqvQ68DFbSnE+VU1IpgVkmWVMmi0rxQEzOOaV0nUoxHvFcvuyqjqB72VQrUUtAd5138Uz0BjSQJqSDtlaTaigar0xzpIsdKWRHQzDff7KrC75L8VIkrDxmPDwejinPo8ztH1rUfJjpy/jwKkSI9oFUJfut/fmqOKT0x7V3Hpj5rWwEJbnDP2jj70X02PKnX818ry3e1OTo4VTlv6NJb1vXYBCkzjqjPpyE+acw/jfRHN+3PgF8/879CPqiKZfN+NU/B9WMv2b2YaUO2VO3Ol723OD6qgTlds77Dt02cnE9IEaPUvpRT5qzGkTFls6u3zNDGgXsFJm05dwvrirrAmnaYIB91MqnbrFq74q45dfNF7SZudF7nKZdcyynDprN5tTKufp5aJbvUw4SJFvSSVxpkR1fJ2x04Aw1A+uM="),
]
def contours(encoded):
    raw=zlib.decompress(base64.b64decode(encoded)); n,=struct.unpack_from("<H",raw); offset=2
    for _ in range(n):
        k,=struct.unpack_from("<H",raw,offset); offset+=2
        x=y=0; points=[]
        for _ in range(k):
            dx,dy=struct.unpack_from("<hh",raw,offset); offset+=4
            x+=dx;y+=dy;points.append((x,y))
        yield points
    assert offset==len(raw)
def render(encoded,fg,bg):
    side=2508
    mask=Image.new("1",(side,side))
    for poly in contours(encoded):
        layer=Image.new("1",(side,side))
        ImageDraw.Draw(layer).polygon([(x*2,y*2) for x,y in poly],fill=1)
        mask=ImageChops.logical_xor(mask,layer)
    mask=mask.convert("L")
    img=Image.new("RGB",(side,side),bg)
    img.paste(fg,(0,0,side,side),mask)
    return img
host=Path(sys.argv[1])
res=host/"android/app/src/main/res"
assets=host/"assets";assets.mkdir(parents=True,exist_ok=True)
for name,bg,fg,encoded in ICONS:
    image=render(encoded,fg,bg)
    image.resize((768,768),Image.Resampling.LANCZOS).save(assets/(name+".webp"),"WEBP",lossless=True)
    for density,size in [("mdpi",48),("hdpi",72),("xhdpi",96),("xxhdpi",144),("xxxhdpi",192)]:
        path=res/("mipmap-"+density);path.mkdir(parents=True,exist_ok=True)
        image.resize((size,size),Image.Resampling.LANCZOS).save(path/(name+".png"))
    print(name,"768px preview and 5 density-specific launcher resources")
