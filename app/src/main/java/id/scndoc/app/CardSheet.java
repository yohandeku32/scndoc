package id.scndoc.app;

final class CardSheet {
    static int[] bounds(int width,int height,int side,int count,int sourceW,int sourceH){
        // Fit the image inside an ID-1 area on A4 without stretching it.
        double scale=Math.min(width*85.6/210/sourceW,height*53.98/297/sourceH);
        int w=(int)Math.round(sourceW*scale),h=(int)Math.round(sourceH*scale);
        int cx=width/2,cy=height/2;
        if(count==2)cy+=(side==0?-1:1)*(int)Math.round(height*32/297.0);
        return new int[]{cx-w/2,cy-h/2,cx-w/2+w,cy-h/2+h};
    }
}
