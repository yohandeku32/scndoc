package id.scndoc.app;

final class ScanQuality {
    static final String PREFS="smart_camera", KEY="quality";
    static final String[] LABELS={"Low","SD","HD","Ultra HD"};
    static final int[] EDGES={960,1600,3000,3840};
    static int index(int saved,int previous){
        if(saved>=0&&saved<EDGES.length)return saved;
        return previous==0?1:2;
    }
    static float scale(int w,int h,int selected){
        return Math.min(1f,EDGES[selected]/(float)Math.max(w,h));
    }
}
