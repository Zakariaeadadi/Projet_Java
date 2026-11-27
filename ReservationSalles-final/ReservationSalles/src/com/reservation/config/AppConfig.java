package com.reservation.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Lecture de la configuration externe (config.properties).
 * Aucun paramètre (URL, mot de passe, port...) n'est écrit dans le code.
 * Recherche du fichier : 1) -Dconfig.file=... 2) dossier courant 3) dossier du jar.
 */
public final class AppConfig {
    private static final String FILE_PROPERTY = "config.file";
    private static final String FILE_NAME = "config.properties";
    private static Properties properties;

    private AppConfig() { }

    public static synchronized String get(String key) {
        String value = load().getProperty(key);
        if (value == null) {
            throw new IllegalStateException("Paramètre manquant dans " + FILE_NAME + " : " + key);
        }
        return value.trim();
    }

    public static int getInt(String key) {
        try {
            return Integer.parseInt(get(key));
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Valeur entière attendue pour " + key);
        }
    }

    private static Properties load() {
        if (properties != null) {
            return properties;
        }
        List<File> candidates = new ArrayList<>();
        String custom = System.getProperty(FILE_PROPERTY);
        if (custom != null) {
            candidates.add(new File(custom));
        }
        candidates.add(new File(FILE_NAME));
        try {
            File jar = new File(AppConfig.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File dir = jar.isDirectory() ? jar : jar.getParentFile();
            if (dir != null) {
                candidates.add(new File(dir, FILE_NAME));
                if (dir.getParentFile() != null) {
                    candidates.add(new File(dir.getParentFile(), FILE_NAME));
                }
            }
        } catch (Exception ignored) {
            // on se contente des autres emplacements
        }
        for (File f : candidates) {
            if (f.isFile()) {
                Properties p = new Properties();
                try (InputStream in = new FileInputStream(f);
                     InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    p.load(reader);
                    properties = p;
                    return p;
                } catch (IOException e) {
                    throw new IllegalStateException("Lecture impossible de " + f + " : " + e.getMessage(), e);
                }
            }
        }
        throw new IllegalStateException("Fichier " + FILE_NAME + " introuvable. Emplacements essayés : " + candidates);
    }
}
