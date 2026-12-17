package com.prophunt.shell;

import net.minecraft.class_1792;
import net.minecraft.class_1799;

/**
 * Distinct glowing wand item registered once in the static shell.
 */
public class SelectionWandItem extends class_1792 {
    public SelectionWandItem(class_1792.class_1793 settings) {
        super(settings);
    }

    @Override
    public boolean method_7886(class_1799 stack) {
        // hasGlint() -> gives the stick an enchanted shimmer so it stands out from regular sticks
        return true;
    }
}
