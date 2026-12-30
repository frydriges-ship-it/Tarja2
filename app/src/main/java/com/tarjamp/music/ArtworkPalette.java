package com.tarjamp.music;

/** Population-based palette. Neutral images remain neutral, including the control accent. */
final class ArtworkPalette {
    final int dominant,contrast; final boolean neutral;
    ArtworkPalette(int dominant,int contrast,boolean neutral){this.dominant=dominant;this.contrast=contrast;this.neutral=neutral;}
    static int rgb(int r,int g,int b){return 0xff000000|(r&255)<<16|(g&255)<<8|(b&255);}
    static int r(int c){return(c>>16)&255;}static int g(int c){return(c>>8)&255;}static int b(int c){return c&255;}
    static int hi(int c){return Math.max(r(c),Math.max(g(c),b(c)));}static int lo(int c){return Math.min(r(c),Math.min(g(c),b(c)));}
    static float hue(int c){float rr=r(c),gg=g(c),bb=b(c),max=hi(c),delta=max-lo(c);if(delta==0)return 0;float h=max==rr?(gg-bb)/delta:max==gg?2+(bb-rr)/delta:4+(rr-gg)/delta;return(h+6)%6;}
    static float lum(int c){return .2126f*r(c)+.7152f*g(c)+.0722f*b(c);}
    static int mix(int a,int b,float f){f=Math.max(0,Math.min(1,f));return rgb(Math.round(r(a)+(r(b)-r(a))*f),Math.round(g(a)+(g(b)-g(a))*f),Math.round(b(a)+(b(b)-b(a))*f));}
    static ArtworkPalette from(int[] pixels,int base){
        int[] counts=new int[72],red=new int[72],green=new int[72],blue=new int[72];int total=0,chroma=0;
        for(int c:pixels){if((c>>>24)<128)continue;int spread=hi(c)-lo(c),value=hi(c);boolean colorful=spread>=18&&value>=22;
            int k=colorful?8+Math.min(15,(int)(hue(c)*16/6))*4+Math.min(3,value/64):Math.min(7,(int)(lum(c)/32));
            counts[k]++;red[k]+=r(c);green[k]+=g(c);blue[k]+=b(c);total++;if(colorful)chroma++;}
        if(total==0)return new ArtworkPalette(base,lum(base)<128?0xffeeeeee:0xff222222,true);
        boolean mono=chroma*100<=total*3;int winner=0;
        for(int i=1;i<counts.length;i++)if((!mono||i<8)&&counts[i]>counts[winner])winner=i;
        int n=Math.max(1,counts[winner]),dom=rgb(red[winner]/n,green[winner]/n,blue[winner]/n);
        if(mono){int l=Math.round(lum(dom));dom=rgb(l,l,l);}
        int ink=lum(base)<140?0xffeeeeee:0xff222222;int best=ink;double score=-1;
        if(!mono)for(int i=8;i<counts.length;i++){
            int count=counts[i];if(count<Math.max(3,total/125))continue;
            int c=rgb(red[i]/count,green[i]/count,blue[i]/count);
            float diff=Math.abs(hue(c)-hue(dom));diff=Math.min(diff,6-diff);
            double merit=Math.sqrt(count)*(hi(c)-lo(c))*(.5+diff/3+Math.abs(lum(c)-lum(dom))/255);
            if(merit>score){score=merit;best=c;}
        }
        int backdrop=mix(base,dom,.52f);boolean dark=lum(backdrop)<132;
        // Adapt the chosen cover hue to the actual contrast requirement, not a random saturated pixel.
        int target=dark?0xfff8f8f8:0xff171717;
        float min=dark?170:105;
        for(int i=0;i<12&&(dark?lum(best)<min:lum(best)>min);i++)best=mix(best,target,.14f);
        if(mono)best=dark?0xffeeeeee:0xff242424;
        return new ArtworkPalette(dom,best,mono);
    }
}
