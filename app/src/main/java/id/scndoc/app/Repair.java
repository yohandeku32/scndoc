package id.scndoc.app;

import java.util.BitSet;

// Interpolate the surrounding paper across each selected run, in both axes.
final class Repair {
    static int mix(int a,int b,int n,int total){
        int result=0xff000000;
        for(int shift=0;shift<=16;shift+=8){
            int x=(a>>>shift)&255,y=(b>>>shift)&255;
            result|=((x*(total-n)+y*n+total/2)/total)<<shift;
        }
        return result;
    }

    static void fill(int[] pixels,int w,int h,BitSet mask){
        BitSet horizontal=new BitSet();
        for(int axis=0;axis<2;axis++){
            int step=axis==0?1:w, length=axis==0?w:h;
            for(int line=0;line<(axis==0?h:w);line++){
                int base=axis==0?line*w:line;
                for(int i=0;i<length;){
                    if(!mask.get(base+i*step)){i++;continue;}
                    int start=i;
                    while(i<length && mask.get(base+i*step))i++;
                    if(start==0 && i==length)continue;
                    int lo=base+(start==0?i:start-1)*step;
                    int hi=i==length?lo:base+i*step;
                    for(int k=start;k<i;k++){
                        int pos=base+k*step;
                        int color=mix(pixels[lo],pixels[hi],k-start+1,i-start+1);
                        pixels[pos]=horizontal.get(pos)?mix(pixels[pos],color,1,2):color;
                        if(axis==0)horizontal.set(pos);
                    }
                }
            }
        }
    }
}
