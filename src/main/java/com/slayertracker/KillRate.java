package com.slayertracker;

/** Session-only estimated kills and active time, maintained on the client thread. */
final class KillRate {
    private static final long SECOND=1_000_000_000L;
    private long kills,activeNanos,lastUpdate,lastKill;
    private boolean started,paused;

    void reset(){kills=0;activeNanos=0;lastUpdate=0;lastKill=0;started=false;paused=false;}
    void advance(long now,int timeoutSeconds){
        if(!started||paused)return;
        long timeout=Math.max(1,Math.min(3600,timeoutSeconds))*SECOND;
        long elapsed=Math.max(0,now-lastUpdate);
        long remaining=Math.max(0,timeout-Math.max(0,lastUpdate-lastKill));
        activeNanos+=Math.min(elapsed,remaining);
        lastUpdate=now;
        if(Math.max(0,now-lastKill)>=timeout)paused=true;
    }
    void record(long now,int timeoutSeconds){
        advance(now,timeoutSeconds);
        kills++;started=true;paused=false;lastKill=now;lastUpdate=now;
    }
    void suspend(long now,int timeoutSeconds){advance(now,timeoutSeconds);if(started)paused=true;}
    Long value(){return kills<2||activeNanos<=0?null:Math.round(kills*3600.0*SECOND/activeNanos);}
}
