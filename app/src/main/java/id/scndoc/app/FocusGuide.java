package id.scndoc.app;

final class FocusGuide {
    static final String ALIGN="Arahkan ke dokumen", CLOSER="Dekatkan kamera",
        BACK="Jauhkan kamera", LIGHT="Tambah cahaya", FOCUS="Ketuk untuk fokus",
        READY="Siap";
    // Strong interior gradients distinguish legible strokes from a defocused page.
    static float detail(int[] y,int w,int h,float[] q){
        int strong=0,total=0;
        for(int j=0;j<100;j++){
            float v=.12f+.76f*j/100;
            for(int i=0;i<120;i++){
                float u=.12f+.76f*i/120;
                int x=(int)(w*((1-v)*((1-u)*q[0]+u*q[2])+v*((1-u)*q[6]+u*q[4])));
                int r=(int)(h*((1-v)*((1-u)*q[1]+u*q[3])+v*((1-u)*q[7]+u*q[5])));
                if(x<1||r<1||x>=w-1||r>=h-1)continue;
                int p=r*w+x;
                if(Math.abs(4*y[p]-y[p-1]-y[p+1]-y[p-w]-y[p+w])>42)strong++;
                total++;
            }
        }
        return strong/(float)Math.max(1,total);
    }

    static String check(float[] q,int brightness,float sharpness){
        if(brightness<54)return LIGHT;
        if(q==null)return ALIGN;
        double area=0;
        for(int i=0;i<8;i+=2){
            int j=(i+2)%8;
            if(q[i]<.018||q[i]>.982||q[i+1]<.018||q[i+1]>.982)return BACK;
            area+=q[i]*q[j+1]-q[i+1]*q[j];
        }
        if(area<.34)return CLOSER;
        if(sharpness<.007f)return FOCUS;
        return READY;
    }

    static float[] rotate(float[] q,int degrees){
        if(q==null)return null;
        for(int n=0;n<degrees;n+=90){
            float[] r=new float[8];
            for(int i=0;i<8;i+=2){
                int j=(i+2)%8;r[j]=1-q[i+1];r[j+1]=q[i];
            }
            q=r;
        }
        return q;
    }
}
