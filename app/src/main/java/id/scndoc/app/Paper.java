package id.scndoc.app;

final class Paper {
    static int[] size(int type,int w,int h){
        int height=type==1?842:935;
        if(type==0){
            float scale=842f/Math.max(w,h);
            return new int[]{Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale))};
        }
        return w>h?new int[]{height,595}:new int[]{595,height};
    }
    static boolean valid(float[] q){
        for(int i=0;i<8;i+=2){
            int j=(i+2)%8,k=(i+4)%8;
            if((q[j]-q[i])*(q[k+1]-q[j+1])-(q[j+1]-q[i+1])*(q[k]-q[j])<0.015f)return false;
        }
        return true;
    }
}
