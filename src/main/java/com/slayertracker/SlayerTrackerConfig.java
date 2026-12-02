package com.slayertracker;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup("slayertracker")
public interface SlayerTrackerConfig extends Config {
    String VERSION = "1.1.2";

    @ConfigSection(name="Version " + VERSION,description="Slayer Tracker version.",position=-1,closedByDefault=true)
    String versionSection="version";

    @ConfigSection(name="Kills/hour Timeout",description="Controls when the estimated kill rate pauses.",position=0)
    String rateSection="rateSection";

    @Range(min=1,max=3600)
    @ConfigItem(keyName="killRateTimeout",name="Seconds",description="Pause the estimated kill rate after this many seconds without an estimated kill.",section=rateSection,position=0)
    default int killRateTimeout(){return 300;}
}
