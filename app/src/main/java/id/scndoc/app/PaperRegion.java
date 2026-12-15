package id.scndoc.app;

// Use the largest connected light region rather than isolated highlights on a desk.
final class PaperRegion {
    static float[] find(int[] light,int w,int h){
        int[] hist=new int[256];
        for(int v:light)hist[v]++;
        int level=0;
        for(int n=0;level<255 && n<light.length*.75;level++)n+=hist[level];
        int threshold=Math.max(120,level-32);
        int[] queue=new int[light.length];
        int largest=light.length/12;
        float[] best=null;
        for(int seed=0;seed<light.length;seed++){
            if(light[seed]<threshold)continue;
            int count=1;queue[0]=seed;light[seed]=-1;
            for(int i=0;i<count;i++){
                int p=queue[i],x=p%w;
                for(int j=0;j<4;j++){
                    if((j==0&&x==0)||(j==1&&x==w-1))continue;
                    int k=p+(j==0?-1:j==1?1:j==2?-w:w);
                    if(k>=0&&k<light.length&&light[k]>=threshold){
                        queue[count++]=k;light[k]=-1;
                    }
                }
            }
            if(count<=largest)continue;
            int[] score={Integer.MIN_VALUE,Integer.MIN_VALUE,Integer.MIN_VALUE,Integer.MIN_VALUE};
            float[] q=new float[8];
            for(int i=0;i<count;i++){
                int x=queue[i]%w,y=queue[i]/w;
                for(int j=0;j<4;j++){
                    boolean left=j==0||j==3,top=j<2;
                    int v=(left?-x:x)+(top?-y:y);
                    if(v>score[j]){
                        score[j]=v;
                        q[j*2]=(x+(left?0f:1f))/w;
                        q[j*2+1]=(y+(top?0f:1f))/h;
                    }
                }
            }
            if(Paper.valid(q)){best=q;largest=count;}
        }
        return best;
    }
}
