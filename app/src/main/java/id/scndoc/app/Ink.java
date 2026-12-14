package id.scndoc.app;
final class Ink {
    static int alpha(int c){
        int r=(c>>16)&255,g=(c>>8)&255,b=c&255;
        int darkness=225-Math.min(r,Math.min(g,b));
        return (c>>>24)*Math.min(170,Math.max(0,darkness))/170;
    }
}
