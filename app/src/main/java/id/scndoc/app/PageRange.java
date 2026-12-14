package id.scndoc.app;
import java.util.*;

final class PageRange {
    static List<Integer> parse(String text,int count){
        if(count<1)throw new IllegalArgumentException();
        Set<Integer> selected=new LinkedHashSet<>();
        String cleaned=text.trim();
        if(cleaned.isEmpty())cleaned="1-"+count;
        for(String token:cleaned.split(",",-1)){
            String[] parts=token.trim().split("-",-1);
            if(parts.length>2)throw new IllegalArgumentException();
            int start=Integer.parseInt(parts[0].trim());
            int end=parts.length==1?start:Integer.parseInt(parts[1].trim());
            if(start<1||end>count||start>end)throw new IllegalArgumentException();
            for(int i=start;i<=end;i++)selected.add(i-1);
        }
        return new ArrayList<>(selected);
    }
}
