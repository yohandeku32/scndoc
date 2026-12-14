package id.scndoc.app;

final class Tone {
    static float scale(int contrast){return 1f+contrast/100f;}
    static float offset(int brightness,int contrast){
        return 128f*(1f-scale(contrast))+brightness*1.28f;
    }
    static int clamp(float n){return Math.max(0,Math.min(255,Math.round(n)));}
    static int adjust(int color,float scale,float offset){
        if(scale==1f&&offset==0f)return color;
        return (color&0xff000000)
            |(clamp(((color>>16)&255)*scale+offset)<<16)
            |(clamp(((color>>8)&255)*scale+offset)<<8)
            |clamp((color&255)*scale+offset);
    }
    static int gray(int c){
        return (77*((c>>16)&255)+150*((c>>8)&255)+29*(c&255))>>8;
    }
    static int mix(int a,int b,int percent){
        return (a*(100-percent)+b*percent+50)/100;
    }
    static int apply(int c,int mode,int mean,int percent){
        if(mode==0||percent==0)return c;
        int r=(c>>16)&255,g=(c>>8)&255,b=c&255;
        int red,green,blue;
        if(mode==4){
            float gain=Math.min(2.1f,260f/Math.max(1,mean));
            red=Math.min(255,(int)(r*gain));
            green=Math.min(255,(int)(g*gain));
            blue=Math.min(255,(int)(b*gain));
        }else{
            int v=gray(c);
            if(mode==2)v=(v<45||v<mean-14)?0:255;
            if(mode==3)v=Math.max(0,Math.min(255,(v-120)*2+128));
            red=green=blue=v;
        }
        return 0xff000000|(mix(r,red,percent)<<16)|(mix(g,green,percent)<<8)|mix(b,blue,percent);
    }
}
