package com.slayertracker;

import java.util.Collections;
import java.util.List;
import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LedgerTest {
    @Test void pluginInformationTogglesAndStaysOpenAcrossTabs() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(()->{
            TrackerPanel panel=new TrackerPanel(null);
            javax.swing.JButton info=findInfoButton(panel);
            assertNotNull(info);info.doClick();
            javax.swing.JLabel version=findLabel(panel,"Version: "+SlayerTrackerConfig.VERSION);
            assertNotNull(version);assertTrue(version.getParent().getParent().isVisible());
            assertTrue(hasLabel(panel,"Plugins Created By: iDarkenRahl"));
            assertTrue(hasLabel(panel,"- Active Goals"));assertTrue(hasLabel(panel,"- Slayer Tracker"));
            panel.showData(new Ledger.Data(),sample("bears",5,0,0,0,0,0),new Ledger.Stats(),null,1);
            findTab(panel,"Task Log").doClick();assertTrue(version.getParent().getParent().isVisible());
            info.doClick();assertFalse(version.getParent().getParent().isVisible());
        });
    }
    private static javax.swing.JButton findInfoButton(java.awt.Container parent){for(java.awt.Component c:parent.getComponents()){if(c instanceof javax.swing.JButton && "Plugin information".equals(((javax.swing.JButton)c).getToolTipText()))return (javax.swing.JButton)c;if(c instanceof java.awt.Container){javax.swing.JButton found=findInfoButton((java.awt.Container)c);if(found!=null)return found;}}return null;}
    private static javax.swing.JLabel findLabel(java.awt.Container parent,String text){for(java.awt.Component c:parent.getComponents()){if(c instanceof javax.swing.JLabel && text.equals(((javax.swing.JLabel)c).getText()))return (javax.swing.JLabel)c;if(c instanceof java.awt.Container){javax.swing.JLabel found=findLabel((java.awt.Container)c,text);if(found!=null)return found;}}return null;}
    @Test void taskLogSubtabsShowTheirOwnContentAndPreserveSearch() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(()->{
            TrackerPanel panel=new TrackerPanel(null);Ledger.Data data=new Ledger.Data();data.stats("bears");data.stats("wolves");data.history.add(new Ledger.Record("bears","Completed",new Ledger.Stats()));
            panel.showData(data,sample("bears",5,0,0,0,0,0),new Ledger.Stats(),null,1);
            findTab(panel,"Task Log").doClick();javax.swing.JTextField search=findSearch(panel);assertTrue(search.isVisible());search.setText("wolves");assertTrue(hasLabel(panel,"Wolves"));assertFalse(hasLabel(panel,"Bears"));
            findTab(panel,"Recent Tasks").doClick();assertFalse(search.isVisible());assertTrue(hasLabel(panel,"Bears"));assertFalse(hasLabel(panel,"Wolves"));
            findTab(panel,"Log").doClick();assertTrue(search.isVisible());assertEquals("wolves",search.getText());assertTrue(hasLabel(panel,"Wolves"));assertFalse(hasLabel(panel,"Bears"));
        });
    }
    private static javax.swing.JTextField findSearch(java.awt.Container parent){for(java.awt.Component c:parent.getComponents()){if(c instanceof javax.swing.JTextField)return (javax.swing.JTextField)c;if(c instanceof java.awt.Container){javax.swing.JTextField found=findSearch((java.awt.Container)c);if(found!=null)return found;}}return null;}
    @Test void overviewShowsCurrentAssignmentTotalsAndResetsExpansion() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(()->{
            TrackerPanel panel=new TrackerPanel(null);
            Ledger.Data data=new Ledger.Data();Ledger.Stats bears=data.stats("bears");bears.completed=3;bears.kills=1;bears.monsters.put("grizzly bear",1L);
            Ledger.Sample task=sample("bears",10,100,1000,5,0,0);
            panel.showData(data,task,new Ledger.Stats(),null,1);
            assertTrue(hasLabel(panel,"Kills/hour:"));assertTrue(hasLabel(panel,"Kills Left:"));assertTrue(hasLabel(panel,"Slayer XP:"));
            assertTrue(hasLabel(panel,"Tasks Completed: 3"));assertFalse(hasLabel(panel,"Individual Kills"));
            assertEquals("+", findCardButton(panel, "Bears").getText());
            findCardButton(panel,"Bears").doClick();assertTrue(hasLabel(panel,"Grizzly Bear:"));
            assertEquals("−", findCardButton(panel, "Bears").getText());
            findTab(panel,"Task Log").doClick();assertFalse(hasLabel(panel,"Individual Kills"));
            findTab(panel,"Overview").doClick();assertTrue(hasLabel(panel,"Individual Kills"));
            panel.showData(data,sample("wolves",20,100,1000,5,0,0),new Ledger.Stats(),null,1);
            assertFalse(hasLabel(panel,"Individual Kills"));assertTrue(hasLabel(panel,"Tasks Completed: 0"));
            findCardButton(panel,"Wolves").doClick();assertTrue(hasLabel(panel,"No individual kills tracked yet."));
            panel.showData(data,sample("",0,100,1000,5,0,0),new Ledger.Stats(),null,1);
            assertFalse(hasLabel(panel,"No individual kills tracked yet."));assertTrue(hasLabel(panel,"No active assignment."));assertFalse(hasLabel(panel,"Kills/hour:"));assertFalse(hasLabel(panel,"Kills Left:"));
        });
    }
    @Test void overviewUsesMasterStreakAndRefreshesOnlyRate() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            TrackerPanel panel = new TrackerPanel(null);
            Ledger.Data data = new Ledger.Data();
            for (int master : new int[]{7, 10, 3}) {
                Ledger.Sample task = new Ledger.Sample("bears", "bears", 5, 8, 20, 1000, 112, 123, 134, master);
                panel.showData(data, task, new Ledger.Stats(), null, 1, 321L);
                String streak = master == 7 ? "123" : master == 10 ? "134" : "112";
                assertTrue(hasLabel(panel, streak));
                javax.swing.JLabel rate = findLabel(panel, "321");
                panel.showRate(1, 322L);
                assertSame(rate, findLabel(panel, "322"));
                panel.showRate(0, 323L);
                assertEquals("322", rate.getText());
            }
        });
    }

    private static boolean hasLabel(java.awt.Container parent,String text){for(java.awt.Component c:parent.getComponents()){if(c instanceof javax.swing.JLabel && text.equals(((javax.swing.JLabel)c).getText()))return true;if(c instanceof java.awt.Container && hasLabel((java.awt.Container)c,text))return true;}return false;}
    private static javax.swing.JButton findCardButton(java.awt.Container parent,String title){for(java.awt.Component c:parent.getComponents()){if(c instanceof javax.swing.JPanel && hasDirectHeader((javax.swing.JPanel)c,title)){for(java.awt.Component child:((javax.swing.JPanel)c).getComponents())if(child instanceof java.awt.Container){javax.swing.JButton button=findButton((java.awt.Container)child);if(button!=null)return button;}}if(c instanceof java.awt.Container){javax.swing.JButton button=findCardButton((java.awt.Container)c,title);if(button!=null)return button;}}return null;}
    private static boolean hasDirectHeader(javax.swing.JPanel panel,String title){if(!(panel.getLayout() instanceof java.awt.BorderLayout))return false;for(java.awt.Component child:panel.getComponents())if(child instanceof javax.swing.JLabel && title.equals(((javax.swing.JLabel)child).getText()))return true;return false;}
    private static javax.swing.JButton findButton(java.awt.Container parent){for(java.awt.Component c:parent.getComponents()){if(c instanceof javax.swing.JButton)return (javax.swing.JButton)c;if(c instanceof java.awt.Container){javax.swing.JButton button=findButton((java.awt.Container)c);if(button!=null)return button;}}return null;}
    @Test void loggedOutTabsReturnToOverviewAndDisableNavigation() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(()->{
            TrackerPanel panel=new TrackerPanel(null);
            javax.swing.JToggleButton overview=findTab(panel,"Overview");
            javax.swing.JToggleButton monsters=findTab(panel,"Task Log");
            javax.swing.JToggleButton history=findTab(panel,"Recent Tasks");
            javax.swing.JToggleButton log=findTab(panel,"Log");
            assertTrue(overview.isSelected());assertFalse(monsters.isEnabled());assertFalse(history.isEnabled());
            panel.showData(null,null,null,"Loading account",0);
            assertTrue(monsters.isEnabled());assertTrue(history.isEnabled());
            monsters.doClick();assertTrue(monsters.isSelected());assertTrue(log.isSelected());assertTrue(history.getParent().isVisible());
            history.doClick();assertTrue(history.isSelected());overview.doClick();assertFalse(history.getParent().isVisible());monsters.doClick();assertTrue(history.isSelected());
            panel.showData(null,null,null,"Waiting for login",1);
            assertTrue(overview.isSelected());assertFalse(monsters.isEnabled());assertFalse(history.isEnabled());assertTrue(log.isSelected());assertFalse(history.getParent().isVisible());
            history.doClick();assertTrue(overview.isSelected());
        });
    }
    private static javax.swing.JToggleButton findTab(java.awt.Container parent,String name){
        for(java.awt.Component child:parent.getComponents()){
            if(child instanceof javax.swing.JToggleButton && name.equals(((javax.swing.JToggleButton)child).getText()))return (javax.swing.JToggleButton)child;
            if(child instanceof java.awt.Container){javax.swing.JToggleButton found=findTab((java.awt.Container)child,name);if(found!=null)return found;}
        }
        return null;
    }
    private Ledger.Sample sample(String task,int remaining,int points,int xp,int normal,int wild,int mortimer){
        return new Ledger.Sample(task,task,remaining,200,points,xp,normal,wild,mortimer);
    }
    @Test void baselineDoesNotInventHistory(){
        Ledger.Data data=new Ledger.Data();Ledger ledger=new Ledger(data);
        ledger.update(sample("bears",30,900,100_000,30,10,2),Collections.emptyList());
        assertEquals(0,data.earned);assertEquals(0,data.completed);assertTrue(data.tasks.isEmpty());
    }
    @Test void estimatedKillsTrackCandidates(){
        Ledger.Data data=new Ledger.Data();Ledger ledger=new Ledger(data);
        ledger.baseline(sample("abyssal demons",10,100,1000,10,0,0));
        ledger.update(sample("abyssal demons",10,100,1150,10,0,0),List.of("abyssal demon"));
        ledger.update(sample("abyssal demons",8,100,1300,10,0,0),List.of("abyssal demon"));
        assertEquals(2,data.stats("abyssal demons").kills);
        ledger.update(sample("abyssal demons",6,100,1450,10,0,0),List.of("abyssal demon"));
        assertEquals(3,data.stats("abyssal demons").kills);
    }
    @Test void lateStreakCompletesTask(){
        Ledger.Data data=new Ledger.Data();Ledger ledger=new Ledger(data);
        ledger.baseline(sample("dust devils",1,100,1000,5,5,0));
        ledger.update(sample("",0,100,1100,5,5,0),List.of("dust devil"));
        ledger.update(sample("",0,115,1100,5,6,0),Collections.emptyList());
        assertEquals(1,data.completed);assertEquals(1,data.stats("dust devils").completed);assertEquals(15,data.earned);
    }
    @Test void legacyCountsAndSkippedHistoryRemainUnchanged() {
        Gson gson=new Gson();Ledger.Data data=new Ledger.Data();Ledger.Stats stats=data.stats("bears");
        stats.assigned=7;stats.skipped=3;data.history.add(new Ledger.Record("bears","Skipped",new Ledger.Stats()));
        Ledger.Data restored=SlayerTrackerPlugin.decode(gson.toJson(data),gson);Ledger ledger=new Ledger(restored);
        ledger.baseline(sample("bears",30,100,1000,5,0,0));
        ledger.update(sample("wolves",20,70,1000,5,0,0),Collections.emptyList());
        for(int i=0;i<4;i++)ledger.update(sample("",0,70,1000,5,0,0),Collections.emptyList());
        Ledger.Data roundTrip=SlayerTrackerPlugin.decode(gson.toJson(restored),gson);
        assertEquals(7,roundTrip.stats("bears").assigned);assertEquals(3,roundTrip.stats("bears").skipped);
        assertEquals(0,roundTrip.stats("wolves").assigned);assertEquals(0,roundTrip.stats("wolves").skipped);
        assertEquals(1,roundTrip.history.size());assertEquals("Skipped",roundTrip.history.get(0).result);assertEquals(30,roundTrip.spent);
    }
    @Test void currentTaskSurvivesSerializationAndResumes(){
        Gson gson=new Gson();Ledger.Data data=new Ledger.Data();Ledger ledger=new Ledger(data);
        ledger.update(sample("bears",3,100,1000,5,0,0),Collections.emptyList());
        ledger.update(sample("bears",2,100,1100,5,0,0),List.of("bear"));
        Ledger.Data restored=SlayerTrackerPlugin.decode(gson.toJson(data),gson);Ledger next=new Ledger(restored);
        next.update(sample("bears",2,100,1100,5,0,0),Collections.emptyList());
        next.update(sample("bears",1,100,1200,5,0,0),List.of("bear"));
        next.update(sample("",0,115,1300,6,0,0),List.of("bear"));
        assertEquals(3,restored.stats("bears").kills);assertEquals(3,restored.history.get(0).kills);
        assertEquals(1,restored.completed);
    }
    @Test void interruptedTaskChangeKeepsTotalsWithoutHistory(){
        Gson gson=new Gson();Ledger.Data data=new Ledger.Data();Ledger ledger=new Ledger(data);
        ledger.update(sample("bears",10,100,1000,5,0,0),Collections.emptyList());
        ledger.update(sample("bears",9,100,1100,5,0,0),List.of("bear"));
        Ledger.Data restored=SlayerTrackerPlugin.decode(gson.toJson(data),gson);Ledger next=new Ledger(restored);
        next.update(sample("wolves",20,100,1100,5,0,0),Collections.emptyList());
        assertEquals(1,restored.stats("bears").kills);assertTrue(restored.history.isEmpty());
        Ledger again=new Ledger(SlayerTrackerPlugin.decode(gson.toJson(restored),gson));
        again.update(sample("wolves",20,100,1100,5,0,0),Collections.emptyList());
        assertTrue(again.data.history.isEmpty());
    }
    @Test void pendingOutcomeDoesNotCreateHistoryOnRestart(){
        Gson gson=new Gson();Ledger.Data data=new Ledger.Data();Ledger ledger=new Ledger(data);
        ledger.update(sample("bears",2,100,1000,5,0,0),Collections.emptyList());
        ledger.update(sample("",0,100,1100,5,0,0),List.of("bear"));
        Ledger.Data restored=SlayerTrackerPlugin.decode(gson.toJson(data),gson);Ledger next=new Ledger(restored);
        next.update(sample("",0,100,1100,5,0,0),Collections.emptyList());
        assertTrue(restored.history.isEmpty());assertEquals(1,restored.stats("bears").kills);
    }
    @Test void wikiAliases() throws Exception {
        MonsterNames names=new MonsterNames();assertTrue(names.matches("abyssal demons","Abyssal Sire"));assertTrue(names.matches("abyssal demons","Greater abyssal demon"));assertFalse(names.matches("abyssal demons","Goblin"));
    }
    @Test void tzhaarAssignmentMatchesRegularMonsters() throws Exception {
        MonsterNames names=new MonsterNames();
        for(String npc:List.of("TzHaar-Ket","TzHaar-Xil","TzHaar-Mej","TzHaar-Hur","TzTok-Jad","TzKal-Zuk")) assertTrue(names.matches("TzHaar",npc),npc);
        assertFalse(names.matches("TzHaar","Goblin"));
    }
    @Test void metalDragonAssignmentMatchesItsVariants() throws Exception {
        MonsterNames names=new MonsterNames();
        for(String npc:List.of("Bronze dragon","Iron dragon","Steel dragon","Mithril dragon","Adamant dragon","Rune dragon")) assertTrue(names.matches("Metal dragons",npc),npc);
        assertFalse(names.matches("Metal dragons","Green dragon"));
    }
    @Test void spiritualCreaturesAssignmentMatchesItsVariants() throws Exception {
        MonsterNames names=new MonsterNames();
        for(String npc:List.of("Spiritual ranger","Spiritual warrior","Spiritual mage")) assertTrue(names.matches("Spiritual creatures",npc),npc);
        assertFalse(names.matches("Spiritual creatures","Goblin"));
    }
    @Test void revenantAssignmentMatchesItsVariants() throws Exception {
        MonsterNames names=new MonsterNames();
        for(String npc:List.of("Revenant imp","Revenant goblin","Revenant pyrefiend","Revenant hobgoblin","Revenant cyclops","Revenant hellhound","Revenant demon","Revenant ork","Revenant dark beast","Revenant knight","Revenant dragon")) assertTrue(names.matches("Revenants",npc),npc);
        assertFalse(names.matches("Revenants","Goblin"));
        assertFalse(names.matches("Pyrefiends","Revenant pyrefiend"));
    }
    @Test void lizardmenAssignmentMatchesItsVariants() throws Exception {
        MonsterNames names=new MonsterNames();
        for(String npc:List.of("Lizardman","Lizardman brute","Lizardman shaman")) assertTrue(names.matches("Lizardmen",npc),npc);
        assertFalse(names.matches("Lizardmen","Lizard"));
        assertFalse(names.matches("Lizards","Lizardman"));
    }
    @Test void elfAssignmentMatchesVariantsAndOnlyEligibleMourners() throws Exception {
        MonsterNames names=new MonsterNames();
        for(String npc:List.of("Iorwerth archer","Elf archer","Iorwerth warrior","Elf warrior","Reanimated elf")) assertTrue(names.matches("Elves",npc,90),npc);
        assertTrue(names.matches("Elves","Mourner",108));
        assertFalse(names.matches("Elves","Mourner",11));
        assertFalse(names.matches("Elves","Mourner",-1));
        assertFalse(names.matches("Elves","Guard",108));
        assertFalse(names.matches("Goblins","Mourner",108));
    }
    @Test void elfAssignmentMatchesOnlyPrifddinasGuardIds() throws Exception {
        MonsterNames names=new MonsterNames();
        for(int id=9182;id<=9189;id++) assertTrue(names.matches("Elves","Guard",108,id),"NPC "+id);
        assertFalse(names.matches("Elves","Guard",108,9181));
        assertFalse(names.matches("Elves","Guard",108,9190));
        assertFalse(names.matches("Elves","Guard",21,9182));
        assertFalse(names.matches("Elves","Goblin",108,9182));
        assertFalse(names.matches("Goblins","Guard",108,9182));
    }
    @Test void ghostAssignmentMatchesEligibleVariants() throws Exception {
        MonsterNames names=new MonsterNames();
        for(String npc:List.of("Ghost","Tortured soul","Forgotten soul","Death wing","Revenant imp","Revenant goblin","Revenant pyrefiend","Revenant hobgoblin","Revenant cyclops","Revenant hellhound","Revenant demon","Revenant ork","Revenant dark beast","Revenant knight","Revenant dragon","Revenant maledictus")) assertTrue(names.matches("Ghosts",npc),npc);
        assertTrue(names.matches("Revenants","Revenant maledictus"));
        for(String npc:List.of("Banshee","Shade","Ghast","Aberrant spectre")) assertFalse(names.matches("Ghosts",npc),npc);
    }
    @Test void zombieAssignmentMatchesNamedVariants() throws Exception {
        MonsterNames names=new MonsterNames();
        for(String npc:List.of("Zombie","Vorkath","Zombie pirate","Undead cow","Undead chicken","Undead druid","Undead lumberjack","Undead one","Zombie rat","Armoured zombie","Summoned zombie","Undead tree","Slash Bash")) assertTrue(names.matches("Zombies",npc),npc);
        for(String npc:List.of("Zogre","Monkey Zombie","Zombie monkey","Goblin")) assertFalse(names.matches("Zombies",npc),npc);
    }
    @Test void batAndMonkeyAssignmentsMatchNamedVariants() throws Exception {
        MonsterNames names=new MonsterNames();
        assertTrue(names.matches("Bats","Death wing"));
        assertTrue(names.matches("Monkeys","Monkey Zombie"));
        assertFalse(names.matches("Bats","Monkey Zombie"));
        assertFalse(names.matches("Zombies","Monkey Zombie"));
    }
    @Test void birdsAssignmentMatchesDuckAndPenguin() throws Exception {
        MonsterNames names=new MonsterNames();
        assertTrue(names.matches("Birds","Duck"));
        assertTrue(names.matches("Birds","Penguin"));
        assertFalse(names.matches("Birds","Goblin"));
    }
    @Test void spiderOgreAndWolfAssignmentsMatchAdditionalVariants() throws Exception {
        MonsterNames names=new MonsterNames();
        for(String npc:List.of("Giant crypt spider","Fever spider","Ice spider","Spawn of Sarachnis")) assertTrue(names.matches("Spiders",npc),npc);
        for(String npc:List.of("Mogre","Skogre","Zogre","Reanimated ogre")) assertTrue(names.matches("Ogres",npc),npc);
        assertTrue(names.matches("Wolves","White wolf"));
        assertFalse(names.matches("Spiders","White wolf"));
        assertFalse(names.matches("Ogres","Goblin"));
        assertFalse(names.matches("Zombies","Zogre"));
        assertFalse(names.matches("Wolves","Werewolf"));
    }
    @Test void mutatedZygomiteAssignmentMatchesItsMonsterVariants() throws Exception {
        MonsterNames names=new MonsterNames();
        assertTrue(names.matches("mutated zygomites","Zygomite"));
        assertTrue(names.matches("mutated zygomites","Ancient Zygomite"));
        assertFalse(names.matches("mutated zygomites","Goblin"));
    }
    @Test void gargoyleAssignmentsMatchBothGrotesqueGuardians() throws Exception {
        MonsterNames names=new MonsterNames();
        for(String task:List.of("gargoyles","grotesque guardians")) {
            assertTrue(names.matches(task,"Dawn"));
            assertTrue(names.matches(task,"Dusk"));
            assertFalse(names.matches(task,"Goblin"));
        }
        assertTrue(names.matches("gargoyles","Gargoyle"));
        assertTrue(names.matches("gargoyles","Marble gargoyle"));
    }
    @Test void footnotesAndIrregularPluralsMatch() throws Exception {
        MonsterNames names=new MonsterNames();
        assertTrue(names.matches("black dragons","Baby black dragon"));
        assertTrue(names.matches("wolves","Wolf"));assertTrue(names.matches("werewolves","Werewolf"));
        assertTrue(names.matches("dwarves","Dwarf"));assertTrue(names.matches("elves","Elf"));
        assertFalse(names.matches("wolves","Werewolf"));
    }
    @Test void invalidBackupRejected(){Ledger.Data data=new Ledger.Data();data.earned=-1;assertThrows(IllegalArgumentException.class,data::validate);}
    @Test void incompleteBackupIsRejected(){
        Gson gson=new Gson();
        assertThrows(RuntimeException.class,()->SlayerTrackerPlugin.decode("{}",gson));
        String partial=gson.toJson(new Ledger.Data()).replace("\"history\":[]", "\"history\":[{}]");
        assertThrows(RuntimeException.class,()->SlayerTrackerPlugin.decode(partial,gson));
        assertDoesNotThrow(()->SlayerTrackerPlugin.decode(gson.toJson(new Ledger.Data()),gson));
    }
    @Test void malformedProgressIsRejected(){
        Gson gson=new Gson();String json=gson.toJson(new Ledger.Data());
        String invalid=json.substring(0,json.length()-1)+",\"current\":{\"key\":\"bears\"}}";
        assertThrows(RuntimeException.class,()->SlayerTrackerPlugin.decode(invalid,gson));
    }
}
