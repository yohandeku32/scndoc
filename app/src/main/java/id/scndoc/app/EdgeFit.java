package id.scndoc.app;

// Search only a narrow strip inside the user's selection.
final class EdgeFit {
    private static final int N = 41;

    static float[] refine(int[] pixels, int w, int h, float[] corners) {
        float[] q = corners.clone();
        for (int i=0; i<8; i++) q[i] *= i%2==0 ? w : h;
        double size = Math.min(w,h);
        for (int i=0; i<8; i+=2) {
            int j=(i+2)%8;
            size=Math.min(size,Math.hypot(q[j]-q[i],q[j+1]-q[i+1]));
        }
        if (size<100) return corners;
        double[][] lines=new double[4][3];
        for (int i=0; i<4; i++) {
            int a=i*2, b=(a+2)%8;
            double dx=q[b]-q[a], dy=q[b+1]-q[a+1], len=Math.hypot(dx,dy);
            double nx=-dy/len, ny=dx/len;
            int limit=(int)(size*.035);
            int[] offsets=new int[N];
            for (int k=0; k<N; k++) {
                double t=.1+.8*k/(N-1);
                double x=q[a]+dx*t, y=q[a+1]+dy*t;
                int outside=gray(pixels,w,h,x-nx*1.5,y-ny*1.5);
                offsets[k]=-1;
                // A dark band must start at the boundary. Ignore isolated ink.
                for (int j=0; j<=limit; j++) {
                    int inside=gray(pixels,w,h,x+nx*(j+.5),y+ny*(j+.5));
                    if (inside>=145 && inside-outside>=32 &&
                        gray(pixels,w,h,x+nx*(j+2.5),y+ny*(j+2.5))>=outside+28) {
                        offsets[k]=j;
                        break;
                    }
                }
            }
            double[] fit=fit(offsets,limit);
            double slope=(fit[1]-fit[0])/len;
            double u=nx-slope*dx/len, v=ny-slope*dy/len;
            lines[i]=new double[]{u,v,u*q[a]+v*q[a+1]+fit[0]};
        }
        float[] out=new float[8];
        for (int i=0; i<4; i++) {
            double[] a=lines[(i+3)%4], b=lines[i];
            double det=a[0]*b[1]-a[1]*b[0];
            if (Math.abs(det)<.2) return corners;
            double x=(a[2]*b[1]-a[1]*b[2])/det, y=(a[0]*b[2]-a[2]*b[0])/det;
            if (Math.hypot(x-q[i*2],y-q[i*2+1])>size*.065) return corners;
            out[i*2]=(float)Math.max(0,Math.min(1,x/w));
            out[i*2+1]=(float)Math.max(0,Math.min(1,y/h));
        }
        return Paper.valid(out) ? out : corners;
    }

    // Fit a line through widely separated samples, rejecting shadows and text.
    private static double[] fit(int[] d,int limit) {
        double[] result={0,0};
        int best=0;
        double error=Double.MAX_VALUE;
        for (int i=0; i<N; i++) for (int j=i+N/2; j<N; j++) {
            if (d[i]<0 || d[j]<0) continue;
            double slope=(double)(d[j]-d[i])/(j-i);
            int count=0;
            double sum=0;
            for (int k=0; k<N; k++) {
                double delta=Math.abs(d[k]-d[i]-slope*(k-i));
                if (d[k]>=0 && delta<=1.6) { count++; sum+=delta; }
            }
            if (count<25 || count<best || (count==best && sum>=error)) continue;
            best=count;
            error=sum;
            double start=d[i]-slope*(i+.125*(N-1));
            result[0]=Math.max(0,Math.min(limit+2,start+1.5));
            result[1]=Math.max(0,Math.min(limit+2,start+1.25*(N-1)*slope+1.5));
        }
        return result;
    }

    private static int gray(int[] p,int w,int h,double x,double y) {
        int c=p[Math.max(0,Math.min(h-1,(int)y))*w+Math.max(0,Math.min(w-1,(int)x))];
        return (77*((c>>16)&255)+150*((c>>8)&255)+29*(c&255))>>8;
    }
}
