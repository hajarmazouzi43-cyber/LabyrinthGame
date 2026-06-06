package labyrinthgame;

import javax.swing.*;

public class Main {

    private static AccountManager accounts;
    private static String         currentUser;

    public static void main(String[] args) {
        accounts = new AccountManager();
        SwingUtilities.invokeLater(Main::showAuth);
    }

    // ── 1. Écran de connexion ─────────────────────────────────────────────
    private static void showAuth() {
        AuthWindow auth = new AuthWindow(accounts, username -> {
            currentUser = username;
            showScoreboard();
        });
        auth.setVisible(true);
    }

    // ── 2. Tableau de bord ────────────────────────────────────────────────
    private static void showScoreboard() {
        ScoreboardWindow sb = new ScoreboardWindow(
            accounts,
            currentUser,
            Main::showAuth,      // onLogout → retour connexion
            Main::showLevelPicker // onPlay  → choix de niveau
        );
        sb.setVisible(true);
    }

    // ── 3. Choix du niveau puis lancement ─────────────────────────────────
    private static void showLevelPicker() {
        String[] options = {"Facile", "Moyen", "Difficile"};
        int choix = JOptionPane.showOptionDialog(
            null,
            "Choisissez un niveau :",
            "Nouveau jeu",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.QUESTION_MESSAGE,
            null,
            options,
            options[1]   // défaut : Moyen
        );
        if (choix < 0) {
            // L'utilisateur a fermé → retour au tableau de bord
            showScoreboard();
            return;
        }
        int niveau = choix + 1;   // 1=Facile, 2=Moyen, 3=Difficile
        showGame(niveau);
    }

    // ── 4. Partie ─────────────────────────────────────────────────────────
    private static void showGame(int niveau) {
        GameWindow gw = new GameWindow(
            niveau,
            accounts,
            currentUser,
            () -> SwingUtilities.invokeLater(Main::showScoreboard)
        );
        gw.setVisible(true);
    }
}
