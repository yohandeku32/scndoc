package id.scndoc.app;

import java.util.Arrays;

/** Estimates paper illumination from bright percentiles, without averaging ink into the background. */
final class SmartPaper {
    static final int MODE=5, SHADOW=1, FOLD=2, WHITE=4, DETAIL=8, NOISE=16, COLOR=32;
    private final int width,height,step,cols,rows,disabled;
    private final byte[] gray;
    private final float[] paper;
    private final int[] left;
    private final float[] mix;

    SmartPaper(byte[] gray,int width,int height,int disabled){
        this.gray=gray;this.width=width;this.height=height;this.disabled=disabled;
        step=Math.max(8,Math.min(width,height)/32);
        cols=(width+step-1)/step;rows=(height+step-1)/step;
        paper=new float[cols*rows];
        left=new int[width];mix=new float[width];
        for(int x=0;x<width;x++){
            float gx=Math.max(0,(x+.5f)/step-.5f);
            left[x]=(int)gx;mix[x]=gx-left[x];
        }
        int[] hist=new int[256];
        for(int j=0;j<rows;j++)for(int i=0;i<cols;i++){
            Arrays.fill(hist,0);
            int x0=i*step,y0=j*step,x1=Math.min(width,x0+step),y1=Math.min(height,y0+step);
            for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++)hist[gray[y*width+x]&255]++;
            int remaining=(x1-x0)*(y1-y0)/5;
            int p=255;
            while(p>0&&(remaining-=hist[p])>=0)p--;
            paper[j*cols+i]=Math.max(100,p);
        }
    }
    private boolean enabled(int flag){return (disabled&flag)==0;}
    private float lightAt(int x,int y){
        float gy=Math.max(0,(y+.5f)/step-.5f);
        int top=(int)gy,a=top*cols,b=Math.min(rows-1,top+1)*cols;
        int l=left[x],r=Math.min(cols-1,l+1);
        float upper=paper[a+l]+mix[x]*(paper[a+r]-paper[a+l]);
        float lower=paper[b+l]+mix[x]*(paper[b+r]-paper[b+l]);
        return upper+(gy-top)*(lower-upper);
    }
    private static float unit(float v){return Math.max(0,Math.min(1,v));}
    int process(int color,int x,int y,int strength){
        if(strength==0)return color;
        int r=color>>16&255,g=color>>8&255,b=color&255;
        int chroma=Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b));
        int pos=y*width+x,v=gray[pos]&255;
        float preserve=enabled(COLOR)?unit((chroma-14)/36f):0;
        if(preserve>=1)return color;
        float bg=lightAt(x,y);
        float pixel=v;
        if(x>0&&y>0&&x+1<width&&y+1<height){
            int a=gray[pos-1]&255,c=gray[pos+1]&255,d=gray[pos-width]&255,e=gray[pos+width]&255;
            int low=Math.min(Math.min(a,c),Math.min(d,e)),high=Math.max(Math.max(a,c),Math.max(d,e));
            float mean=(a+c+d+e)*.25f;
            boolean speck=false;
            if(enabled(NOISE)&&high-low<24){
                // Require uniformly light diagonals too, to protect thin diagonal strokes.
                int diag=Math.min(Math.min(gray[pos-width-1]&255,gray[pos-width+1]&255),
                    Math.min(gray[pos+width-1]&255,gray[pos+width+1]&255));
                if(v<low-12&&low>bg*.8f&&diag>bg*.8f&&v>bg*.35f){
                    pixel=mean;speck=true;
                }else if(Math.abs(mean-v)<10)pixel+=.55f*(mean-v);
            }
            if(!speck&&enabled(DETAIL)&&Math.abs(mean-v)>7)
                pixel+=Math.max(-26,Math.min(16,(v-mean)*.48f));
        }
        float ratio=pixel/bg;
        if(enabled(FOLD)){
            float faint=unit((ratio-.64f)/.22f)*unit((1-ratio)*12);
            pixel+=Math.max(0,bg-pixel)*faint*.72f;
        }
        if(enabled(SHADOW))pixel*=Math.max(1,Math.min(2.15f,244f/bg));
        if(enabled(WHITE)){
            float paperWeight=unit((ratio-.68f)/.27f);
            pixel+=Math.max(0,255-pixel)*paperWeight*.97f;
        }
        float delta=(pixel-v)*(1-preserve);
        float tint=enabled(WHITE)?unit((ratio-.75f)*5)*(1-preserve):0;
        int red=Tone.clamp(r+delta+(v-r)*tint);
        int green=Tone.clamp(g+delta+(v-g)*tint);
        int blue=Tone.clamp(b+delta+(v-b)*tint);
        return (color&0xff000000)|(Tone.mix(r,red,strength)<<16)
            |(Tone.mix(g,green,strength)<<8)|Tone.mix(b,blue,strength);
    }
}
