package labyrinthgame;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

public class GamePanel extends JPanel implements ActionListener, KeyListener {

    // -------------------------------------------------------
    // CONSTANTES VISUELLES
    // -------------------------------------------------------
    private int CELL = 40;

    private static final int ROWS_FACILE    = 9;
    private static final int COLS_FACILE    = 11;
    private static final int ROWS_MOYEN     = 13;
    private static final int COLS_MOYEN     = 15;
    private static final int ROWS_DIFFICILE = 17;
    private static final int COLS_DIFFICILE = 19;

    // -------------------------------------------------------
    // ÉTAT DU JEU
    // -------------------------------------------------------
    private int niveau;
    private int rows, cols;

    private Maze   maze;
    private Player player;
    private Timer  timer;

    private int secondes      = 0;
    private int deplacements  = 0;
    private int score         = 0;
    private int meilleurScore = 0;

    private boolean gameWon     = false;
    private boolean gameStarted = false;
    private boolean scoreSaved  = false;   // évite double-sauvegarde

    private boolean paused           = false;
    private boolean showHelp         = false;
    private boolean pausedBeforeHelp = false;

    private int  cleRow      = 0;
    private int  cleCol      = 0;
    private boolean joueurALaCle = false;

    // -------------------------------------------------------
    // MINI-CARTE — fog of war
    // -------------------------------------------------------
    private boolean[][] visited;   // cellules déjà vues par le joueur

    // -------------------------------------------------------
    // HINTS
    // -------------------------------------------------------
    private int  hintsUtilises   = 0;      // nb de hints utilisés
    private boolean hintActif    = false;  // le chemin hint est affiché
    private int  hintTick        = 0;      // compteur d'affichage du hint
    private java.util.List<int[]> hintPath = null;  // chemin hint (vers clé ou coffre)
    private static final int HINT_DUREE   = 60;     // frames (~2.4s à 40ms)
    private static final int HINT_COUT    = 50;     // pénalité score
    private Timer hintTimer = null;

    // -------------------------------------------------------
    // VICTOIRE — séquence cinématique
    // -------------------------------------------------------
    // showCinematic = true → affiche labyrinthe plein écran + bouton Passer
    // showCinematic = false → affiche panneau victoire + 3 boutons
    private boolean showCinematic = false;
    private JButton passerBtn;

    // -------------------------------------------------------
    // CHEMIN SOLUTION
    // -------------------------------------------------------
    private java.util.List<int[]> solutionPath = null;  // calculé à la victoire
    // -------------------------------------------------------
    // Phase 0 = rien, 1 = coffre tremble, 2 = couvercle s'ouvre, 3 = confettis, 4 = écran victoire
    private int  animPhase       = 0;
    private int  animTick        = 0;       // compteur de frames dans la phase courante
    private Timer animTimer      = null;
    private float lidAngle       = 0f;      // angle d'ouverture du couvercle (0→90°)
    private int   shakeOffset    = 0;       // décalage secousse coffre

    // Confettis
    private static class Confetti {
        float x, y, vx, vy, rot, vrot, w, h;
        Color color;
        Confetti(float x, float y, float vx, float vy, Color c) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.rot = 0; this.vrot = (float)(Math.random() * 12 - 6);
            this.w = (float)(6 + Math.random() * 8);
            this.h = (float)(4 + Math.random() * 5);
            this.color = c;
        }
    }
    private List<Confetti> confettis = new ArrayList<>();

    private static final Color[] CONFETTI_COLORS = {
        new Color(212, 175, 55),   // or
        new Color(255, 215, 80),   // or clair
        new Color(255, 255, 255),  // blanc
        new Color(180, 140, 50),   // or antique
        new Color(255, 240, 150),  // jaune pâle
        new Color(200, 160, 60),   // bronze
    };

    // -------------------------------------------------------
    // DÉPENDANCES EXTERNES
    // -------------------------------------------------------
    private final AccountManager accounts;
    private final String          username;
    private final Runnable        onRetour;   // callback → retour au tableau de bord

    // -------------------------------------------------------
    // PRÉFÉRENCES (meilleur score local)
    // -------------------------------------------------------
    private Preferences prefs = Preferences.userNodeForPackage(GamePanel.class);

    // -------------------------------------------------------
    // COULEURS — thème Chic (blanc crème / or / lignes fines)
    // -------------------------------------------------------
    private final Color BG_COLOR     = new Color(248, 245, 238); // crème
    private final Color WALL_COLOR   = new Color(100,  80,  30); // or sombre
    private final Color PATH_COLOR   = new Color(255, 253, 248); // blanc pur
    private final Color EXIT_COLOR   = new Color(180, 140,  50); // or antique
    private final Color PLAYER_COLOR = new Color(255, 200, 150); // teint (unused)
    private final Color TIMER_COLOR  = new Color( 90,  75,  45); // brun moyen
    private final Color KEY_COLOR    = new Color(180, 140,  50); // or antique

    // -------------------------------------------------------
    // BOUTONS DE VICTOIRE + JEU
    // -------------------------------------------------------
    private JButton retourBtn;
    private JButton niveauSupBtn;
    private JButton rejouerBtn;
    private JButton pauseBtn;

    // -------------------------------------------------------
    // CONSTRUCTEUR
    // -------------------------------------------------------
    public GamePanel(int niveau, AccountManager accounts,
                     String username, Runnable onRetour) {
        this.niveau   = niveau;
        this.accounts = accounts;
        this.username = username;
        this.onRetour = onRetour;

        appliquerTailleNiveau();
        setPreferredSize(new Dimension(panelWidth(), panelHeight()));
        setBackground(BG_COLOR);
        setLayout(null);          // layout null pour positionner le bouton librement
        setFocusable(true);
        addKeyListener(this);

        // Bouton "Retour au tableau de bord" (invisible jusqu'à la victoire)
        retourBtn = buildStyledButton("⟵  Tableau de bord", new Color(130, 100, 40));
        add(retourBtn);
        retourBtn.setVisible(false);
        retourBtn.addActionListener(e -> {
            if (timer != null) timer.stop();
            if (animTimer != null) animTimer.stop();
            Window w = SwingUtilities.getWindowAncestor(this);
            if (w != null) w.dispose();
            onRetour.run();
        });

        // Bouton "Rejouer"
        rejouerBtn = buildStyledButton("↺  Rejouer", new Color(80, 120, 60));
        add(rejouerBtn);
        rejouerBtn.setVisible(false);
        rejouerBtn.addActionListener(e -> newGame());

        // Bouton "Niveau suivant"
        niveauSupBtn = buildStyledButton("Niveau suivant  ⟶", new Color(180, 140, 50));
        add(niveauSupBtn);
        niveauSupBtn.setVisible(false);
        niveauSupBtn.addActionListener(e -> passerNiveauSuivant());

        // Bouton "Passer" (cinématique victoire)
        passerBtn = buildStyledButton("Passer  ▶", new Color(180, 140, 50));
        add(passerBtn);
        passerBtn.setVisible(false);
        passerBtn.addActionListener(e -> {
            showCinematic = false;
            retourBtn.setVisible(true);
            niveauSupBtn.setVisible(niveau < 3);
            rejouerBtn.setVisible(true);
            passerBtn.setVisible(false);
            repaint();
        });

        // Bouton "Pause" (visible pendant le jeu)
        pauseBtn = buildStyledButton("⏸  Pause", new Color(90, 75, 45));
        add(pauseBtn);
        pauseBtn.setVisible(true);
        pauseBtn.addActionListener(e -> {
            if (!gameWon && !showHelp && animPhase == 0) {
                paused = !paused;
                pauseBtn.setText(paused ? "▶  Reprendre" : "⏸  Pause");
                repaint();
                requestFocusInWindow();
            }
        });

        newGame();
    }

    // -------------------------------------------------------
    // NIVEAU & TAILLE
    // -------------------------------------------------------
    private void appliquerTailleNiveau() {
        switch (niveau) {
            case 1: rows = ROWS_FACILE;    cols = COLS_FACILE;    CELL = 45; break;
            case 3: rows = ROWS_DIFFICILE; cols = COLS_DIFFICILE; CELL = 32; break;
            default: rows = ROWS_MOYEN;   cols = COLS_MOYEN;     CELL = 40; break;
        }
    }

    private int panelWidth()  { return Math.max(cols * CELL + 2, 700); }
    private int panelHeight() { return rows * CELL + 100; }

    private String nomNiveau() {
        switch (niveau) {
            case 1:  return "Facile";
            case 3:  return "Difficile";
            default: return "Moyen";
        }
    }

    private String clePrefs() { return "meilleurScore_" + nomNiveau(); }

    private void passerNiveauSuivant() {
        niveau = Math.min(niveau + 1, 3);
        appliquerTailleNiveau();
        setPreferredSize(new Dimension(panelWidth(), panelHeight()));
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w != null) w.pack();
        newGame();
    }

    // -------------------------------------------------------
    // NOUVELLE PARTIE
    // -------------------------------------------------------
    public void newGame() {
        meilleurScore = prefs.getInt(clePrefs(), 0);

        maze   = new Maze(rows, cols);
        player = new Player(0, 0);

        secondes     = 0;
        deplacements = 0;
        score        = 0;
        gameWon      = false;
        gameStarted  = true;
        scoreSaved   = false;

        paused           = false;
        showHelp         = false;
        pausedBeforeHelp = false;
        joueurALaCle     = false;

        // Reset hints
        hintsUtilises = 0;
        hintActif     = false;
        hintTick      = 0;
        hintPath      = null;
        if (hintTimer != null) { hintTimer.stop(); hintTimer = null; }

        // Reset cinématique
        showCinematic = false;
        passerBtn.setVisible(false);

        // Reset bouton pause
        pauseBtn.setText("⏸  Pause");
        pauseBtn.setVisible(true);

        // Reset animation
        animPhase    = 0;
        animTick     = 0;
        lidAngle     = 0f;
        shakeOffset  = 0;
        confettis.clear();
        if (animTimer != null) { animTimer.stop(); animTimer = null; }

        // Reset fog of war
        visited = new boolean[rows][cols];
        visited[0][0] = true;   // position de départ révélée
        solutionPath  = null;

        retourBtn.setVisible(false);
        niveauSupBtn.setVisible(false);
        rejouerBtn.setVisible(false);

        placerCle();

        if (timer != null) timer.stop();
        timer = new Timer(1000, this);
        timer.start();

        repaint();
    }

    // -------------------------------------------------------
    // Placement de la clé
    // -------------------------------------------------------
    private void placerCle() {
        java.util.Random rand = new java.util.Random();
        do {
            cleRow = rand.nextInt(rows);
            cleCol = rand.nextInt(cols);
        } while (
            (cleRow == 0 && cleCol == 0) ||
            (cleRow == rows - 1 && cleCol == cols - 1)
        );
    }

    // -------------------------------------------------------
    // CALCUL DU SCORE
    // -------------------------------------------------------
    private int calculerScore() {
        int s = 1000 - (secondes * 5) - (deplacements * 2) - (hintsUtilises * HINT_COUT);
        return Math.max(s, 0);
    }

    // -------------------------------------------------------
    // BOUTONS STYLISÉS
    // -------------------------------------------------------
    private JButton buildStyledButton(String label, Color bg) {
        JButton btn = new JButton(label) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                    RenderingHints.VALUE_ANTIALIAS_ON);
                Color base = getModel().isPressed()  ? bg.darker()
                           : getModel().isRollover() ? bg.brighter() : bg;
                g2.setColor(base);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setFont(getFont());
                g2.setColor(Color.WHITE);
                FontMetrics fm = g2.getFontMetrics();
                int tx = (getWidth()  - fm.stringWidth(getText())) / 2;
                int ty = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(getText(), tx, ty);
            }
        };
        btn.setFont(new Font("Monospaced", Font.BOLD, 13));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    /** Place les trois boutons sous la boîte de victoire. */
    private void positionnerBoutons() {
        int bw = 400, bh = 270;
        int bx = (getWidth()  - bw) / 2;
        int by = (getHeight() - bh) / 2;
        int btnW = 170, btnH = 36, gap = 16;

        // Ligne 1 : Rejouer  |  Niveau suivant
        int row1Y = by + bh + 14;
        int totalW1 = btnW * 2 + gap;
        int startX1 = bx + (bw - totalW1) / 2;
        rejouerBtn.setBounds(startX1, row1Y, btnW, btnH);
        niveauSupBtn.setBounds(startX1 + btnW + gap, row1Y, btnW, btnH);
        niveauSupBtn.setVisible(gameWon && !showCinematic && niveau < 3);

        // Ligne 2 : Retour (centré)
        int row2Y = row1Y + btnH + 10;
        retourBtn.setBounds(bx + (bw - btnW) / 2, row2Y, btnW, btnH);

        // Bouton Passer (cinématique) — centré en bas
        int passerW = 160, passerH = 38;
        passerBtn.setBounds((getWidth() - passerW) / 2, getHeight() - passerH - 20, passerW, passerH);

        // Bouton Pause — coin haut droit du HUD
        pauseBtn.setBounds(getWidth() - 130, 8, 116, 28);
    }

    // -------------------------------------------------------
    // ANIMATION VICTOIRE
    // -------------------------------------------------------
    private void lancerAnimationVictoire() {
        // Chemin optimal : départ (0,0) → clé → coffre
        java.util.List<int[]> path1 = calculerCheminDepuis(0, 0, cleRow, cleCol);
        java.util.List<int[]> path2 = calculerCheminDepuis(cleRow, cleCol, rows - 1, cols - 1);
        // Fusionner : éviter de dupliquer la cellule clé
        solutionPath = new java.util.ArrayList<>(path1);
        if (path2.size() > 1)
            solutionPath.addAll(path2.subList(1, path2.size()));
        animPhase = 1;
        animTick  = 0;
        animTimer = new Timer(40, evt -> tickAnim());
        animTimer.start();
    }

    private void tickAnim() {
        animTick++;
        switch (animPhase) {
            case 1: // tremblement ~600ms = 15 ticks
                shakeOffset = (animTick % 2 == 0) ? 3 : -3;
                if (animTick >= 15) { animPhase = 2; animTick = 0; shakeOffset = 0; }
                break;
            case 2: // ouverture couvercle ~800ms = 20 ticks → lidAngle 0→90
                lidAngle = Math.min(90f, animTick * 4.5f);
                if (animTick >= 20) { animPhase = 3; animTick = 0; lancerConfettis(); }
                break;
            case 3: // confettis tombent ~2s = 50 ticks
                mettreAJourConfettis();
                if (animTick >= 50) {
                    animPhase = 4;
                    animTimer.stop();
                    // Montrer cinématique (labyrinthe plein écran + chemin or + bouton Passer)
                    gameWon = true;
                    showCinematic = true;
                    pauseBtn.setVisible(false);
                    passerBtn.setVisible(true);
                    repaint();
                    return;
                }
                break;
        }
        repaint();
    }

    private void lancerConfettis() {
        int exitX = (getWidth() - cols * CELL) / 2 + (cols - 1) * CELL + CELL / 2;
        int exitY = 68 + (rows - 1) * CELL + CELL / 2;
        java.util.Random rand = new java.util.Random();
        for (int i = 0; i < 80; i++) {
            float angle = (float)(rand.nextDouble() * Math.PI * 2);
            float speed = 3f + rand.nextFloat() * 7f;
            float vx = (float)(Math.cos(angle) * speed);
            float vy = (float)(Math.sin(angle) * speed) - 4f;
            Color c = CONFETTI_COLORS[rand.nextInt(CONFETTI_COLORS.length)];
            confettis.add(new Confetti(exitX, exitY, vx, vy, c));
        }
    }

    private void mettreAJourConfettis() {
        for (Confetti cf : confettis) {
            cf.x   += cf.vx;
            cf.y   += cf.vy;
            cf.vy  += 0.35f;   // gravité
            cf.vx  *= 0.98f;   // friction air
            cf.rot += cf.vrot;
        }
    }

    // -------------------------------------------------------
    // DESSIN PRINCIPAL
    // -------------------------------------------------------
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);

        int offsetX = (getWidth() - cols * CELL) / 2;
        int offsetY = 68;

        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++) {
                g2.setColor(PATH_COLOR);
                g2.fillRect(offsetX + c * CELL, offsetY + r * CELL, CELL, CELL);
            }

        // Bordure décorative autour du labyrinthe
        g2.setColor(new Color(180, 140, 50));
        g2.setStroke(new BasicStroke(2.5f));
        g2.drawRect(offsetX - 2, offsetY - 2, cols * CELL + 4, rows * CELL + 4);

        int exitX = offsetX + (cols - 1) * CELL;
        int exitY = offsetY + (rows - 1) * CELL;
        g2.setColor(new Color(212, 175, 55, 60));
        g2.fillRect(exitX, exitY, CELL, CELL);
        drawChest(g2, exitX, exitY);

        if (!joueurALaCle)
            drawKey(g2, offsetX + cleCol * CELL, offsetY + cleRow * CELL);

        // Fond des cellules : après victoire on révèle tout le labyrinthe
        if (gameWon) {
            for (int r = 0; r < rows; r++)
                for (int c = 0; c < cols; c++) {
                    g2.setColor(new Color(245, 235, 200, 80)); // teinte dorée douce
                    g2.fillRect(offsetX + c * CELL, offsetY + r * CELL, CELL, CELL);
                }
        }

        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(WALL_COLOR);
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++) {
                int x = offsetX + c * CELL, y = offsetY + r * CELL;
                if (maze.hasWall(r, c, Maze.HAUT))   g2.drawLine(x,        y,        x + CELL, y);
                if (maze.hasWall(r, c, Maze.DROITE))  g2.drawLine(x + CELL, y,        x + CELL, y + CELL);
                if (maze.hasWall(r, c, Maze.BAS))     g2.drawLine(x,        y + CELL, x + CELL, y + CELL);
                if (maze.hasWall(r, c, Maze.GAUCHE))  g2.drawLine(x,        y,        x,        y + CELL);
            }

        // Chemin solution tracé en or après victoire
        if (gameWon) drawSolutionPath(g2, offsetX, offsetY);

        // Chemin hint (temporaire, pendant le jeu)
        if (hintActif && hintPath != null) drawHintPath(g2, offsetX, offsetY);

        drawPlayer(g2, offsetX + player.getCol() * CELL, offsetY + player.getRow() * CELL);
        drawHUD(g2);
        if (visited != null && !gameWon) drawMiniMap(g2);

        // Confettis (phase 3)
        if (animPhase == 3) drawConfettis(g2);

        if (gameWon && showCinematic)            drawCinematicOverlay(g2);
        else if (gameWon && !showCinematic)      drawWinMessage(g2);
        if (paused && !gameWon && !showHelp)     drawPauseMessage(g2);
        if (showHelp  && !gameWon)               drawHelpOverlay(g2);
    }

    // -------------------------------------------------------
    // DESSIN : joueur (silhouette humaine chic)
    // -------------------------------------------------------
    private void drawPlayer(Graphics2D g2, int x, int y) {
        int cx = x + CELL / 2;
        int cy = y + CELL / 2;

        // Tête
        int headR = CELL / 7;
        g2.setColor(new Color(255, 213, 170)); // teint peau
        g2.fillOval(cx - headR, cy - CELL/3 - headR, headR * 2, headR * 2);

        // Cheveux
        g2.setColor(new Color(60, 35, 10)); // brun foncé
        g2.fillArc(cx - headR, cy - CELL/3 - headR, headR * 2, headR, 0, 180);

        // Yeux
        g2.setColor(Color.BLACK);
        g2.fillOval(cx - headR/2 - 1, cy - CELL/3 - 1, 2, 2);
        g2.fillOval(cx + headR/2 - 1, cy - CELL/3 - 1, 2, 2);

        // Corps (veste sombre élégante)
        int bodyTop = cy - CELL/3 + headR;
        int bodyH   = CELL / 3;
        g2.setColor(new Color(30, 20, 50)); // costume violet nuit
        g2.fillRoundRect(cx - CELL/6, bodyTop, CELL/3, bodyH, 3, 3);

        // Col de chemise blanc
        g2.setColor(Color.WHITE);
        g2.fillRect(cx - 2, bodyTop, 4, 5);

        // Cravate or
        g2.setColor(new Color(212, 175, 55));
        int[] txp = {cx - 1, cx + 1, cx + 2, cx, cx - 2};
        int[] typ = {bodyTop + 4, bodyTop + 4, bodyTop + 10, bodyTop + 13, bodyTop + 10};
        g2.fillPolygon(txp, typ, 5);

        // Jambes
        g2.setColor(new Color(25, 18, 40)); // pantalon
        g2.fillRect(cx - CELL/7, bodyTop + bodyH - 2, CELL/7, CELL/5);
        g2.fillRect(cx, bodyTop + bodyH - 2, CELL/7, CELL/5);
    }

    // -------------------------------------------------------
    // DESSIN : coffre (sortie) — animé lors de la victoire
    // -------------------------------------------------------
    private void drawChest(Graphics2D g2, int x, int y) {
        int sx = x + shakeOffset;  // tremblement horizontal
        int m  = 8;

        // Corps du coffre
        g2.setColor(new Color(139, 90, 43));
        g2.fillRoundRect(sx+m, y+m+8, CELL-2*m, CELL-2*m-8, 4, 4);

        // Serrure
        g2.setColor(EXIT_COLOR);
        g2.fillOval(sx + CELL/2 - 3, y + m + 16, 6, 6);

        // Couvercle avec rotation si ouverture
        if (lidAngle > 0) {
            AffineTransform old = g2.getTransform();
            // Pivot = bord bas du couvercle (charnière)
            int pivotX = sx + m;
            int pivotY = y + m + 12;
            g2.rotate(Math.toRadians(-lidAngle), pivotX, pivotY);
            g2.setColor(new Color(180, 120, 60));
            g2.fillRoundRect(sx+m, y+m, CELL-2*m, 12, 4, 4);
            g2.setColor(EXIT_COLOR);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(sx+m, y+m, CELL-2*m, 12, 4, 4);
            g2.setTransform(old);
        } else {
            g2.setColor(new Color(180, 120, 60));
            g2.fillRoundRect(sx+m, y+m, CELL-2*m, 12, 4, 4);
        }

        // Contour global
        g2.setColor(EXIT_COLOR);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(sx+m, y+m, CELL-2*m, CELL-2*m, 4, 4);
    }

    // -------------------------------------------------------
    // ALGORITHME : BFS chemin optimal (0,0) → (rows-1, cols-1)
    // -------------------------------------------------------
    private java.util.List<int[]> calculerChemin() {
        int[][] prev = new int[rows * cols][2];
        for (int[] p : prev) { p[0] = -1; p[1] = -1; }
        boolean[][] seen = new boolean[rows][cols];
        java.util.Queue<int[]> queue = new java.util.LinkedList<>();
        queue.add(new int[]{0, 0});
        seen[0][0] = true;

        int[][] dirs  = {{-1,0},{0,1},{1,0},{0,-1}};
        int[]   walls = {Maze.HAUT, Maze.DROITE, Maze.BAS, Maze.GAUCHE};

        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            int r = cur[0], c = cur[1];
            if (r == rows - 1 && c == cols - 1) break;
            for (int i = 0; i < 4; i++) {
                int nr = r + dirs[i][0], nc = c + dirs[i][1];
                if (nr < 0 || nr >= rows || nc < 0 || nc >= cols) continue;
                if (seen[nr][nc] || maze.hasWall(r, c, walls[i]))  continue;
                seen[nr][nc]  = true;
                prev[nr * cols + nc][0] = r;
                prev[nr * cols + nc][1] = c;
                queue.add(new int[]{nr, nc});
            }
        }

        // Reconstituer le chemin à rebours
        java.util.List<int[]> path = new java.util.ArrayList<>();
        int r = rows - 1, c = cols - 1;
        while (!(r == 0 && c == 0)) {
            path.add(0, new int[]{r, c});
            int[] p = prev[r * cols + c];
            if (p[0] == -1) return path; // pas de chemin (ne devrait pas arriver)
            r = p[0]; c = p[1];
        }
        path.add(0, new int[]{0, 0});
        return path;
    }

    // -------------------------------------------------------
    // DESSIN : chemin solution sur le labyrinthe (après victoire)
    // Segment 1 : départ → clé  (cyan doré)
    // Segment 2 : clé → coffre (or pur)
    // -------------------------------------------------------
    private void drawSolutionPath(Graphics2D g2, int offsetX, int offsetY) {
        if (solutionPath == null || solutionPath.size() < 2) return;

        // Trouver l'index de la cellule clé dans le chemin
        int keyIndex = -1;
        for (int i = 0; i < solutionPath.size(); i++) {
            int[] c = solutionPath.get(i);
            if (c[0] == cleRow && c[1] == cleCol) { keyIndex = i; break; }
        }
        if (keyIndex < 0) keyIndex = solutionPath.size() - 1;

        g2.setStroke(new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        for (int i = 0; i < solutionPath.size() - 1; i++) {
            int[] a = solutionPath.get(i);
            int[] b = solutionPath.get(i + 1);
            int x1 = offsetX + a[1] * CELL + CELL / 2;
            int y1 = offsetY + a[0] * CELL + CELL / 2;
            int x2 = offsetX + b[1] * CELL + CELL / 2;
            int y2 = offsetY + b[0] * CELL + CELL / 2;
            // Segment 1 : départ → clé = cyan clair
            // Segment 2 : clé → coffre = or
            if (i < keyIndex) g2.setColor(new Color(100, 210, 255, 200));
            else               g2.setColor(new Color(212, 175, 55, 210));
            g2.drawLine(x1, y1, x2, y2);
        }

        // Points sur chaque cellule
        for (int i = 0; i < solutionPath.size(); i++) {
            int[] cell = solutionPath.get(i);
            int px = offsetX + cell[1] * CELL + CELL / 2 - 3;
            int py = offsetY + cell[0] * CELL + CELL / 2 - 3;
            if (i <= keyIndex) g2.setColor(new Color(160, 230, 255, 180));
            else               g2.setColor(new Color(255, 215, 80,  180));
            g2.fillOval(px, py, 6, 6);
        }

        // Marqueur clé sur le chemin (étoile dorée)
        if (keyIndex >= 0) {
            int[] kc = solutionPath.get(keyIndex);
            int kx = offsetX + kc[1] * CELL + CELL / 2;
            int ky = offsetY + kc[0] * CELL + CELL / 2;
            g2.setColor(new Color(255, 200, 0, 220));
            g2.setStroke(new BasicStroke(2f));
            g2.fillOval(kx - 6, ky - 6, 12, 12);
            g2.setColor(new Color(100, 60, 0));
            g2.drawOval(kx - 6, ky - 6, 12, 12);
        }
    }

    // -------------------------------------------------------
    // DESSIN : mini-carte (fog of war)
    // -------------------------------------------------------
    private void drawMiniMap(Graphics2D g2) {
        final int S    = 4;          // taille d'une cellule sur la mini-carte (px)
        final int PAD  = 8;          // marge intérieure du cadre
        final int mapW = cols * S;
        final int mapH = rows * S;
        final int frameW = mapW + PAD * 2;
        final int frameH = mapH + PAD * 2 + 14;  // +14 pour le label

        // Positionner en haut à droite du panel
        int fx = getWidth() - frameW - 10;
        int fy = 70;

        // Fond du cadre — crème semi-transparent
        g2.setColor(new Color(255, 253, 248, 210));
        g2.fillRoundRect(fx, fy, frameW, frameH, 6, 6);
        // Bordure dorée
        g2.setColor(new Color(180, 140, 50, 200));
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(fx, fy, frameW, frameH, 6, 6);

        // Label "CARTE"
        g2.setFont(new Font("Monospaced", Font.BOLD, 8));
        g2.setColor(new Color(130, 100, 30));
        g2.drawString("CARTE", fx + PAD, fy + 10);

        int ox = fx + PAD;
        int oy = fy + 14;

        // Fond noir = brouillard total
        g2.setColor(new Color(20, 15, 8));
        g2.fillRect(ox, oy, mapW, mapH);

        // Dessiner les cellules visitées
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!visited[r][c]) continue;

                int cx = ox + c * S;
                int cy = oy + r * S;

                // Sol de la cellule
                g2.setColor(new Color(230, 220, 195));
                g2.fillRect(cx, cy, S, S);

                // Murs (traits fins)
                g2.setColor(new Color(80, 60, 20));
                g2.setStroke(new BasicStroke(0.8f));
                if (maze.hasWall(r, c, Maze.HAUT))
                    g2.drawLine(cx,     cy,     cx + S, cy);
                if (maze.hasWall(r, c, Maze.DROITE))
                    g2.drawLine(cx + S, cy,     cx + S, cy + S);
                if (maze.hasWall(r, c, Maze.BAS))
                    g2.drawLine(cx,     cy + S, cx + S, cy + S);
                if (maze.hasWall(r, c, Maze.GAUCHE))
                    g2.drawLine(cx,     cy,     cx,     cy + S);
            }
        }

        // Coffre (toujours visible sur la carte — objectif)
        int exC = ox + (cols - 1) * S;
        int exR = oy + (rows - 1) * S;
        g2.setColor(new Color(180, 140, 50));
        g2.fillRect(exC + 1, exR + 1, S - 1, S - 1);

        // Clé (visible seulement si pas encore ramassée)
        if (!joueurALaCle) {
            g2.setColor(new Color(212, 175, 55));
            g2.fillOval(ox + cleCol * S + 1, oy + cleRow * S + 1, S - 1, S - 1);
        }

        // Point joueur (blanc, centré)
        g2.setColor(Color.WHITE);
        g2.fillOval(ox + player.getCol() * S + 1, oy + player.getRow() * S + 1, S - 1, S - 1);
    }
    private void drawConfettis(Graphics2D g2) {
        AffineTransform old = g2.getTransform();
        for (Confetti cf : confettis) {
            g2.setColor(cf.color);
            AffineTransform at = new AffineTransform();
            at.translate(cf.x, cf.y);
            at.rotate(Math.toRadians(cf.rot));
            g2.setTransform(at);
            g2.fillRect(-(int)(cf.w/2), -(int)(cf.h/2), (int)cf.w, (int)cf.h);
        }
        g2.setTransform(old);
    }

    // -------------------------------------------------------
    // DESSIN : clé
    // -------------------------------------------------------
    private void drawKey(Graphics2D g2, int x, int y) {
        g2.setColor(KEY_COLOR);
        g2.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int cx = x + CELL / 2, cy = y + CELL / 2;
        int rayon = CELL / 7;
        g2.drawOval(cx - rayon, cy - rayon - 4, rayon * 2, rayon * 2);
        g2.drawLine(cx, cy - 4 + rayon, cx, cy + CELL / 4);
        g2.drawLine(cx, cy + 4, cx + 4, cy + 4);
        g2.drawLine(cx, cy + 8, cx + 3, cy + 8);
    }

    // -------------------------------------------------------
    // DESSIN : HUD
    // -------------------------------------------------------
    private void drawHUD(Graphics2D g2) {
        g2.setColor(new Color(255, 253, 248));
        g2.fillRect(0, 0, getWidth(), 64);
        // Ligne dorée en bas du HUD
        GradientPaint gp = new GradientPaint(0,64,new Color(140,100,20),getWidth(),64,new Color(220,185,80));
        g2.setPaint(gp);
        g2.setStroke(new BasicStroke(2));
        g2.drawLine(0, 64, getWidth(), 64);
        g2.setColor(new Color(255,253,248));

        // Titre
        g2.setFont(new Font("Serif", Font.BOLD, 16));
        g2.setColor(new Color(30, 25, 15));
        g2.drawString("LABYRINTHE  [" + nomNiveau() + "]", 14, 22);

        // Timer (haut centre-droit, laisse place au bouton pause)
        String time = String.format("%02d:%02d", secondes / 60, secondes % 60);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 13));
        g2.setColor(TIMER_COLOR);
        FontMetrics fmT = g2.getFontMetrics();
        g2.drawString(time, getWidth() - fmT.stringWidth(time) - 155, 22);

        // Ligne 2 : Dep / Score / Hints — centré
        int scoreEnCours = gameWon ? score : calculerScore();
        String info = "Dep: " + deplacements + "   Score: " + scoreEnCours
                    + "   Hints: " + hintsUtilises;
        g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
        g2.setColor(TIMER_COLOR);
        FontMetrics fmI = g2.getFontMetrics();
        g2.drawString(info, (getWidth() - fmI.stringWidth(info)) / 2, 42);

        // Statut clé (bas gauche)
        g2.setFont(new Font("SansSerif", Font.BOLD, 12));
        g2.setColor(joueurALaCle ? new Color(80, 150, 50) : new Color(180, 60, 60));
        g2.drawString(joueurALaCle ? "✓ Cle" : "✗ Cle", 14, 58);

        // Bouton hint stylisé (bas gauche, après statut clé)
        if (!gameWon) {
            int hbx = 72, hby = 46, hbw = 110, hbh = 18;
            // Fond du bouton
            Color hintBg = hintActif
                ? new Color(60, 160, 220, 220)
                : new Color(40, 120, 180, 200);
            g2.setColor(hintBg);
            g2.fillRoundRect(hbx, hby, hbw, hbh, 6, 6);
            // Bordure
            g2.setColor(new Color(100, 200, 255, 180));
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(hbx, hby, hbw, hbh, 6, 6);
            // Texte
            g2.setFont(new Font("Monospaced", Font.BOLD, 10));
            g2.setColor(Color.WHITE);
            String hLabel = hintActif
                ? "HINT ACTIF..."
                : "[ I ]  Hint  -" + HINT_COUT + "pts";
            FontMetrics fmH = g2.getFontMetrics();
            g2.drawString(hLabel, hbx + (hbw - fmH.stringWidth(hLabel)) / 2,
                          hby + hbh / 2 + fmH.getAscent() / 2 - 1);

            // Positionner le bouton pause
            positionnerBoutons();
        }
    }

    // Médaille inline dans le panneau victoire
    private void drawMedaillePanel(Graphics2D g2, int mx, int my) {
        Color medColor, rimColor;
        String medLabel;
        if (score >= 700) {
            medColor = new Color(212, 175, 55); rimColor = new Color(255, 215, 80); medLabel = "OR";
        } else if (score >= 400) {
            medColor = new Color(180, 180, 185); rimColor = new Color(220, 220, 225); medLabel = "ARG";
        } else {
            medColor = new Color(160, 100, 50); rimColor = new Color(200, 140, 80); medLabel = "BRZ";
        }
        int r = 22;
        g2.setColor(new Color(180, 50, 50));
        g2.fillRect(mx + r - 6, my - 14, 6, 16);
        g2.setColor(new Color(140, 30, 30));
        g2.fillRect(mx + r, my - 14, 6, 16);
        g2.setColor(rimColor);
        g2.fillOval(mx, my, r * 2, r * 2);
        g2.setColor(medColor);
        g2.fillOval(mx + 3, my + 3, r * 2 - 6, r * 2 - 6);
        g2.setColor(new Color(255, 255, 255, 60));
        g2.fillOval(mx + 6, my + 5, r - 4, r / 2);
        g2.setFont(new Font("Monospaced", Font.BOLD, 9));
        g2.setColor(new Color(60, 40, 10));
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(medLabel, mx + r - fm.stringWidth(medLabel) / 2, my + r + 4);
    }

    // -------------------------------------------------------
    // DESSIN : message de victoire
    // -------------------------------------------------------
    private String messagePerso() {
        // Message selon le score
        if (score >= 800) return "Impressionnant, " + username + " !";
        if (score >= 500) return "Bien joue, " + username + " !";
        if (score >= 200) return "Pas mal, " + username + " !";
        return "Continue les efforts, " + username + " !";
    }

    private void drawWinMessage(Graphics2D g2) {
        // Fond semi-transparent
        g2.setColor(new Color(0, 0, 0, 160));
        g2.fillRect(0, 0, getWidth(), getHeight());

        // Confettis encore visibles en fond
        drawConfettis(g2);

        int bw = 400, bh = 270;
        int bx = (getWidth()  - bw) / 2;
        int by = (getHeight() - bh) / 2;

        // Fond panneau
        g2.setColor(new Color(255, 253, 248));
        g2.fillRoundRect(bx, by, bw, bh, 8, 8);
        // Bordure or
        g2.setColor(new Color(180, 140, 50));
        g2.setStroke(new BasicStroke(2.5f));
        g2.drawRoundRect(bx, by, bw, bh, 20, 20);

        int ligne = by + 42, pas = 27;

        // Titre BRAVO personnalisé
        g2.setFont(new Font("Monospaced", Font.BOLD, 20));
        g2.setColor(EXIT_COLOR);
        String bravo = "✦  BRAVO !  ✦";
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(bravo, bx + (bw - fm.stringWidth(bravo)) / 2, ligne);
        ligne += pas;

        // Message personnalisé
        g2.setFont(new Font("Serif", Font.ITALIC, 15));
        g2.setColor(new Color(130, 100, 30));
        String msg = messagePerso();
        FontMetrics fmMsg = g2.getFontMetrics();
        g2.drawString(msg, bx + (bw - fmMsg.stringWidth(msg)) / 2, ligne);
        ligne += pas + 4;

        // Stats
        g2.setFont(new Font("Monospaced", Font.PLAIN, 14));
        g2.setColor(WALL_COLOR);
        g2.drawString("Niveau      : " + nomNiveau(), bx + 24, ligne); ligne += pas;
        g2.setColor(TIMER_COLOR);
        g2.drawString(String.format("Temps       : %02d:%02d", secondes/60, secondes%60),
                      bx + 24, ligne); ligne += pas;
        g2.drawString("Deplacements: " + deplacements, bx + 24, ligne); ligne += pas;
        g2.setColor(EXIT_COLOR);
        g2.setFont(new Font("Monospaced", Font.BOLD, 14));
        g2.drawString("Score final : " + score, bx + 24, ligne); ligne += pas;
        g2.setColor(new Color(212, 175, 55));
        g2.drawString("Meilleur    : " + meilleurScore, bx + 24, ligne); ligne += pas;
        g2.setColor(new Color(100, 160, 200));
        g2.drawString("Hints util. : " + hintsUtilises + "  (-" + (hintsUtilises * HINT_COUT) + " pts)", bx + 24, ligne); ligne += pas;

        // Médaille dans le panneau
        drawMedaillePanel(g2, bx + bw - 70, by + 20);

        // Hint chemin + rejouer
        g2.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g2.setColor(new Color(150, 120, 60));
        String hint2 = "Le chemin optimal est trace en or sur le labyrinthe";
        FontMetrics fm3 = g2.getFontMetrics();
        g2.drawString(hint2, bx + (bw - fm3.stringWidth(hint2)) / 2, ligne);

        // Positionner les boutons
        positionnerBoutons();
    }

    // -------------------------------------------------------
    // DESSIN : séquence cinématique victoire (labyrinthe révélé + chemin or)
    // -------------------------------------------------------
    private void drawCinematicOverlay(Graphics2D g2) {
        // Overlay sombre léger pour faire ressortir le chemin
        g2.setColor(new Color(0, 0, 0, 80));
        g2.fillRect(0, 0, getWidth(), getHeight());

        // Bande de titre en haut
        g2.setColor(new Color(20, 15, 8, 200));
        g2.fillRect(0, 0, getWidth(), 52);
        g2.setColor(new Color(180, 140, 50, 120));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(0, 52, getWidth(), 52);

        // Titre centré
        g2.setFont(new Font("Monospaced", Font.BOLD, 14));
        FontMetrics fm = g2.getFontMetrics();

        // Segment 1 : carré cyan + texte
        int cx = getWidth() / 2 - 160;
        g2.setColor(new Color(100, 210, 255));
        g2.fillRoundRect(cx, 10, 12, 12, 3, 3);
        g2.setColor(new Color(100, 210, 255));
        g2.drawString("Depart  Cle", cx + 18, 22);

        // Séparateur
        g2.setColor(new Color(180, 140, 50, 180));
        g2.drawLine(getWidth() / 2 - 5, 8, getWidth() / 2 - 5, 42);

        // Segment 2 : carré or + texte
        int ox = getWidth() / 2 + 10;
        g2.setColor(new Color(212, 175, 55));
        g2.fillRoundRect(ox, 10, 12, 12, 3, 3);
        g2.setColor(new Color(212, 175, 55));
        g2.drawString("Cle  Coffre", ox + 18, 22);

        // Sous-titre
        g2.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g2.setColor(new Color(200, 185, 140, 180));
        String sub = "Chemin optimal";
        g2.drawString(sub, getWidth() / 2 - fm.stringWidth(sub) / 2, 42);

        // Médaille
        drawMedaille(g2);

        // Positionner le bouton Passer
        positionnerBoutons();
    }

    // -------------------------------------------------------
    // DESSIN : médaille (Or/Argent/Bronze)
    // -------------------------------------------------------
    private void drawMedaille(Graphics2D g2) {
        Color medColor, rimColor;
        String medLabel;
        if (score >= 700) {
            medColor = new Color(212, 175, 55);
            rimColor = new Color(255, 215, 80);
            medLabel = "OR";
        } else if (score >= 400) {
            medColor = new Color(180, 180, 185);
            rimColor = new Color(220, 220, 225);
            medLabel = "ARGENT";
        } else {
            medColor = new Color(160, 100, 50);
            rimColor = new Color(200, 140, 80);
            medLabel = "BRONZE";
        }

        int mx = getWidth() - 85, my = 62;
        int r  = 28;

        // Ruban
        g2.setColor(new Color(180, 50, 50));
        g2.fillRect(mx + r - 8, my - 18, 8, 20);
        g2.setColor(new Color(140, 30, 30));
        g2.fillRect(mx + r,     my - 18, 8, 20);

        // Contour (halo)
        g2.setColor(rimColor);
        g2.fillOval(mx, my, r * 2, r * 2);
        // Cercle principal
        g2.setColor(medColor);
        g2.fillOval(mx + 3, my + 3, r * 2 - 6, r * 2 - 6);
        // Reflet
        g2.setColor(new Color(255, 255, 255, 60));
        g2.fillOval(mx + 7, my + 6, r - 6, r / 2);

        // Texte médaille
        g2.setFont(new Font("Monospaced", Font.BOLD, 10));
        g2.setColor(new Color(60, 40, 10));
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(medLabel, mx + r - fm.stringWidth(medLabel) / 2, my + r + 5);
    }

    // -------------------------------------------------------
    // DESSIN : chemin hint (temporaire, pendant jeu)
    // -------------------------------------------------------
    private void drawHintPath(Graphics2D g2, int offsetX, int offsetY) {
        if (hintPath == null || hintPath.size() < 2) return;
        // Couleur pulsée selon le tick
        int alpha = 120 + (int)(60 * Math.abs(Math.sin(hintTick * 0.2)));
        g2.setColor(new Color(100, 200, 255, alpha));
        g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < hintPath.size() - 1; i++) {
            int[] a = hintPath.get(i);
            int[] b = hintPath.get(i + 1);
            int x1 = offsetX + a[1] * CELL + CELL / 2;
            int y1 = offsetY + a[0] * CELL + CELL / 2;
            int x2 = offsetX + b[1] * CELL + CELL / 2;
            int y2 = offsetY + b[0] * CELL + CELL / 2;
            g2.drawLine(x1, y1, x2, y2);
        }
        // Points
        g2.setColor(new Color(150, 230, 255, alpha));
        for (int[] cell : hintPath) {
            int px = offsetX + cell[1] * CELL + CELL / 2 - 3;
            int py = offsetY + cell[0] * CELL + CELL / 2 - 3;
            g2.fillOval(px, py, 6, 6);
        }
    }

    // -------------------------------------------------------
    // LOGIQUE : demander un hint (touche I)
    // -------------------------------------------------------
    private void demanderHint() {
        if (gameWon || paused || showHelp || animPhase > 0) return;
        hintsUtilises++;
        hintActif = true;
        hintTick  = 0;

        // Calculer chemin depuis joueur vers clé (si pas ramassée) ou coffre
        int targetR, targetC;
        if (!joueurALaCle) {
            targetR = cleRow; targetC = cleCol;
        } else {
            targetR = rows - 1; targetC = cols - 1;
        }
        hintPath = calculerCheminDepuis(player.getRow(), player.getCol(), targetR, targetC);

        if (hintTimer != null) hintTimer.stop();
        hintTimer = new Timer(40, evt -> {
            hintTick++;
            if (hintTick >= HINT_DUREE) {
                hintActif = false;
                hintPath  = null;
                hintTimer.stop();
            }
            repaint();
        });
        hintTimer.start();
        repaint();
    }

    // BFS depuis (sr,sc) vers (er,ec)
    private java.util.List<int[]> calculerCheminDepuis(int sr, int sc, int er, int ec) {
        int[][] prev = new int[rows * cols][2];
        for (int[] p : prev) { p[0] = -1; p[1] = -1; }
        boolean[][] seen = new boolean[rows][cols];
        java.util.Queue<int[]> queue = new java.util.LinkedList<>();
        queue.add(new int[]{sr, sc});
        seen[sr][sc] = true;

        int[][] dirs  = {{-1,0},{0,1},{1,0},{0,-1}};
        int[]   walls = {Maze.HAUT, Maze.DROITE, Maze.BAS, Maze.GAUCHE};

        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            int r = cur[0], c = cur[1];
            if (r == er && c == ec) break;
            for (int i = 0; i < 4; i++) {
                int nr = r + dirs[i][0], nc = c + dirs[i][1];
                if (nr < 0 || nr >= rows || nc < 0 || nc >= cols) continue;
                if (seen[nr][nc] || maze.hasWall(r, c, walls[i]))  continue;
                seen[nr][nc] = true;
                prev[nr * cols + nc][0] = r;
                prev[nr * cols + nc][1] = c;
                queue.add(new int[]{nr, nc});
            }
        }
        java.util.List<int[]> path = new java.util.ArrayList<>();
        int r = er, c = ec;
        while (!(r == sr && c == sc)) {
            path.add(0, new int[]{r, c});
            int[] p = prev[r * cols + c];
            if (p[0] == -1) return path;
            r = p[0]; c = p[1];
        }
        path.add(0, new int[]{sr, sc});
        return path;
    }

    // -------------------------------------------------------
    // DESSIN : pause
    // -------------------------------------------------------
    private void drawPauseMessage(Graphics2D g2) {
        g2.setColor(new Color(248, 200, 100, 200));
        g2.fillRect(0, 0, getWidth(), getHeight());
        int bw = 380, bh = 80;
        int bx = (getWidth() - bw) / 2, by = (getHeight() - bh) / 2;
        g2.setColor(new Color(255, 253, 248));
        g2.fillRoundRect(bx, by, bw, bh, 8, 8);
        g2.setColor(WALL_COLOR);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(bx, by, bw, bh, 16, 16);
        g2.setFont(new Font("Monospaced", Font.BOLD, 16));
        g2.setColor(TIMER_COLOR);
        String m1 = "PAUSE";
        FontMetrics fm1 = g2.getFontMetrics();
        g2.drawString(m1, bx + (bw - fm1.stringWidth(m1)) / 2, by + 28);
        g2.setFont(new Font("Monospaced", Font.PLAIN, 13));
        g2.setColor(new Color(212, 175, 55)); // or
        String m2 = "Appuyez sur P pour continuer";
        FontMetrics fm2 = g2.getFontMetrics();
        g2.drawString(m2, bx + (bw - fm2.stringWidth(m2)) / 2, by + 58);
    }

    // -------------------------------------------------------
    // DESSIN : aide
    // -------------------------------------------------------
    private void drawHelpOverlay(Graphics2D g2) {
        g2.setColor(new Color(200, 180, 100, 180));
        g2.fillRect(0, 0, getWidth(), getHeight());
        int bw = Math.min(560, getWidth() - 60), bh = 320;
        int bx = (getWidth() - bw) / 2, by = (getHeight() - bh) / 2;
        g2.setColor(new Color(255, 253, 248));
        g2.fillRoundRect(bx, by, bw, bh, 8, 8);
        g2.setColor(EXIT_COLOR);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(bx, by, bw, bh, 24, 24);

        g2.setFont(new Font("Monospaced", Font.BOLD, 28));
        g2.setColor(EXIT_COLOR);
        String title = "AIDE DU JEU";
        FontMetrics fmT = g2.getFontMetrics();
        g2.drawString(title, bx + (bw - fmT.stringWidth(title)) / 2, by + 40);

        g2.setFont(new Font("Monospaced", Font.BOLD, 16));
        g2.setColor(WALL_COLOR);
        g2.drawString("COMMANDES", bx + 30, by + 80);

        g2.setFont(new Font("Monospaced", Font.PLAIN, 15));
        g2.setColor(TIMER_COLOR);
        int y = by + 110, lx = bx + 40, rx = bx + 190, gap = 26;
        g2.drawString("Fleches", lx, y); g2.drawString(": Deplacer le joueur",     rx, y); y += gap;
        g2.drawString("N",       lx, y); g2.drawString(": Nouveau jeu",            rx, y); y += gap;
        g2.drawString("P",       lx, y); g2.drawString(": Pause / Reprise",        rx, y); y += gap;
        g2.drawString("H",       lx, y); g2.drawString(": Ouvrir / Fermer l'aide", rx, y); y += gap;
        g2.drawString("I",       lx, y); g2.drawString(": Hint (-50 pts)",         rx, y); y += gap;
        g2.drawString("ESC",     lx, y); g2.drawString(": Fermer l'aide",          rx, y);

        g2.setFont(new Font("Monospaced", Font.BOLD, 16));
        g2.setColor(WALL_COLOR);
        g2.drawString("OBJECTIF", bx + 30, by + 240);
        g2.setFont(new Font("Monospaced", Font.PLAIN, 15));
        g2.setColor(TIMER_COLOR);
        g2.drawString("- Trouvez la cle doree dans le labyrinthe.", bx + 40, by + 268);
        g2.drawString("- Puis atteignez le coffre pour gagner.",    bx + 40, by + 292);
    }

    // -------------------------------------------------------
    // LOGIQUE : déplacement
    // -------------------------------------------------------
    private void tryMove(int dr, int dc) {
        if (gameWon || paused || animPhase > 0) return;
        int r = player.getRow(), c = player.getCol();
        int direction = 0;
        if      (dr == -1) direction = Maze.HAUT;
        else if (dc ==  1) direction = Maze.DROITE;
        else if (dr ==  1) direction = Maze.BAS;
        else if (dc == -1) direction = Maze.GAUCHE;

        if (!maze.hasWall(r, c, direction)) {
            player.move(dr, dc);
            deplacements++;

            // Révéler la cellule sur la mini-carte
            visited[player.getRow()][player.getCol()] = true;

            if (player.getRow() == cleRow && player.getCol() == cleCol)
                joueurALaCle = true;

            if (player.getRow() == rows - 1 && player.getCol() == cols - 1) {
                if (!joueurALaCle) {
                    JOptionPane.showMessageDialog(this,
                        "Vous devez d'abord trouver la cle !",
                        "Cle manquante", JOptionPane.WARNING_MESSAGE);
                } else {
                    timer.stop();
                    score = calculerScore();

                    // Meilleur score local
                    if (score > meilleurScore) {
                        meilleurScore = score;
                        prefs.putInt(clePrefs(), meilleurScore);
                    }

                    // ── Sauvegarde du score dans le fichier utilisateur ──
                    if (!scoreSaved) {
                        accounts.saveScore(username, nomNiveau(),
                                           score, secondes, deplacements);
                        scoreSaved = true;
                    }

                    // Lancer l'animation : coffre tremble → s'ouvre → confettis → cinématique
                    lancerAnimationVictoire();
                }
            }
            repaint();
        }
    }

    // -------------------------------------------------------
    // TIMER
    // -------------------------------------------------------
    @Override
    public void actionPerformed(ActionEvent e) {
        if (!paused) { secondes++; repaint(); }
    }

    // -------------------------------------------------------
    // CLAVIER
    // -------------------------------------------------------
    @Override
    public void keyPressed(KeyEvent e) {
        switch (e.getKeyCode()) {
            case KeyEvent.VK_UP:    tryMove(-1,  0); break;
            case KeyEvent.VK_DOWN:  tryMove( 1,  0); break;
            case KeyEvent.VK_LEFT:  tryMove( 0, -1); break;
            case KeyEvent.VK_RIGHT: tryMove( 0,  1); break;

            case KeyEvent.VK_P:
                if (!gameWon && !showHelp) {
                    paused = !paused;
                    pauseBtn.setText(paused ? "▶  Reprendre" : "⏸  Pause");
                    repaint();
                }
                break;

            case KeyEvent.VK_H:
                if (!gameWon) {
                    if (!showHelp) { pausedBeforeHelp = paused; paused = true; showHelp = true; }
                    else           { showHelp = false; paused = pausedBeforeHelp; }
                    repaint();
                }
                break;

            case KeyEvent.VK_ESCAPE:
                if (showHelp) { showHelp = false; paused = pausedBeforeHelp; repaint(); }
                break;

            case KeyEvent.VK_N:
                int nv = demanderNiveauDialog();
                if (nv > 0) {
                    niveau = nv;
                    appliquerTailleNiveau();
                    setPreferredSize(new Dimension(panelWidth(), panelHeight()));
                    Window w = SwingUtilities.getWindowAncestor(this);
                    if (w != null) w.pack();
                }
                newGame();
                break;

            case KeyEvent.VK_I:
                demanderHint();
                break;
        }
    }

    // -------------------------------------------------------
    // Boîte de dialogue : choisir le niveau
    // -------------------------------------------------------
    private int demanderNiveauDialog() {
        String[] options = {"Facile", "Moyen", "Difficile"};
        int choix = JOptionPane.showOptionDialog(this,
            "Choisissez un niveau :", "Nouveau jeu",
            JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
            null, options, options[niveau - 1]);
        return choix < 0 ? niveau : choix + 1;
    }

    @Override public void keyReleased(KeyEvent e) {}
    @Override public void keyTyped(KeyEvent e)    {}
}
