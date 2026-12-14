package id.scndoc.app;

import java.io.File;
import java.util.*;

final class Edits {
    static final class State {
        final List<File> pages;
        final int index;
        final Map<String,Integer> values;
        State(List<File> pages,int index,Map<String,Integer> values){
            this.pages=new ArrayList<>(pages);
            this.index=index;
            this.values=new HashMap<>(values);
        }
    }
    private final Deque<State> past=new ArrayDeque<>(),future=new ArrayDeque<>();
    private final Set<File> tracked=new HashSet<>();
    boolean canUndo(){return !past.isEmpty();}
    boolean canRedo(){return !future.isEmpty();}
    void save(State state){
        tracked.addAll(state.pages);
        future.clear();
        past.push(state);
        if(past.size()>25)past.removeLast();
    }
    State step(State current,boolean redo){
        Deque<State> from=redo?future:past;
        if(from.isEmpty())return null;
        tracked.addAll(current.pages);
        (redo?past:future).push(current);
        return from.pop();
    }
    List<File> unused(List<File> current,boolean end){
        if(end){past.clear();future.clear();}
        Set<File> discard=new HashSet<>(tracked);
        discard.removeAll(current);
        for(State s:past)discard.removeAll(s.pages);
        for(State s:future)discard.removeAll(s.pages);
        tracked.removeAll(discard);
        if(end)tracked.clear();
        return new ArrayList<>(discard);
    }
}
