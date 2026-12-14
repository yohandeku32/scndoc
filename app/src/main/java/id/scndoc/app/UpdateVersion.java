package id.scndoc.app;

final class UpdateVersion {
    static int code(String tag){
        if(!tag.matches("v[0-9]+([.][0-9]+)+-[0-9]{1,9}"))return -1;
        return Integer.parseInt(tag.substring(tag.lastIndexOf('-')+1));
    }
}
