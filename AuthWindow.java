package labyrinthgame;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.*;
import java.util.function.Consumer;

public class AuthWindow extends JFrame {

    // ── Palette chic : blanc cassé + or + noir ────────────────────────
    private static final Color BG         = new Color(248, 245, 238); // crème
    private static final Color CARD_BG    = new Color(255, 253, 248); // blanc pur
    private static final Color GOLD       = new Color(180, 140,  50); // or sombre
    private static final Color GOLD_LIGHT = new Color(212, 175,  55); // or clair
    private static final Color DARK       = new Color( 30,  25,  15); // noir chaud
    private static final Color TEXT_DIM   = new Color(140, 120,  80); // taupe
    private static final Color TEXT_MID   = new Color( 90,  75,  45); // brun moyen
    private static final Color ERROR_RED  = new Color(180,  50,  50);
    private static final Color SUCCESS    = new Color( 60, 130,  60);

    private final AccountManager   accounts;
    private final Consumer<String> onSuccess;

    private boolean        registerMode = false;
    private JTextField     usernameField;
    private JPasswordField passwordField;
    private JPasswordField confirmField;
    private JLabel         confirmLabel;
    private JLabel         feedbackLabel;
    private JButton        primaryBtn;
    private JButton        toggleBtn;
    private JLabel         modeTitle;

    public AuthWindow(AccountManager accounts, Consumer<String> onSuccess) {
        this.accounts  = accounts;
        this.onSuccess = onSuccess;

        setTitle("Labyrinthe – Connexion");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        getContentPane().setBackground(BG);

        JPanel root = new JPanel(new GridBagLayout());
        root.setBackground(BG);
        root.setBorder(BorderFactory.createEmptyBorder(40, 50, 40, 50));
        root.add(buildCard());

        setContentPane(root);
        pack();
        setLocationRelativeTo(null);
    }

    private JPanel buildCard() {
        JPanel card = new RoundedPanel(6, CARD_BG, GOLD_LIGHT);
        card.setLayout(new GridBagLayout());
        card.setPreferredSize(new Dimension(380, 460));

        GridBagConstraints c = new GridBagConstraints();
        c.fill    = GridBagConstraints.HORIZONTAL;
        c.gridx   = 0;
        c.weightx = 1.0;

        // Ligne décorative dorée en haut
        c.gridy  = 0;
        c.insets = new Insets(0, 0, 0, 0);
        card.add(buildGoldBar(), c);

        // Titre principal
        c.gridy  = 1;
        c.insets = new Insets(30, 32, 2, 32);
        JLabel title = label("LABYRINTHE", 24, Font.BOLD, DARK);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        title.setFont(new Font("Serif", Font.BOLD, 24));
        card.add(title, c);

        // Sous-titre décoratif
        c.gridy  = 2;
        c.insets = new Insets(0, 32, 18, 32);
        JLabel deco = label("— ✦ —", 11, Font.PLAIN, GOLD);
        deco.setHorizontalAlignment(SwingConstants.CENTER);
        card.add(deco, c);

        // Mode (connexion / inscription)
        c.gridy  = 3;
        c.insets = new Insets(0, 32, 20, 32);
        modeTitle = label("Connexion", 11, Font.PLAIN, TEXT_DIM);
        modeTitle.setHorizontalAlignment(SwingConstants.CENTER);
        modeTitle.setFont(new Font("SansSerif", Font.ITALIC, 12));
        card.add(modeTitle, c);

        // Champ username
        c.gridy  = 4;
        c.insets = new Insets(0, 32, 3, 32);
        card.add(fieldLabel("Nom d'utilisateur"), c);
        c.gridy = 5; c.insets = new Insets(0, 32, 0, 32);
        usernameField = styledText();
        card.add(usernameField, c);

        // Champ mot de passe
        c.gridy  = 6; c.insets = new Insets(10, 32, 3, 32);
        card.add(fieldLabel("Mot de passe"), c);
        c.gridy = 7; c.insets = new Insets(0, 32, 0, 32);
        passwordField = styledPassword();
        card.add(passwordField, c);

        // Confirmation (inscription)
        c.gridy  = 8; c.insets = new Insets(10, 32, 3, 32);
        confirmLabel = fieldLabel("Confirmer le mot de passe");
        confirmLabel.setVisible(false);
        card.add(confirmLabel, c);
        c.gridy = 9; c.insets = new Insets(0, 32, 0, 32);
        confirmField = styledPassword();
        confirmField.setVisible(false);
        card.add(confirmField, c);

        // Feedback
        c.gridy  = 10; c.insets = new Insets(8, 32, 0, 32);
        feedbackLabel = label(" ", 11, Font.ITALIC, ERROR_RED);
        feedbackLabel.setHorizontalAlignment(SwingConstants.CENTER);
        card.add(feedbackLabel, c);

        // Bouton principal
        c.gridy  = 11; c.insets = new Insets(10, 32, 6, 32);
        primaryBtn = goldButton("SE CONNECTER");
        primaryBtn.addActionListener(e -> handlePrimary());
        card.add(primaryBtn, c);

        // Lien bascule
        c.gridy  = 12; c.insets = new Insets(4, 32, 28, 32);
        toggleBtn = linkButton("Pas de compte ?  Créer un compte");
        toggleBtn.addActionListener(e -> toggleMode());
        card.add(toggleBtn, c);

        KeyAdapter enter = new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) handlePrimary();
            }
        };
        usernameField.addKeyListener(enter);
        passwordField.addKeyListener(enter);
        confirmField.addKeyListener(enter);

        return card;
    }

    private JPanel buildGoldBar() {
        JPanel bar = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                GradientPaint gp = new GradientPaint(
                    0, 0, new Color(140, 100, 20),
                    getWidth(), 0, new Color(220, 185, 80));
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        bar.setPreferredSize(new Dimension(0, 5));
        bar.setOpaque(false);
        return bar;
    }

    private void handlePrimary() {
        String user = usernameField.getText().trim();
        String pass = new String(passwordField.getPassword());

        if (user.isEmpty() || pass.isEmpty()) {
            feedback("Veuillez remplir tous les champs.", ERROR_RED); return;
        }
        if (registerMode) {
            String confirm = new String(confirmField.getPassword());
            if (pass.length() < 4) { feedback("Mot de passe trop court (min. 4).", ERROR_RED); return; }
            if (!pass.equals(confirm)) { feedback("Les mots de passe ne correspondent pas.", ERROR_RED); shake(confirmField); return; }
            if (!accounts.register(user, pass)) { feedback("Ce nom d'utilisateur est déjà pris.", ERROR_RED); shake(usernameField); return; }
            feedback("Compte créé ! Bienvenue " + user + " !", SUCCESS);
            Timer t = new Timer(700, e -> launch(user)); t.setRepeats(false); t.start();
        } else {
            if (!accounts.login(user, pass)) { feedback("Identifiants incorrects.", ERROR_RED); shake(passwordField); passwordField.setText(""); return; }
            launch(user);
        }
    }

    private void launch(String username) { dispose(); onSuccess.accept(username); }

    private void toggleMode() {
        registerMode = !registerMode;
        confirmLabel.setVisible(registerMode);
        confirmField.setVisible(registerMode);
        passwordField.setText(""); confirmField.setText("");
        feedbackLabel.setText(" ");
        if (registerMode) {
            modeTitle.setText("Créer un compte");
            primaryBtn.setText("CRÉER UN COMPTE");
            toggleBtn.setText("Déjà un compte ?  Se connecter");
        } else {
            modeTitle.setText("Connexion");
            primaryBtn.setText("SE CONNECTER");
            toggleBtn.setText("Pas de compte ?  Créer un compte");
        }
        revalidate(); pack(); setLocationRelativeTo(null);
    }

    private void feedback(String msg, Color color) {
        feedbackLabel.setText(msg); feedbackLabel.setForeground(color);
    }

    private void shake(JComponent comp) {
        Point origin = comp.getLocation();
        int[] dx = {-7, 7, -6, 6, -4, 4, -2, 2, 0};
        Timer t = new Timer(35, null);
        final int[] i = {0};
        t.addActionListener(e -> {
            if (i[0] < dx.length) comp.setLocation(origin.x + dx[i[0]++], origin.y);
            else { comp.setLocation(origin); t.stop(); }
        });
        t.start();
    }

    // ── Widget helpers ────────────────────────────────────────────────────

    private static JLabel label(String text, int size, int style, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("Monospaced", style, size));
        l.setForeground(color);
        return l;
    }

    private static JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text.toUpperCase());
        l.setFont(new Font("SansSerif", Font.PLAIN, 10));
        l.setForeground(TEXT_DIM);
        return l;
    }

    private static JTextField styledText() {
        JTextField f = new JTextField();
        styleInput(f);
        return f;
    }

    private static JPasswordField styledPassword() {
        JPasswordField f = new JPasswordField();
        styleInput(f);
        return f;
    }

    private static void styleInput(JTextComponent f) {
        f.setBackground(new Color(252, 250, 244));
        f.setForeground(DARK);
        f.setCaretColor(GOLD);
        f.setFont(new Font("SansSerif", Font.PLAIN, 13));
        f.setPreferredSize(new Dimension(0, 36));
        f.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(200, 175, 110), 1, true),
            BorderFactory.createEmptyBorder(6, 10, 6, 10)
        ));
    }

    private static JButton goldButton(String text) {
        JButton btn = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color c1 = getModel().isPressed()  ? new Color(140, 100, 20)
                         : getModel().isRollover() ? new Color(220, 185, 80)
                         : GOLD_LIGHT;
                GradientPaint gp = new GradientPaint(0, 0, c1.brighter(), 0, getHeight(), c1.darker());
                g2.setPaint(gp);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                g2.setColor(new Color(140, 100, 20));
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 6, 6);
                g2.setFont(getFont());
                g2.setColor(new Color(30, 20, 5));
                FontMetrics fm = g2.getFontMetrics();
                int tx = (getWidth() - fm.stringWidth(getText())) / 2;
                int ty = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(getText(), tx, ty);
            }
        };
        btn.setFont(new Font("SansSerif", Font.BOLD, 13));
        btn.setPreferredSize(new Dimension(0, 40));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private static JButton linkButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("SansSerif", Font.PLAIN, 11));
        btn.setForeground(TEXT_DIM);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { btn.setForeground(GOLD); }
            @Override public void mouseExited (MouseEvent e) { btn.setForeground(TEXT_DIM); }
        });
        return btn;
    }

    private static class RoundedPanel extends JPanel {
        private final int arc;
        private final Color bg, border;
        RoundedPanel(int arc, Color bg, Color border) {
            this.arc = arc; this.bg = bg; this.border = border; setOpaque(false);
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(bg); g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            g2.setColor(border); g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(1, 1, getWidth()-2, getHeight()-2, arc, arc);
        }
    }
}
