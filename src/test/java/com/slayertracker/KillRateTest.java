package com.slayertracker;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class KillRateTest {
    private static final long S=1_000_000_000L;

    @Test void countsEstimatedKillsOverActiveTimeAndPauses(){
        KillRate rate=new KillRate();
        assertNull(rate.value());rate.record(0,300);rate.advance(10*S,300);assertNull(rate.value());
        rate.record(60*S,300);assertEquals(120L,rate.value());
        rate.advance(160*S,300);assertEquals(45L,rate.value());
        rate.advance(500*S,300);assertEquals(20L,rate.value());
        rate.advance(900*S,300);assertEquals(20L,rate.value());
        rate.record(900*S,300);assertEquals(30L,rate.value());
        rate.advance(960*S,300);assertEquals(26L,rate.value());
    }
    @Test void timeoutChangesApplyWithoutResettingKills(){
        KillRate rate=new KillRate();rate.record(0,300);rate.record(10*S,300);
        rate.advance(20*S,30);assertEquals(360L,rate.value());
        rate.advance(60*S,30);assertEquals(180L,rate.value());
        rate.record(100*S,30);assertEquals(270L,rate.value());
        rate.advance(110*S,60);assertEquals(216L,rate.value());
        rate.reset();assertNull(rate.value());
    }
    @Test void defaultTimeoutIsFiveMinutes(){assertEquals(300,new SlayerTrackerConfig(){}.killRateTimeout());}
    @Test void unavailableDataSuspendsUntilAnotherKill(){KillRate rate=new KillRate();rate.record(0,300);rate.record(60*S,300);rate.suspend(90*S,300);rate.advance(500*S,300);assertEquals(80L,rate.value());rate.record(500*S,300);rate.advance(590*S,300);assertEquals(60L,rate.value());}
}
