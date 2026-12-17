package dev.framepill.lsp;
import java.util.*;

final class Buffer10 {
    static final class Frame {
        final long us;
        final boolean key;
        final byte[] data;
        Frame(long t,boolean k,byte[] d){us=t;key=k;data=d;}
    }
    final ArrayDeque<Frame> frames=new ArrayDeque<>();
    int bytes;
    void add(long t,boolean key,byte[] data){
        if(!frames.isEmpty() && t<=frames.getLast().us)return;
        if(frames.isEmpty() && !key)return;
        frames.add(new Frame(t,key,data));bytes+=data.length;
        if(bytes>24*1024*1024 || t-frames.getFirst().us>14000000L){
            frames.clear();bytes=0;return;
        }
        // ponytail: keep the preceding IDR for lossless remux, typically up to one extra second.
        if(t-frames.getFirst().us>=10000000L){
            Frame keep=frames.getFirst();
            for(Frame f:frames){
                if(f.us>t-10000000L)break;
                if(f.key)keep=f;
            }
            while(frames.getFirst()!=keep)bytes-=frames.remove().data.length;
        }
    }
    static int fps(long previous,long now,long elapsed){
        if(previous<0||now<previous||elapsed<=0)return -1;
        return (int)Math.round((now-previous)*1000.0/elapsed);
    }
    public static void main(String[] args){
        assert fps(100,160,500)==120;
        assert fps(70,5,510)==-1;
        assert fps(100,100,500)==0;
        Buffer10 b=new Buffer10();
        b.add(0,false,new byte[2]);assert b.frames.isEmpty();
        for(int i=0;i<=455;i++)b.add(i*33333L,i%30==0,new byte[2]);
        assert b.frames.getFirst().key && b.frames.getFirst().us==150*33333L;
        assert b.bytes==612;
        System.out.println("Buffer and FPS checks passed");
    }
}
