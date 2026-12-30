package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeSight;
import com.cosmiclogic.rangesight.RangeType;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.List;

/**
 * Finds numpad keys by Minecraft's own key names. The numbers behind the keys changed in Minecraft 26.3 (GLFW key
 * numbers before, SDL scancodes since), the names did not.
 */
final class KeyNames {

    private static final String KEYBOARD = "key.keyboard.";

    private KeyNames() {
    }

    /** Minecraft's name for a numpad key given as its GLFW number (320-329 = numpad 0-9, 330 = numpad ., 331 = numpad /, 332 = numpad *, 333 = numpad -, 334 = numpad +, 335 = numpad Enter). */
    static String name(int glfw) {
        return KEYBOARD + "keypad." + (glfw == 330 ? "decimal" : glfw == 331 ? "divide" : glfw == 332 ? "multiply"
                : glfw == 333 ? "subtract" : glfw == 334 ? "add" : glfw == 335 ? "enter" : String.valueOf(glfw - 320));
    }

    /** Minecraft's name for no key at all. */
    private static final String NONE = KEYBOARD + "unknown";

    private static InputConstants.Key key(int glfw) {
        InputConstants.Type.values(); // loads the key names
        return InputConstants.getKey(name(glfw));
    }

    /** The number this Minecraft version uses for a numpad key. An unknown name leaves the key unbound, never a crash. */
    static int code(int glfw) {
        try {
            return key(glfw).getValue();
        } catch (IllegalArgumentException e) {
            RangeSight.LOG.warn("Range Sight: this Minecraft version has no key called {}, set it in Controls", name(glfw));
            return InputConstants.UNKNOWN.getValue();
        }
    }

    /**
     * Range Sight 1.1.0 saved keys that don't exist (key.keyboard.320 to 330) in options.txt on 26.3. Those go back to
     * the default; a key the player picked is never touched. Older versions give these numbers a real name, so nothing
     * changes there.
     */
    static void repair(Minecraft mc, List<KeyMapping> keys) {
        boolean changed = false;
        for (KeyMapping mapping : keys) {
            if (isOldNumber(mapping.saveString())) {
                mapping.setKey(mapping.getDefaultKey());
                changed = true;
            }
        }
        if (changed) {
            KeyMapping.resetMapping();
            mc.options.save();
            RangeSight.LOG.info("Range Sight: put keys saved by an older version back to the numpad");
        }
    }

    static boolean isOldNumber(String saved) {
        return saved.matches("key\\.keyboard\\.3(2[0-9]|30)");
    }

    /** Automatic test: null if every key has the right default, or what is wrong. */
    static String check(Minecraft mc, List<KeyMapping> keys) {
        for (KeyMapping mapping : keys) {
            String now = mapping.getDefaultKey().getName();
            String right = mapping.getName().equals(RangeType.KEY_SLICE) || mapping.getName().equals(RangeType.KEY_SLIME)
                    || mapping.getName().equals(RangeType.KEY_PORTALS) ? NONE : name(expected(mapping.getName()));
            if (!right.equals(now)) {
                return mapping.getName() + " is " + now + ", expected " + right;
            }
            if (isOldNumber(mapping.saveString())) {
                return mapping.getName() + " still uses " + mapping.saveString();
            }
        }
        // What 1.1.0 left in options.txt on 26.3: must end up on the numpad again.
        KeyMapping all = keys.stream().filter(k -> k.getName().equals(RangeType.KEY_ALL)).findFirst().get();
        all.setKey(InputConstants.getKey(KEYBOARD + RangeType.KEY_ALL_DEFAULT));
        repair(mc, keys);
        if (!name(RangeType.KEY_ALL_DEFAULT).equals(all.saveString())) {
            return "an old saved key was not repaired, still " + all.saveString();
        }
        return null;
    }

    private static int expected(String mapping) {
        if (mapping.equals(RangeType.KEY_ALL)) {
            return RangeType.KEY_ALL_DEFAULT;
        }
        if (mapping.equals(RangeType.KEY_SETTINGS)) {
            return RangeType.KEY_SETTINGS_DEFAULT;
        }
        if (mapping.equals(RangeType.KEY_HUD)) {
            return RangeType.KEY_HUD_DEFAULT;
        }
        if (mapping.equals(RangeType.KEY_QUICK)) {
            return RangeType.KEY_QUICK_DEFAULT;
        }
        if (mapping.equals(RangeType.KEY_NEXT_SET)) {
            return RangeType.KEY_NEXT_SET_DEFAULT;
        }
        if (mapping.equals(RangeType.KEY_PICK)) {
            return RangeType.KEY_PICK_DEFAULT;
        }
        for (RangeType type : RangeType.values()) {
            if (type.keyName().equals(mapping)) {
                return type.defaultKey;
            }
        }
        throw new IllegalStateException("unknown key " + mapping);
    }

    /** Automatic test: a press of a numpad key, as Minecraft reports it. */
    static void pressDefault(int glfw) {
        KeyMapping.click(key(glfw));
    }
}
