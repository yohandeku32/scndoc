package id.scndoc.app;

final class StampInk {
    // Estimate each paper channel separately to accommodate warm indoor lighting.
    static int[] extract(int[] pixels,int w,int h){
        int[][] hist=new int[3][256];
        int n=0;
        for(int c:pixels){
            if((c>>>24)<250)continue;
            for(int j=0;j<3;j++)hist[j][(c>>>(j*8))&255]++;
            n++;
        }
        boolean transparent=n<pixels.length*.99;
        int[] paper=new int[3];
        for(int j=0;j<3;j++){
            int count=0;
            for(int v=255;v>=0;v--){
                count+=hist[j][v];
                if(count>=n*.12){paper[j]=v;break;}
            }
        }
        int l=w,t=h,r=-1,b=-1;
        for(int i=0;i<pixels.length;i++){
            int c=pixels[i],alpha=c>>>24;
            if(!transparent){
                int diff=0;
                for(int j=0;j<3;j++)diff=Math.max(diff,paper[j]-((c>>>(j*8))&255));
                alpha=alpha*Math.min(100,Math.max(0,diff-22))/100;
                pixels[i]=alpha==0?0:(alpha<<24)|(c&0xffffff);
            }
            if(alpha<22)continue;
            int x=i%w,y=i/w;
            l=Math.min(x,l);r=Math.max(x,r);t=Math.min(y,t);b=Math.max(y,b);
        }
        return r>l&&b>t?new int[]{l,t,r-l+1,b-t+1}:null;
    }

    static float angle(float degrees){
        return (degrees%360+540)%360-180;
    }
    static String name(String text){
        return text.trim().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]","_");
    }
}
