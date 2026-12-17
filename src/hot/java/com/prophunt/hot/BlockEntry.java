package com.prophunt.hot;

import net.minecraft.class_2487;
import net.minecraft.class_2680;

public final class BlockEntry {
    public final int dx;
    public final int dy;
    public final int dz;
    public final class_2680 state;
    public final class_2487 blockEntityNbt;

    public BlockEntry(int dx, int dy, int dz, class_2680 state, class_2487 blockEntityNbt) {
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
        this.state = state;
        this.blockEntityNbt = blockEntityNbt;
    }
}
