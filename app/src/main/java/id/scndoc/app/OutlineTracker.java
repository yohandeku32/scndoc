package id.scndoc.app;

// UI-thread tracker. Never feed predicted or held coordinates into the shutter.
final class OutlineTracker {
    private static final long EXPIRE_MS=420;
    private static final float JUMP=.04f, STILL=.006f;
    private float[] locked,previous,older,pending;
    private long seen,pendingAt;
    float[] observation;

    void reset(){
        locked=previous=older=pending=observation=null;
        seen=pendingAt=0;
    }

    private static float distance(float[] a,float[] b){
        float max=0;
        for(int i=0;i<8;i++)max=Math.max(max,Math.abs(a[i]-b[i]));
        return max;
    }

    // Near a diagonal, the detector can choose a different first corner.
    private static float[] align(float[] raw,float[] ref){
        if(ref==null)return raw.clone();
        float[] result=new float[8];
        double best=Double.MAX_VALUE;
        for(int shift=0;shift<8;shift+=2){
            double cost=0;
            for(int i=0;i<8;i++){
                double delta=raw[(i+shift)%8]-ref[i];
                cost+=delta*delta;
            }
            if(cost<best){
                best=cost;
                for(int i=0;i<8;i++)result[i]=raw[(i+shift)%8];
            }
        }
        return result;
    }

    float[] update(float[] raw,long now){
        observation=null;
        if(locked!=null&&now-seen>EXPIRE_MS)reset();
        if(raw==null||!Paper.valid(raw)){
            pending=null;
            return locked;
        }
        float[] q=align(raw,locked!=null?locked:pending);
        if(locked==null||distance(q,locked)>JUMP){
            if(pending==null||now-pendingAt>320||distance(q,pending)>.032f){
                pending=q;pendingAt=now;
                return locked;
            }
            locked=new float[8];
            for(int i=0;i<8;i++)locked[i]=(pending[i]+q[i])*.5f;
            older=pending;previous=q;
        }else{
            float[] next=locked.clone();
            for(int i=0;i<8;i++){
                float a=older[i],b=previous[i],c=q[i];
                float median=Math.max(Math.min(a,b),Math.min(Math.max(a,b),c));
                float delta=median-locked[i];
                if(Math.abs(delta)>STILL)
                    next[i]+=delta*(Math.abs(delta)>.018f?.82f:.48f);
            }
            if(Paper.valid(next))locked=next;
            older=previous;previous=q;
        }
        pending=null;seen=now;observation=q;
        return locked;
    }
}
