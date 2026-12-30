package com.slayertracker;
import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentListener;
import javax.swing.event.DocumentEvent;
import javax.swing.plaf.basic.BasicProgressBarUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.FontManager;

final class TrackerPanel extends PluginPanel {
    private static final Color BG=new Color(35,32,28), CARD=new Color(48,43,36), GOLD=new Color(255,214,122), TEXT=Color.WHITE, MUTED=new Color(232,225,213), LINE=new Color(81,72,58);
    private static final String KILL_TOOLTIP="Estimated kills; counts may be incomplete or inaccurate.";
    private final Icon slayerIcon;
    private final JPanel cards=new JPanel();
    private final JPanel logControls=new JPanel();
    private final JTextField search=new SearchField();
    private final Component searchGap=Box.createVerticalStrut(8);
    private final Map<String,JToggleButton> tabs=new LinkedHashMap<>();
    private final Map<String,JToggleButton> subTabs=new LinkedHashMap<>();
    private final JPanel subTabBar=new JPanel(new GridLayout(1,2,4,0));
    private String selectedTab="Overview";
    private String selectedSubTab="Log";
    private final JComboBox<String> sort=new JComboBox<>(new String[]{"Kills","Tasks","Points","Name"});
    private final JLabel sortLabel=label("Sort By",MUTED,false);
    private final Set<String> expanded=new HashSet<>();
    private Ledger.Data data;private Ledger.Sample sample;private Ledger.Stats active;private Long killRate;private String status;private long token=-1;private JLabel rateValue;
    TrackerPanel(Icon slayerIcon){
        super(false);this.slayerIcon=slayerIcon;setLayout(new BorderLayout());setBackground(BG);
        JPanel top=new JPanel();top.setBackground(BG);top.setBorder(new EmptyBorder(8,7,4,7));top.setLayout(new BoxLayout(top,BoxLayout.Y_AXIS));JPanel information=informationCard();top.add(createTitleBar(information));top.add(information);top.add(Box.createVerticalStrut(6));top.add(createTabs());top.add(createSubTabs());logControls.setOpaque(false);logControls.setLayout(new BoxLayout(logControls,BoxLayout.Y_AXIS));logControls.setBorder(new EmptyBorder(0,7,0,7));logControls.setAlignmentX(Component.CENTER_ALIGNMENT);top.add(logControls);search.setToolTipText("Search log");sortLabel.setLabelFor(sort);sortLabel.setHorizontalAlignment(SwingConstants.CENTER);sortLabel.setBorder(new EmptyBorder(5,0,0,0));sortLabel.setAlignmentX(Component.CENTER_ALIGNMENT);sortLabel.setMaximumSize(new Dimension(Integer.MAX_VALUE,sortLabel.getPreferredSize().height));logControls.add(sortLabel);logControls.add(sort);logControls.add(searchGap);logControls.add(search);
        add(top,BorderLayout.NORTH);
        cards.setLayout(new BoxLayout(cards,BoxLayout.Y_AXIS));cards.setBackground(BG);cards.setBorder(new EmptyBorder(10,7,12,7));JScrollPane scroll=new JScrollPane(cards);scroll.setBorder(null);scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);scroll.getViewport().setBackground(BG);scroll.getVerticalScrollBar().setUI(new TrackerScrollBarUI());scroll.getVerticalScrollBar().setPreferredSize(new Dimension(8,0));scroll.getVerticalScrollBar().setUnitIncrement(16);add(scroll,BorderLayout.CENTER);
        search.setBackground(CARD);search.setForeground(TEXT);search.setCaretColor(TEXT);sort.setBackground(CARD);sort.setForeground(TEXT);sort.setRenderer(new DefaultListCellRenderer(){@Override public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus){Component c=super.getListCellRendererComponent(list,value,index,selected,focus);c.setBackground(selected&&index>=0?LINE:CARD);c.setForeground(TEXT);return c;}});
        applyControlFonts(top);
        sort.addActionListener(e->render());search.getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){render();}public void removeUpdate(DocumentEvent e){render();}public void changedUpdate(DocumentEvent e){render();}});
        status="Waiting for login";render();
    }
    private JPanel createTitleBar(JPanel information){
        JPanel bar=new JPanel(new BorderLayout());bar.setOpaque(false);bar.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel title=label("Slayer Tracker",GOLD,true);title.setIcon(titleIcon());title.setIconTextGap(8);title.setHorizontalAlignment(SwingConstants.CENTER);
        JButton info=new JButton("i"){@Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();try{g.setColor(new Color(29,27,24));g.fillRect(0,0,getWidth(),getHeight());}finally{g.dispose();}super.paintComponent(graphics);}};info.setFont(FontManager.getRunescapeFont());info.setForeground(TEXT);info.setContentAreaFilled(false);info.setFocusPainted(false);info.setBorder(BorderFactory.createLineBorder(new Color(18,16,14)));info.setMargin(new Insets(0,5,0,5));info.setPreferredSize(new Dimension(19,20));info.setToolTipText("Plugin information");info.getAccessibleContext().setAccessibleName("Plugin information");
        info.addActionListener(e->{information.setVisible(!information.isVisible());information.getParent().revalidate();information.getParent().repaint();});
        bar.add(Box.createHorizontalStrut(19),BorderLayout.WEST);bar.add(title,BorderLayout.CENTER);bar.add(info,BorderLayout.EAST);bar.setMaximumSize(new Dimension(Integer.MAX_VALUE,Math.max(20,title.getPreferredSize().height)));return bar;
    }
    private JPanel informationCard(){
        JPanel info=card();info.setBorder(new EmptyBorder(8,7,8,7));info.setAlignmentX(Component.CENTER_ALIGNMENT);
        info.add(label("Version: "+SlayerTrackerConfig.VERSION,MUTED,false));info.add(Box.createVerticalStrut(6));
        info.add(label("Plugins Created By: iDarkenRahl",MUTED,false));info.add(label("- Active Goals",MUTED,false));info.add(label("- Slayer Tracker",MUTED,false));
        info.setMaximumSize(new Dimension(Integer.MAX_VALUE,info.getPreferredSize().height));JPanel block=new JPanel();block.setLayout(new BoxLayout(block,BoxLayout.Y_AXIS));block.setOpaque(false);block.setAlignmentX(Component.CENTER_ALIGNMENT);block.add(Box.createVerticalStrut(6));block.add(info);block.setMaximumSize(new Dimension(Integer.MAX_VALUE,info.getPreferredSize().height+6));block.setVisible(false);return block;
    }
    private JPanel createTabs(){JPanel bar=new JPanel(new GridLayout(1,2,4,0));bar.setOpaque(false);bar.setAlignmentX(Component.CENTER_ALIGNMENT);ButtonGroup group=new ButtonGroup();for(String name:new String[]{"Overview","Task Log"}){JToggleButton button=new TrackerTabButton(name);button.setFont(FontManager.getRunescapeFont());button.setSelected(name.equals(selectedTab));button.addActionListener(e->{selectedTab=name;render();});group.add(button);tabs.put(name,button);bar.add(button);}bar.setMaximumSize(new Dimension(Integer.MAX_VALUE,bar.getPreferredSize().height));return bar;}
    private JPanel createSubTabs(){subTabBar.setOpaque(false);subTabBar.setAlignmentX(Component.CENTER_ALIGNMENT);subTabBar.setBorder(new EmptyBorder(10,7,1,7));ButtonGroup group=new ButtonGroup();for(String name:new String[]{"Log","Recent Tasks"}){JToggleButton button=new TrackerTabButton(name);button.setBorder(new EmptyBorder(3,4,3,4));button.setSelected(name.equals(selectedSubTab));button.addActionListener(e->{selectedSubTab=name;render();});group.add(button);subTabs.put(name,button);subTabBar.add(button);}subTabBar.setMaximumSize(new Dimension(Integer.MAX_VALUE,subTabBar.getPreferredSize().height));return subTabBar;}
    private static final class TrackerTabButton extends JToggleButton {
        private static final Color TAB_IDLE=new Color(73,59,42), TAB_HOVER=new Color(87,70,48), TAB_BORDER=new Color(104,85,57);
        TrackerTabButton(String text){super(text);setBorder(new EmptyBorder(5,6,5,6));setBorderPainted(false);setContentAreaFilled(false);setFocusPainted(false);setOpaque(false);setRolloverEnabled(true);setForeground(MUTED);getModel().addChangeListener(e->{setForeground(!isEnabled()?TAB_BORDER:isSelected()?GOLD:MUTED);repaint();});}
        @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();try{ButtonModel model=getModel();g.setColor(model.isSelected()?TAB_IDLE:model.isEnabled()&&model.isRollover()?TAB_HOVER:TAB_IDLE);g.fillRect(0,0,getWidth(),getHeight());g.setColor(TAB_BORDER);g.drawRect(0,0,getWidth()-1,getHeight()-1);if(model.isSelected()){g.setColor(GOLD);g.fillRect(1,getHeight()-2,Math.max(0,getWidth()-2),1);}}finally{g.dispose();}super.paintComponent(graphics);}
    }
    void showData(Ledger.Data d,Ledger.Sample s,Ledger.Stats active,String msg,long token){showData(d,s,active,msg,token,null);}
    void showData(Ledger.Data data, Ledger.Sample sample, Ledger.Stats active, String message, long token, Long rate) {
        if (token < this.token) return;
        if (this.token != token) expanded.clear();
        else if (message != null && message.equals(status)) return;

        if (this.sample == null || sample == null || !this.sample.sameTask(sample))
            expanded.remove("@overviewMonster");
        this.token = token;
        this.data = data;
        this.sample = sample;
        this.active = active;
        killRate = rate;
        status = message;
        render();
    }

    void showRate(long token, Long rate) {
        if (this.token != token || data == null) return;
        killRate = rate;
        if (rateValue != null) rateValue.setText(rate == null ? "—" : fmt(rate));
    }
    private static Icon titleIcon(){
        final String[] pixels={
            ".......##.......",
            "......#..#......",
            "..#...#..#...#..",
            ".#.#..#..#..#.#.",
            ".#..##....##..#.",
            "#..............#",
            "#..##########..#",
            "#..#........#..#",
            ".#.#.##..##.#.#.",
            ".#.#.##..##.#.#.",
            ".#.#....#...#.#.",
            ".#..########..#.",
            ".#...#.#.#....#.",
            "..#..#.#.#...#..",
            "................",
            "................"
        };
        return new Icon(){public int getIconWidth(){return 16;}public int getIconHeight(){return 16;}public void paintIcon(Component c,Graphics g,int x,int y){Graphics copy=g.create();try{copy.setColor(new Color(223,187,117));for(int row=0;row<pixels.length;row++)for(int col=0;col<pixels[row].length();col++)if(pixels[row].charAt(col)=='#')copy.fillRect(x+col,y+row,1,1);}finally{copy.dispose();}}};
    }
    private static JLabel label(String s,Color color,boolean bold){JLabel l=new JLabel(s);l.setForeground(color);l.setFont(bold?FontManager.getRunescapeBoldFont():FontManager.getRunescapeFont());return l;}
    private static final class SearchField extends JTextField {
        SearchField(){getAccessibleContext().setAccessibleName("Search log");}
        @Override protected void paintComponent(Graphics graphics){
            super.paintComponent(graphics);
            if(!getText().isEmpty())return;
            Graphics copy=graphics.create();
            try{copy.setColor(new Color(150,150,150));copy.setFont(getFont());Insets insets=getInsets();FontMetrics metrics=copy.getFontMetrics();copy.clipRect(insets.left,insets.top,Math.max(0,getWidth()-insets.left-insets.right),Math.max(0,getHeight()-insets.top-insets.bottom));copy.drawString("Search log...",insets.left,(getHeight()-metrics.getHeight())/2+metrics.getAscent());}finally{copy.dispose();}
        }
    }
    private static void applyControlFonts(Component component){if(component instanceof AbstractButton||component instanceof JTextField||component instanceof JComboBox)component.setFont(FontManager.getRunescapeFont());if(component instanceof Container)for(Component child:((Container)component).getComponents())applyControlFonts(child);}
    private static final class TrackerScrollBarUI extends BasicScrollBarUI {
        private static final Color TRACK=new Color(29,27,24), THUMB=new Color(120,105,78);
        @Override protected JButton createDecreaseButton(int orientation){return hiddenButton();}
        @Override protected JButton createIncreaseButton(int orientation){return hiddenButton();}
        private JButton hiddenButton(){JButton b=new JButton();b.setPreferredSize(new Dimension(0,0));b.setMinimumSize(new Dimension(0,0));b.setMaximumSize(new Dimension(0,0));return b;}
        @Override protected void paintTrack(Graphics g,JComponent c,Rectangle bounds){g.setColor(TRACK);g.fillRect(bounds.x,bounds.y,bounds.width,bounds.height);}
        @Override protected void paintThumb(Graphics g,JComponent c,Rectangle bounds){if(bounds.isEmpty()||!scrollbar.isEnabled())return;g.setColor(THUMB);g.fillRoundRect(bounds.x+1,bounds.y,Math.max(3,bounds.width-2),bounds.height,5,5);}
    }
    private static JPanel card(){JPanel c=new JPanel();c.setLayout(new BoxLayout(c,BoxLayout.Y_AXIS));c.setBackground(CARD);c.setBorder(new EmptyBorder(10,7,10,7));c.setAlignmentX(Component.LEFT_ALIGNMENT);return c;}
    static void alignCardContents(JPanel card){for(Component child:card.getComponents())if(child instanceof JComponent)((JComponent)child).setAlignmentX(Component.LEFT_ALIGNMENT);}
    private void addCard(JPanel c){alignCardContents(c);c.setMaximumSize(new Dimension(Integer.MAX_VALUE,c.getPreferredSize().height));cards.add(c);cards.add(Box.createVerticalStrut(8));}
    private void header(JPanel c,String title,String key){header(c,title,key,TEXT);}
    private void header(JPanel c,String title,String key,Color color){JPanel h=new JPanel(new BorderLayout(5,0));h.setOpaque(false);JLabel l=label(title,color,true);if(key!=null)l.setIcon(slayerIcon);h.add(l,BorderLayout.CENTER);if(key!=null){JButton b=new JButton(expanded.contains(key)?"−":"+");b.setFont(FontManager.getRunescapeFont());b.setMargin(new Insets(0,0,0,0));b.setPreferredSize(new Dimension(20,20));b.setToolTipText(expanded.contains(key)?"Collapse":"Expand");b.addActionListener(e->{if(!expanded.add(key))expanded.remove(key);render();});JPanel control=new JPanel(new GridBagLayout());control.setOpaque(false);control.add(b);h.add(control,BorderLayout.EAST);}c.add(h);c.add(Box.createVerticalStrut(6));}
    private static String fmt(long n){return String.format(Locale.US,"%,d",n);}
    private static String title(String s){StringBuilder b=new StringBuilder();for(String w:s.split(" ")){if(w.isEmpty())continue;if(b.length()>0)b.append(' ');b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));}return b.toString();}
    private static void row(JPanel c,String name,long n){row(c,name,fmt(n));}
    private static JPanel row(JPanel c,String name,String value){JPanel r=new JPanel(new BorderLayout(4,0));r.setOpaque(false);r.add(label(name,MUTED,false),BorderLayout.WEST);r.add(label(value,TEXT,false),BorderLayout.EAST);c.add(r);c.add(Box.createVerticalStrut(5));return r;}
    private static void killRow(JPanel c,String label,long count){JPanel r=row(c,label,fmt(count));String tip=KILL_TOOLTIP;r.setToolTipText(tip);for(Component child:r.getComponents())if(child instanceof JComponent)((JComponent)child).setToolTipText(tip);}
    private void rateRow(JPanel c) {
        JPanel row = row(c, "Kills/hour:", killRate == null ? "—" : fmt(killRate));
        rateValue = (JLabel) ((BorderLayout) row.getLayout()).getLayoutComponent(BorderLayout.EAST);
        String tip = "Estimated monster kills per active hour. Pauses after the configured timeout.";
        row.setToolTipText(tip);
        for (Component child : row.getComponents())
            if (child instanceof JComponent) ((JComponent) child).setToolTipText(tip);
    }
    private static void divider(JPanel c){JSeparator s=new JSeparator();s.setForeground(LINE);s.setMaximumSize(new Dimension(Integer.MAX_VALUE,1));c.add(s);c.add(Box.createVerticalStrut(5));}
    private void render(){rateValue=null;cards.removeAll();boolean enabled=data!=null;boolean loggedOut=!enabled&&(status==null||"Waiting for login".equals(status));if(loggedOut){selectedTab="Overview";selectedSubTab="Log";tabs.get("Overview").setSelected(true);subTabs.get("Log").setSelected(true);}tabs.get("Task Log").setEnabled(!loggedOut);subTabs.values().forEach(button->button.setEnabled(!loggedOut));boolean taskLog="Task Log".equals(selectedTab),log=taskLog&&"Log".equals(selectedSubTab);subTabBar.setVisible(taskLog&&!loggedOut);logControls.setVisible(log&&!loggedOut);searchGap.setVisible(log&&!loggedOut);search.setVisible(log&&!loggedOut);sortLabel.setVisible(log&&!loggedOut);sort.setVisible(log&&!loggedOut);if(!enabled){if(loggedOut){JLabel message=label("Log in to view Slayer Tracker.",MUTED,false);message.setAlignmentX(Component.LEFT_ALIGNMENT);cards.add(message);}else{JPanel c=card();header(c,status,null);addCard(c);}}else if(!taskLog)overview();else if(log)monsters();else history();cards.revalidate();cards.repaint();}
    private void overview(){JPanel s=card();header(s,"Slayer Statistics",null,GOLD);s.add(Box.createVerticalStrut(4));header(s,"Points",null);row(s,"Current Points:",sample==null?"—":fmt(sample.points));JPanel earned=row(s,"Points Earned:",fmt(data.earned));String earnedTip="Positive net point changes observed while Slayer Tracker was active; not a lifetime total.";earned.setToolTipText(earnedTip);for(Component child:earned.getComponents())if(child instanceof JComponent)((JComponent)child).setToolTipText(earnedTip);row(s,"Points Spent:",data.spent);s.add(Box.createVerticalStrut(4));header(s,"Tasks",null);row(s,"Task Streak:",sample==null?"—":fmt(sample.streak()));JPanel completed=row(s,"Tasks Completed:",fmt(data.completed));String completedTip="Completions observed while Slayer Tracker was active; this is not your task streak.";completed.setToolTipText(completedTip);for(Component child:completed.getComponents())if(child instanceof JComponent)((JComponent)child).setToolTipText(completedTip);killRow(s,"Tasks Kill Total:",data.tasks.values().stream().mapToLong(a->a.kills).sum());addCard(s);
        JPanel c=card();header(c,"Current Task",null,GOLD);if(sample!=null&&sample.active()){JLabel creature=label(title(sample.name),TEXT,true);creature.setIcon(slayerIcon);creature.setHorizontalAlignment(SwingConstants.LEFT);creature.setAlignmentX(Component.LEFT_ALIGNMENT);creature.setMaximumSize(new Dimension(Integer.MAX_VALUE,creature.getPreferredSize().height));c.add(creature);c.add(Box.createVerticalStrut(9));if(sample.total>0&&sample.remaining<=sample.total){int p=(int)(1000L*(sample.total-sample.remaining)/sample.total);row(c,"Task Progress:",String.format(Locale.US,"%.1f%%",p/10d));JProgressBar b=new JProgressBar(0,1000);b.setUI(new BasicProgressBarUI());b.setValue(p);b.setForeground(new Color(230,180,79));b.setBackground(new Color(23,20,15));b.setBorderPainted(false);b.setPreferredSize(new Dimension(200,10));b.setMaximumSize(new Dimension(Integer.MAX_VALUE,10));c.add(b);c.add(Box.createVerticalStrut(5));}row(c,"Start Kills:",sample.total>0?fmt(sample.total):"—");row(c,"Kills Left:",sample.remaining);rateRow(c);if(active!=null){row(c,"Slayer XP:",active.xp);}}else c.add(label("No active assignment.",MUTED,false));addCard(c);if(sample!=null&&sample.active())addCard(monsterCard(sample.name,data.tasks.getOrDefault(sample.name,new Ledger.Stats()),"@overviewMonster",true));}
    private void monsters(){List<Map.Entry<String,Ledger.Stats>> list=new ArrayList<>(data.tasks.entrySet());String q=MonsterNames.normal(search.getText());list.removeIf(e->!e.getKey().contains(q));if(list.isEmpty()){emptyState(data.tasks.isEmpty()?"No assignments tracked yet.":"No matching assignments");return;}Comparator<Map.Entry<String,Ledger.Stats>> cmp=Map.Entry.comparingByKey();String by=(String)sort.getSelectedItem();if(!"Name".equals(by))cmp=Comparator.<Map.Entry<String,Ledger.Stats>>comparingLong(e->"Tasks".equals(by)?e.getValue().completed:"Points".equals(by)?e.getValue().points:e.getValue().kills).reversed().thenComparing(Map.Entry.comparingByKey());list.sort(cmp);for(Map.Entry<String,Ledger.Stats> e:list)addCard(monsterCard(e.getKey(),e.getValue(),e.getKey(),false));}
    private JPanel monsterCard(String name,Ledger.Stats s,String key,boolean showEmpty){JPanel c=card();if(showEmpty)header(c,"Task Log",null,GOLD);header(c,title(name),key);c.add(label("Tasks Completed: "+fmt(s.completed),GOLD,true));c.add(Box.createVerticalStrut(5));killRow(c,"Task Kills:",s.kills);if(expanded.contains(key)){row(c,"Points Earned:",s.points);row(c,"Slayer XP:",s.xp);JLabel individualKills=label("Individual Kills",GOLD,true);individualKills.setToolTipText(KILL_TOOLTIP);c.add(individualKills);c.add(Box.createVerticalStrut(5));if(showEmpty&&s.monsters.isEmpty())c.add(label("No individual kills tracked yet.",MUTED,false));else s.monsters.forEach((n,k)->row(c,title(n)+":",k));}return c;}
    private void emptyState(String message){JPanel c=card();c.add(label(message,MUTED,false));addCard(c);}
    private void history() {
        int shown = 0;
        for (int i = data.history.size() - 1; i >= 0 && shown < Ledger.HISTORY_LIMIT; i--) {
            Ledger.Record record = data.history.get(i);
            if (!"Completed".equals(record.result)) continue;
            JPanel card = card();
            header(card, title(record.task), null, GOLD);
            killRow(card, "Kills:", record.kills);
            row(card, "Points Earned:", record.points);
            row(card, "Slayer XP:", record.xp);
            addCard(card);
            shown++;
        }
        if (shown == 0) emptyState("No completed tasks yet.");
        else if (data.completed - data.unassignedCompleted > shown) {
            JPanel card = card();
            card.add(label("Showing latest " + shown + " records", MUTED, false));
            addCard(card);
        }
    }
}
