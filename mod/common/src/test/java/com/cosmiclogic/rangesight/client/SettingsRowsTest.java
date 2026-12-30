package com.cosmiclogic.rangesight.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Builds every page of the settings and the quick menu, on an old and a new Minecraft, and presses every button. */
class SettingsRowsTest {

    @TempDir
    Path dir;

    @Test
    void everyPageOpensAndEveryButtonWorks() {
        List<String> pages = new ArrayList<>(Arrays.asList(SettingsRows.PAGES));
        pages.addAll(Arrays.asList(SettingsRows.TOOLS));
        pages.add(SettingsRows.QUICK);
        for (int[] mc : new int[][]{{1, 12, 2}, {1, 21, 1}, {26, 4, 1}}) {
            for (String page : pages) {
                RangeConfig config = new RangeConfig(dir);
                config.load();
                List<SettingsRows.Spec> rows = SettingsRows.build(config, mc, page, new Host());
                assertFalse(rows.isEmpty(), page);
                for (SettingsRows.Spec spec : rows) {
                    assertNotNull(spec.label(), page);
                    spec.color();
                    if (spec.active && spec.press != null) {
                        spec.press.run();
                        assertNotNull(spec.label(), page);
                    }
                }
            }
        }
    }

    private static final class Host implements SettingsRows.Host {
        @Override
        public String tr(String key, Object... args) {
            return key + Arrays.toString(args);
        }

        @Override
        public void showPage(String page) {
        }

        @Override
        public void preview() {
        }

        @Override
        public boolean canPreview() {
            return true;
        }

        @Override
        public void close() {
        }

        @Override
        public RangeStats stats() {
            return RangeStats.EMPTY;
        }
    }
}
