package com.cosmiclogic.rangesight.paper;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Each player's own settings in plugins/RangeSight/players/&lt;uuid&gt;.yml. Only players who changed something get a
 * file. A file that can't be read is kept as .broken-&lt;date&gt; and the player starts from the server defaults.
 */
final class PrefsStore {

    private final File folder;
    private final Logger log;
    private final Map<UUID, PlayerPrefs> loaded = new HashMap<>();

    PrefsStore(File dataFolder, Logger log) {
        this.folder = new File(dataFolder, "players");
        this.log = log;
    }

    /** The player's settings (loaded from their file the first time). */
    PlayerPrefs get(UUID id, PluginSettings settings) {
        PlayerPrefs p = loaded.get(id);
        if (p == null) {
            p = load(id, settings);
            loaded.put(id, p);
        }
        return p;
    }

    PlayerPrefs load(UUID id, PluginSettings settings) {
        PlayerPrefs p = settings.playerDefaults.copy();
        File file = file(id);
        if (!file.isFile()) {
            return p;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException | RuntimeException e) {
            File kept = new File(file.getParentFile(), file.getName() + ".broken-"
                    + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()));
            boolean moved = file.renameTo(kept);
            log.warning("players/" + file.getName() + " has a mistake (" + e.getMessage() + "). Using the default settings for "
                    + "this player" + (moved ? "; the file was kept as players/" + kept.getName() : ""));
            return p;
        }
        Map<String, String> saved = new LinkedHashMap<>();
        for (String key : yaml.getKeys(true)) {
            if (!yaml.isConfigurationSection(key)) {
                saved.put(key, String.valueOf(yaml.get(key)));
            }
        }
        List<String> problems = p.fromMap(saved, settings.limits);
        for (String problem : problems) {
            log.warning("players/" + file.getName() + ": " + problem + "; using the default for that setting");
        }
        return p;
    }

    /** Saves the player's settings (or deletes the file if they are all the server defaults). */
    void save(UUID id, PlayerPrefs p, PluginSettings settings) {
        File file = file(id);
        if (p.sameAs(settings.playerDefaults)) {
            if (file.isFile() && !file.delete()) {
                log.warning("Could not delete players/" + file.getName());
            }
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, String> e : p.toMap().entrySet()) {
            yaml.set(e.getKey(), e.getValue());
        }
        try {
            folder.mkdirs();
            yaml.save(file);
        } catch (IOException e) {
            log.warning("Could not save players/" + file.getName() + ": " + e);
        }
    }

    /** Forget loaded settings (they are re-read from the files), e.g. after /range reload. */
    void clear() {
        loaded.clear();
    }

    void unload(UUID id) {
        loaded.remove(id);
    }

    File file(UUID id) {
        return new File(folder, id + ".yml");
    }
}
