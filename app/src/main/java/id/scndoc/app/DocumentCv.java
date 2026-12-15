package id.scndoc.app;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;
import java.util.ArrayList;
import java.util.List;

// Analysis stays in grayscale. Only the final transform touches the RGBA image.
final class DocumentCv {
    private static final class Match {
        double score;
        float[] corners;
    }

    static float[] detect(int[] y,int w,int h){
        if(Math.min(w,h)<48)return null;
        byte[] bytes=new byte[w*h];
        for(int i=0;i<bytes.length;i++)bytes[i]=(byte)y[i];
        Mat gray=new Mat(h,w,CvType.CV_8UC1),blur=new Mat(),edges=new Mat();
        int kernel=Math.min(w,h)>550?5:3;
        Mat close=Imgproc.getStructuringElement(Imgproc.MORPH_RECT,new Size(kernel,kernel));
        try{
            gray.put(0,0,bytes);
            Imgproc.GaussianBlur(gray,blur,new Size(5,5),1.1);
            Match best=new Match();
            // A low threshold also picks up the paper shadow on pale desks.
            for(int high:new int[]{64,18}){
                Imgproc.Canny(blur,edges,high*.38,high);
                Imgproc.morphologyEx(edges,edges,Imgproc.MORPH_CLOSE,close);
                candidates(edges,y,w,h,best);
                if(best.score>.62)break;
            }
            return best.corners;
        }finally{close.release();gray.release();blur.release();edges.release();}
    }

    private static void candidates(Mat edges,int[] y,int w,int h,Match best){
        List<MatOfPoint> contours=new ArrayList<>();
        Mat tree=new Mat();
        MatOfPoint2f poly=new MatOfPoint2f(),curve=new MatOfPoint2f();
        try{
            Imgproc.findContours(edges,contours,tree,Imgproc.RETR_LIST,Imgproc.CHAIN_APPROX_SIMPLE);
            for(MatOfPoint contour:contours){
                if(contour.rows()<4||Math.abs(Imgproc.contourArea(contour))<w*h*.10)continue;
                contour.convertTo(curve,CvType.CV_32F);
                double length=Imgproc.arcLength(curve,true);
                for(double tolerance:new double[]{.012,.023,.038}){
                    Imgproc.approxPolyDP(curve,poly,length*tolerance,true);
                    if(poly.rows()<4)break;
                    if(poly.rows()!=4)continue;
                    evaluate(poly.toArray(),y,w,h,best);
                    break;
                }
            }
        }finally{
            for(MatOfPoint c:contours)c.release();
            tree.release();curve.release();poly.release();
        }
    }

    private static void evaluate(Point[] p,int[] y,int w,int h,Match best){
        int start=0;
        double area=0;
        for(int i=0;i<4;i++){
            Point a=p[i],b=p[(i+1)%4];
            area+=a.x*b.y-a.y*b.x;
            if(a.x+a.y<p[start].x+p[start].y)start=i;
        }
        double fraction=Math.abs(area)/(2*w*h);
        if(fraction<.11||fraction>.985)return;
        float[] q=new float[8];
        for(int i=0;i<4;i++){
            Point a=p[(start+(area>0?i:4-i))%4];
            q[2*i]=(float)((a.x+.5)/w);q[2*i+1]=(float)((a.y+.5)/h);
        }
        if(!Paper.valid(q))return;
        int distance=Math.max(3,Math.min(w,h)/100);
        double worst=0,support=0;
        for(int i=0;i<8;i+=2){
            int j=(i+2)%8,k=(i+6)%8;
            double dx=(q[j]-q[i])*w,dy=(q[j+1]-q[i+1])*h;
            double bx=(q[k]-q[i])*w,by=(q[k+1]-q[i+1])*h;
            double len=Math.hypot(dx,dy);
            if(len<Math.min(w,h)*.18)return;
            worst=Math.max(worst,Math.abs(dx*bx+dy*by)/(len*Math.hypot(bx,by)));
            if(worst>.82)return;
            int seen=0,consistent=0;
            double nx=-dy*distance/len,ny=dx*distance/len;
            for(int s=1;s<=24;s++){
                double x=q[i]*w+dx*s/25,y0=q[i+1]*h+dy*s/25;
                int ix=(int)(x+nx),iy=(int)(y0+ny),ox=(int)(x-nx),oy=(int)(y0-ny);
                if(Math.min(ix,ox)<0||Math.min(iy,oy)<0||Math.max(ix,ox)>=w||Math.max(iy,oy)>=h)continue;
                seen++;
                if(Math.abs(y[iy*w+ix]-y[oy*w+ox])>=6)consistent++;
            }
            if(seen<10||consistent<seen*.4)return;
            support+=consistent/(4.0*seen);
        }
        double score=fraction*(.65+.35*support)*(1-.25*worst);
        if(score>best.score){best.score=score;best.corners=q;}
    }

    static void warp(Mat input,Mat out,float[] src,int width,int height,int left,int top,int right,int bottom){
        // Coordinates from the Android crop frame denote boundaries, not pixel centers.
        Point[] points=new Point[4];
        for(int i=0;i<4;i++)points[i]=new Point(src[2*i]-.5,src[2*i+1]-.5);
        MatOfPoint2f from=new MatOfPoint2f(points);
        double x=-left-.5,y=-top-.5,r=width+right-.5,b=height+bottom-.5;
        MatOfPoint2f to=new MatOfPoint2f(new Point(x,y),new Point(r,y),new Point(r,b),new Point(x,b));
        Mat transform=null;
        try{
            transform=Imgproc.getPerspectiveTransform(from,to);
            Imgproc.warpPerspective(input,out,transform,new Size(width,height),
                Imgproc.INTER_CUBIC,Core.BORDER_REPLICATE);
        }finally{
            if(transform!=null)transform.release();
            from.release();to.release();
        }
    }
}
