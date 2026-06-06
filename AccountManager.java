package labyrinthgame;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Gestion des comptes et des scores.
 *
 * accounts.dat  →  username:sha256(password)
 * scores.dat    →  username|niveau|score|secondes|deplacements|date
 */
public class AccountManager {

    private static final String ACCOUNTS_FILE = "accounts.dat";
    private static final String SCORES_FILE   = "scores.dat";

    private final Map<String, String> accounts = new LinkedHashMap<>();

    public AccountManager() {
        loadAccounts();
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Comptes
    // ══════════════════════════════════════════════════════════════════════

    public boolean userExists(String username) {
        return accounts.containsKey(normalise(username));
    }

    /** @return false si le nom est déjà pris */
    public boolean register(String username, String password) {
        String key = normalise(username);
        if (accounts.containsKey(key)) return false;
        accounts.put(key, hash(password));
        saveAccounts();
        return true;
    }

    /** @return true si les identifiants sont corrects */
    public boolean login(String username, String password) {
        String stored = accounts.get(normalise(username));
        return stored != null && stored.equals(hash(password));
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Scores
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Enregistre une partie terminée pour un utilisateur.
     *
     * @param username     nom du joueur
     * @param niveau       "Facile", "Moyen" ou "Difficile"
     * @param score        score calculé
     * @param secondes     durée en secondes
     * @param deplacements nombre de mouvements
     */
    public void saveScore(String username, String niveau,
                          int score, int secondes, int deplacements) {
        String date = new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date());
        String line = normalise(username) + "|" + niveau + "|"
                    + score + "|" + secondes + "|" + deplacements + "|" + date;
        try (PrintWriter pw = new PrintWriter(new FileWriter(SCORES_FILE, true))) {
            pw.println(line);
        } catch (IOException e) {
            System.err.println("AccountManager: impossible d'écrire " + SCORES_FILE);
        }
    }

    /**
     * Retourne la liste des scores d'un utilisateur, du plus récent au plus ancien.
     * Chaque entrée : { "niveau", "score", "secondes", "deplacements", "date" }
     */
    public List<Map<String, String>> getScores(String username) {
        List<Map<String, String>> result = new ArrayList<>();
        File f = new File(SCORES_FILE);
        if (!f.exists()) return result;

        String key = normalise(username);
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] parts = line.split("\\|", 6);
                if (parts.length < 6) continue;
                if (!parts[0].equals(key)) continue;

                Map<String, String> row = new LinkedHashMap<>();
                row.put("niveau",       parts[1]);
                row.put("score",        parts[2]);
                row.put("secondes",     parts[3]);
                row.put("deplacements", parts[4]);
                row.put("date",         parts[5]);
                result.add(row);
            }
        } catch (IOException e) {
            System.err.println("AccountManager: impossible de lire " + SCORES_FILE);
        }

        Collections.reverse(result);   // plus récent en premier
        return result;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Persistance comptes
    // ══════════════════════════════════════════════════════════════════════

    private void loadAccounts() {
        File f = new File(ACCOUNTS_FILE);
        if (!f.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                int sep = line.indexOf(':');
                if (sep < 1) continue;
                accounts.put(line.substring(0, sep), line.substring(sep + 1));
            }
        } catch (IOException e) {
            System.err.println("AccountManager: impossible de lire " + ACCOUNTS_FILE);
        }
    }

    private void saveAccounts() {
        try (PrintWriter pw = new PrintWriter(new FileWriter(ACCOUNTS_FILE))) {
            for (Map.Entry<String, String> e : accounts.entrySet())
                pw.println(e.getKey() + ":" + e.getValue());
        } catch (IOException e) {
            System.err.println("AccountManager: impossible d'écrire " + ACCOUNTS_FILE);
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Utilitaires
    // ══════════════════════════════════════════════════════════════════════

    private static String normalise(String s) {
        return s == null ? "" : s.trim().toLowerCase();
    }

    private static String hash(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(password.hashCode());
        }
    }
}
