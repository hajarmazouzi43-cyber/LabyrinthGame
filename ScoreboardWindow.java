package labyrinthgame;

import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.Map;

public class ScoreboardWindow extends JFrame {

    // ── Palette chic ──────────────────────────────────────────────────────
    private static final Color BG         = new Color(248, 245, 238);
    private static final Color HEADER_BG  = new Color(255, 253, 248);
    private static final Color CARD_BG    = new Color(255, 253, 248);
    private static final Color GOLD       = new Color(180, 140,  50);
    private static final Color GOLD_LIGHT = new Color(212, 175,  55);
    private static final Color DARK       = new Color( 30,  25,  15);
    private static final Color TEXT_DIM   = new Color(140, 120,  80);
    private static final Color TEXT_MID   = new Color( 90,  75,  45);
    private static final Color ROW_ALT    = new Color(244, 240, 228);
    private static final Color ROW_EVEN   = new Color(255, 253, 248);
    private static final Color BORDER     = new Color(200, 175, 110);

    private final AccountManager accounts;
    private final String          username;
    private final Runnable        onLogout;
    private final Runnable        onPlay;

    private JTable             table;
    private DefaultTableModel  tableModel;

    public ScoreboardWindow(AccountManager accounts, String username,
                            Runnable onLogout, Runnable onPlay) {
        this.accounts = accounts;
        this.username = username;
        this.onLogout = onLogout;
        this.onPlay   = onPlay;

        setTitle("Labyrinthe – Tableau de bord");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(BG);
        root.add(buildHeader(),  BorderLayout.NORTH);
        root.add(buildCenter(),  BorderLayout.CENTER);
        root.add(buildFooter(),  BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setLocationRelativeTo(null);
    }

    // ── Header ────────────────────────────────────────────────────────────

    private JPanel buildHeader() {
        JPanel outer = new JPanel(new BorderLayout());
        outer.setOpaque(false);

        // Barre dorée en haut
        JPanel goldBar = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                GradientPaint gp = new GradientPaint(0,0,new Color(140,100,20),getWidth(),0,new Color(220,185,80));
                g2.setPaint(gp); g2.fillRect(0,0,getWidth(),getHeight());
            }
        };
        goldBar.setPreferredSize(new Dimension(0, 5));
        goldBar.setOpaque(false);
        outer.add(goldBar, BorderLayout.NORTH);

        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(HEADER_BG);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER),
            BorderFactory.createEmptyBorder(16, 24, 16, 24)
        ));

        // Gauche : titre en Serif
        JLabel title = new JLabel("LABYRINTHE");
        title.setFont(new Font("Serif", Font.BOLD, 22));
        title.setForeground(DARK);
        p.add(title, BorderLayout.WEST);

        // Centre : bienvenue
        JLabel welcome = new JLabel("Bienvenue,  " + username);
        welcome.setFont(new Font("SansSerif", Font.ITALIC, 13));
        welcome.setForeground(TEXT_DIM);
        welcome.setHorizontalAlignment(SwingConstants.CENTER);
        p.add(welcome, BorderLayout.CENTER);

        // Droite : déconnexion
        JButton logout = outlineButton("Déconnexion");
        logout.addActionListener(e -> { dispose(); onLogout.run(); });
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.setOpaque(false);
        right.add(logout);
        p.add(right, BorderLayout.EAST);

        outer.add(p, BorderLayout.CENTER);
        return outer;
    }

    // ── Centre : tableau des scores ───────────────────────────────────────

    private JPanel buildCenter() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setBackground(BG);
        p.setBorder(BorderFactory.createEmptyBorder(24, 28, 12, 28));

        // Sous-titre + séparateur
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setOpaque(false);
        JLabel sub = new JLabel("HISTORIQUE DES PARTIES");
        sub.setFont(new Font("SansSerif", Font.BOLD, 11));
        sub.setForeground(TEXT_DIM);
        topBar.add(sub, BorderLayout.WEST);
        // Ligne décorative
        JPanel sep = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setColor(BORDER);
                g2.setStroke(new BasicStroke(1f));
                g2.drawLine(0, getHeight()/2, getWidth(), getHeight()/2);
            }
        };
        sep.setOpaque(false);
        sep.setPreferredSize(new Dimension(0, 20));
        topBar.add(sep, BorderLayout.CENTER);
        p.add(topBar, BorderLayout.NORTH);

        // Table
        String[] cols = {"#", "Niveau", "Score", "Temps", "Déplacements", "Date"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel) {
            @Override public Component prepareRenderer(TableCellRenderer r, int row, int col) {
                Component c = super.prepareRenderer(r, row, col);
                c.setBackground(row % 2 == 0 ? ROW_EVEN : ROW_ALT);
                c.setForeground(TEXT_MID);
                if (isRowSelected(row)) { c.setBackground(new Color(235, 220, 170)); c.setForeground(DARK); }
                return c;
            }
        };

        styleTable(table);
        fillTable();

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBackground(CARD_BG);
        scroll.getViewport().setBackground(ROW_EVEN);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER, 1));
        scroll.setPreferredSize(new Dimension(660, 300));
        p.add(scroll, BorderLayout.CENTER);
        return p;
    }

    // ── Footer : bouton Jouer ─────────────────────────────────────────────

    private JPanel buildFooter() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        p.setBackground(BG);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER),
            BorderFactory.createEmptyBorder(16, 24, 20, 24)
        ));

        JButton play = goldButton("▶   JOUER");
        play.setPreferredSize(new Dimension(240, 46));
        play.addActionListener(e -> { dispose(); onPlay.run(); });
        p.add(play);
        return p;
    }

    public void fillTable() {
        tableModel.setRowCount(0);
        List<Map<String, String>> scores = accounts.getScores(username);
        if (scores.isEmpty()) {
            tableModel.addRow(new Object[]{"–", "Aucune partie jouée", "", "", "", ""});
            return;
        }
        int i = 1;
        for (Map<String, String> row : scores) {
            int sec = parseInt(row.get("secondes"));
            String temps = String.format("%02d:%02d", sec / 60, sec % 60);
            tableModel.addRow(new Object[]{
                i++, row.get("niveau"), row.get("score"),
                temps, row.get("deplacements"), row.get("date")
            });
        }
    }

    // ── Style helpers ─────────────────────────────────────────────────────

    private static void styleTable(JTable t) {
        t.setBackground(ROW_EVEN);
        t.setForeground(TEXT_MID);
        t.setFont(new Font("SansSerif", Font.PLAIN, 12));
        t.setRowHeight(28);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 1));
        t.setSelectionBackground(new Color(235, 220, 170));
        t.setSelectionForeground(DARK);
        t.getTableHeader().setBackground(HEADER_BG);
        t.getTableHeader().setForeground(GOLD);
        t.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 11));
        t.getTableHeader().setBorder(BorderFactory.createMatteBorder(0,0,1,0,BORDER));

        int[] widths = {30, 90, 70, 70, 110, 130};
        for (int i = 0; i < widths.length; i++) {
            t.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            t.getColumnModel().getColumn(i).setCellRenderer(new CenteredRenderer());
        }
    }

    private static JButton goldButton(String text) {
        JButton btn = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color c1 = getModel().isPressed()  ? new Color(140,100,20)
                         : getModel().isRollover() ? new Color(225,195,90)
                         : GOLD_LIGHT;
                GradientPaint gp = new GradientPaint(0,0,c1.brighter(),0,getHeight(),c1.darker());
                g2.setPaint(gp);
                g2.fillRoundRect(0,0,getWidth(),getHeight(),6,6);
                g2.setColor(new Color(140,100,20)); g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0,0,getWidth()-1,getHeight()-1,6,6);
                g2.setFont(getFont()); g2.setColor(DARK);
                FontMetrics fm = g2.getFontMetrics();
                int tx=(getWidth()-fm.stringWidth(getText()))/2;
                int ty=(getHeight()+fm.getAscent()-fm.getDescent())/2;
                g2.drawString(getText(),tx,ty);
            }
        };
        btn.setFont(new Font("SansSerif", Font.BOLD, 14));
        btn.setPreferredSize(new Dimension(220, 44));
        btn.setContentAreaFilled(false); btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private static JButton outlineButton(String text) {
        JButton btn = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color border = getModel().isRollover() ? new Color(180,50,50) : BORDER;
                Color fg     = getModel().isRollover() ? new Color(180,50,50) : TEXT_DIM;
                g2.setColor(HEADER_BG); g2.fillRoundRect(0,0,getWidth(),getHeight(),6,6);
                g2.setColor(border); g2.setStroke(new BasicStroke(1.2f));
                g2.drawRoundRect(0,0,getWidth()-1,getHeight()-1,6,6);
                g2.setFont(getFont()); g2.setColor(fg);
                FontMetrics fm = g2.getFontMetrics();
                int tx=(getWidth()-fm.stringWidth(getText()))/2;
                int ty=(getHeight()+fm.getAscent()-fm.getDescent())/2;
                g2.drawString(getText(),tx,ty);
            }
        };
        btn.setFont(new Font("SansSerif", Font.PLAIN, 12));
        btn.setPreferredSize(new Dimension(130, 34));
        btn.setContentAreaFilled(false); btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }

    private static class CenteredRenderer extends DefaultTableCellRenderer {
        CenteredRenderer() { setHorizontalAlignment(SwingConstants.CENTER); }
    }
}
