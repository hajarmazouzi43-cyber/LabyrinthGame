package labyrinthgame;

import javax.swing.*;

public class GameWindow extends JFrame {

    public GameWindow(int niveau, AccountManager accounts,
                      String username, Runnable onRetour) {
        setTitle("Jeu de Labyrinthe  —  " + username);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        GamePanel panel = new GamePanel(niveau, accounts, username, onRetour);
        add(panel);
        pack();
        setLocationRelativeTo(null);
    }
}
