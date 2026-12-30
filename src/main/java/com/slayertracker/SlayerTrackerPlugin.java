package com.slayertracker;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import javax.inject.Inject;
import javax.swing.*;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.SkillIconManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;

@PluginDescriptor(name="Slayer Tracker", description="Track Slayer points, assignments and monster kills in a sidebar", tags={"slayer","task","tasks","statistics","tracker","history","log","streak","xp","kills","points"})
public class SlayerTrackerPlugin extends Plugin {
    private static final String GROUP="slayertracker", KEY="ledgerV1";
    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private ConfigManager configManager;
    @Inject private ClientToolbar clientToolbar;
    @Inject private Gson gson;
    @Inject private SkillIconManager skillIcons;
    @Inject private SlayerTrackerConfig config;
    private TrackerPanel panel;
    private NavigationButton nav;
    private MonsterNames names;
    private Ledger ledger;
    private String profile;
    private long account;
    private volatile boolean running;
    private int warmup;
    private final KillEvidence evidence=new KillEvidence();
    private final KillRate killRate=new KillRate();
    private Long lastRate;
    private final Set<NPC> dead=Collections.newSetFromMap(new IdentityHashMap<>());
    private long generation;
    private String fault;
    private boolean waitingForTask;
    private String savedSnapshot;
    private static final String BACKUP_KEY = "ledgerV1BeforeHistoryLimit";
    private boolean backupBeforeSave;
    @Provides SlayerTrackerConfig getConfig(ConfigManager manager){return manager.getConfig(SlayerTrackerConfig.class);}
    @Override protected void startUp() throws Exception {
        names=new MonsterNames(); running=true;
        panel=new TrackerPanel(new ImageIcon(skillIcons.getSkillImage(Skill.SLAYER))); nav=NavigationButton.builder().tooltip("Slayer Tracker").icon(icon()).priority(8).panel(panel).build();
        clientToolbar.addNavigation(nav);
    }
    @Override protected void shutDown(){running=false; clientToolbar.removeNavigation(nav); clientThread.invoke(this::clear);}
    private static BufferedImage icon(){BufferedImage source=ImageUtil.loadImageResource(SlayerTrackerPlugin.class,"icon.png");BufferedImage image=new BufferedImage(24,24,BufferedImage.TYPE_INT_ARGB);Graphics2D graphics=image.createGraphics();try{graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);double scale=Math.min(24.0/source.getWidth(),24.0/source.getHeight());int width=(int)Math.round(source.getWidth()*scale),height=(int)Math.round(source.getHeight()*scale);graphics.drawImage(source,(24-width)/2,(24-height)/2,width,height,null);}finally{graphics.dispose();}return image;}
    private boolean ready(){return running && ledger!=null && fault==null && warmup==0 && client.getGameState()==GameState.LOGGED_IN && Objects.equals(profile,configManager.getRSProfileKey()) && account==client.getAccountHash();}
    private void clear(){ledger=null;profile=null;fault=null;savedSnapshot=null;backupBeforeSave=false;waitingForTask=false;warmup=0;generation++;evidence.clear();killRate.reset();lastRate=null;dead.clear();}
    @Subscribe public void onRuneScapeProfileChanged(RuneScapeProfileChanged e){clientThread.invoke(()->{if(profile!=null&&!Objects.equals(profile,configManager.getRSProfileKey())){clear();publish("Waiting for account profile");}});}
    @Subscribe public void onGameStateChanged(GameStateChanged e){if(e.getGameState()==GameState.LOGIN_SCREEN || e.getGameState()==GameState.HOPPING || e.getGameState()==GameState.LOGGING_IN){clear();publish("Waiting for login");} else if(e.getGameState()==GameState.LOADING){evidence.clear();killRate.suspend(System.nanoTime(),config.killRateTimeout());dead.clear();}}
    @Subscribe public void onGameTick(GameTick e){
        if(!running||client.getGameState()!=GameState.LOGGED_IN)return;
        String key=configManager.getRSProfileKey();long hash=client.getAccountHash();if(key==null||hash==-1||hash==0){clear();publish("Waiting for account profile");return;}
        if (!Objects.equals(profile, key) || account != hash) {
            clear();
            profile = key;
            account = hash;
            warmup = 3;
            try {
                savedSnapshot = configManager.getRSProfileConfiguration(GROUP, KEY);
                Ledger.Data data = savedSnapshot == null ? new Ledger.Data() : decode(savedSnapshot, gson);
                backupBeforeSave = data.trimHistory();
                ledger = new Ledger(data);
            } catch (RuntimeException ex) {
                fault = "Saved data invalid — tracking stopped";
            }
        }
        if(fault!=null){publish(fault);return;}
        if(warmup>0){warmup--;if(warmup>0){publish("Loading account");return;}}
        try {
            Ledger.Sample s=sample();
            if(s==null){evidence.clear();killRate.suspend(System.nanoTime(),config.killRateTimeout());dead.clear();waitingForTask=true;publish("Waiting for Slayer task data");return;}
            if(waitingForTask){Ledger.Sample previous=ledger.previous;if(previous==null||!previous.active()||!s.active()||!previous.key.equals(s.key)||!previous.name.equals(s.name)){killRate.reset();lastRate=null;}boolean changed=ledger.baseline(s);evidence.clear();dead.clear();waitingForTask=false;if(changed)save();publish(null);return;}
            Ledger.Sample old=ledger.previous;
            List<String> candidates=evidence.sample(old,s);long now=System.nanoTime();int timeout=config.killRateTimeout();
            boolean changedTask = old != null && old.active() && (!old.sameTask(s) || s.completionsSince(old) > 0);
            if (changedTask) {
                killRate.reset();
            } else if (s.active() && old != null && old.active()) {
                killRate.advance(now, timeout);
                for (String ignored : candidates) killRate.record(now, timeout);
            }
            boolean dirty = ledger.update(s, candidates);
            if (changedTask) dead.clear();
            if (dirty) save();

            Long rate = killRate.value();
            boolean rateChanged = !Objects.equals(lastRate, rate);
            lastRate = rate;
            if (dirty || old == null || !old.key.equals(s.key) || old.remaining != s.remaining
                || old.total != s.total || old.points != s.points || old.streak() != s.streak()) {
                publish(null);
            } else if (rateChanged) {
                publishRate(rate);
            }
        } catch(RuntimeException ex){fault="Tracking stopped — unable to read or save data";publish(fault);}
    }
    private Ledger.Sample sample(){
        int remaining=client.getVarpValue(VarPlayerID.SLAYER_COUNT), id=client.getVarpValue(VarPlayerID.SLAYER_TARGET), area=client.getVarpValue(VarPlayerID.SLAYER_AREA), boss=client.getVarbitValue(VarbitID.SLAYER_TARGET_BOSSID);
        String name="";if(remaining>0){
            List<Integer> rows=id==98?client.getDBRowsByValue(DBTableID.SlayerTaskSublist.ID,DBTableID.SlayerTaskSublist.COL_TASK_SUBTABLE_ID,0,boss):client.getDBRowsByValue(DBTableID.SlayerTask.ID,DBTableID.SlayerTask.COL_ID,0,id);
            if(rows==null || rows.isEmpty())return null;
            int row=id==98?(Integer)client.getDBTableField(rows.get(0),DBTableID.SlayerTaskSublist.COL_TASK,0)[0]:rows.get(0);
            name=MonsterNames.normal((String)client.getDBTableField(row,DBTableID.SlayerTask.COL_NAME_UPPERCASE,0)[0]);
        }
        int total=client.getVarpValue(VarPlayerID.SLAYER_COUNT_ORIGINAL);
        if(client.getVarbitValue(VarbitID.SLAYER_MODIFIER_ID)==2)total+=(client.getVarbitValue(VarbitID.SLAYER_MODIFIER_NEGATIVE)==1?-1:1)*client.getVarbitValue(VarbitID.SLAYER_MODIFIER_VALUE);
        return new Ledger.Sample(id+":"+area+":"+(id==98?boss:0),name,Math.max(0,remaining),Math.max(0,total),client.getVarbitValue(VarbitID.SLAYER_POINTS),client.getSkillExperience(Skill.SLAYER),client.getVarbitValue(VarbitID.SLAYER_TASKS_COMPLETED),client.getVarbitValue(VarbitID.SLAYER_WILDERNESS_TASKS_COMPLETED),client.getVarpValue(VarPlayerID.SLAYER_MORTIMER_TASKS_COMPLETED),client.getVarbitValue(VarbitID.SLAYER_MASTER));
    }
    @Subscribe public void onHitsplatApplied(HitsplatApplied e) {
        if (ready() && ledger.previous != null && ledger.previous.active() && e.getActor() instanceof NPC
            && e.getHitsplat().isMine() && e.getHitsplat().getAmount() > 0)
            evidence.damage(e.getActor());
    }

    @Subscribe public void onActorDeath(ActorDeath e) {
        if (!ready() || !(e.getActor() instanceof NPC)) return;
        Ledger.Sample task = ledger.evidenceTask();
        if (task == null) return;
        NPC npc = (NPC) e.getActor();
        String name = MonsterNames.normal(npc.getName());
        if (dead.add(npc) && names.matches(task.name, name, npc.getCombatLevel(), npc.getId()))
            evidence.death(npc, name, task.key);
    }

    @Subscribe public void onNpcDespawned(NpcDespawned e) {
        evidence.despawn(e.getNpc());
        dead.remove(e.getNpc());
    }

    static Ledger.Data decode(String json, Gson gson) {
        return LedgerJson.decode(json, gson);
    }

    private void verifySnapshot() {
        if (!ready() || !Objects.equals(savedSnapshot, configManager.getRSProfileConfiguration(GROUP, KEY)))
            throw new IllegalStateException("Account or saved data changed");
    }

    private void save() {
        verifySnapshot();
        if (backupBeforeSave) {
            String backup = configManager.getRSProfileConfiguration(GROUP, BACKUP_KEY);
            if (backup == null) {
                verifySnapshot();
                configManager.setRSProfileConfiguration(GROUP, BACKUP_KEY, savedSnapshot);
                backup = configManager.getRSProfileConfiguration(GROUP, BACKUP_KEY);
            }
            if (!savedSnapshot.equals(backup)) throw new IllegalStateException("Could not preserve old history");
            backupBeforeSave = false;
        }
        String json = gson.toJson(ledger.data);
        verifySnapshot();
        configManager.setRSProfileConfiguration(GROUP, KEY, json);
        savedSnapshot = json;
    }

    private void publishRate(Long rate) {
        TrackerPanel target = panel;
        long token = generation;
        SwingUtilities.invokeLater(() -> {
            if (running && target != null && panel == target) target.showRate(token, rate);
        });
    }

    private void publish(String message) {
        TrackerPanel target = panel;
        if (target == null || !running) return;
        long token = generation;
        Ledger.Data data = message == null && ledger != null ? ledger.data.sidebarCopy() : null;
        Ledger.Sample sample = data == null ? null : ledger.previous;
        Ledger.Stats active = data == null ? null : ledger.active.copy();
        Long rate = data == null ? null : killRate.value();
        SwingUtilities.invokeLater(() -> {
            if (running && panel == target) target.showData(data, sample, active, message, token, rate);
        });
    }
}
