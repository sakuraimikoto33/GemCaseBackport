package net.okitsu.gemcasebackport;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** Small client-side animation state used by the display renderer. */
public final class GemCaseAnimationState {
    private static final int SWITCH_INTERVAL_MIN = 80;
    private static final int SWITCH_INTERVAL_MAX = 240;
    private static final int ANIMATION_DURATION = 40;

    private final RandomSource random;
    private final int[] slotPositions = new int[16];
    private int ticksUntilNextSwitch;
    private int animationTicks;
    private int swappingIndex1 = -1;
    private int swappingIndex2 = -1;
    private boolean animating;

    public GemCaseAnimationState(RandomSource random) {
        this.random = random;
        for (int i = 0; i < 16; i++) this.slotPositions[i] = i;
        for (int i = 0; i < 16; i++) {
            int j = random.nextInt(16);
            int tmp = this.slotPositions[i];
            this.slotPositions[i] = this.slotPositions[j];
            this.slotPositions[j] = tmp;
        }
        this.ticksUntilNextSwitch = this.randomInterval();
    }

    public void tick(int activeGemCount, boolean playerNearby) {
        if (activeGemCount < 4) return;
        if (this.animating) {
            if (++this.animationTicks >= ANIMATION_DURATION) {
                int tmp = this.slotPositions[this.swappingIndex1];
                this.slotPositions[this.swappingIndex1] = this.slotPositions[this.swappingIndex2];
                this.slotPositions[this.swappingIndex2] = tmp;
                this.animating = false;
                this.ticksUntilNextSwitch = this.randomInterval();
            }
        }
        else if (playerNearby && --this.ticksUntilNextSwitch <= 0) {
            this.swappingIndex1 = this.random.nextInt(activeGemCount);
            this.swappingIndex2 = this.random.nextInt(activeGemCount);
            if (this.swappingIndex1 == this.swappingIndex2) this.swappingIndex2 = (this.swappingIndex2 + 1) % activeGemCount;
            this.animationTicks = 0;
            this.animating = true;
        }
    }

    public PositionInfo getPosition(int index, float partialTick) {
        int base = this.slotPositions[index];
        if (!this.animating || (index != this.swappingIndex1 && index != this.swappingIndex2)) return new PositionInfo(base, 0, 0);
        float progress = Mth.clamp((this.animationTicks + partialTick) / (float) ANIMATION_DURATION, 0, 1);
        progress = progress * progress * (3 - 2 * progress);
        int target = index == this.swappingIndex1 ? this.slotPositions[this.swappingIndex2] : this.slotPositions[this.swappingIndex1];
        float dx = (target % 4 - base % 4) * progress;
        float dz = (target / 4 - base / 4) * progress;
        return new PositionInfo(base, dx, dz);
    }

    private int randomInterval() {
        return SWITCH_INTERVAL_MIN + this.random.nextInt(SWITCH_INTERVAL_MAX - SWITCH_INTERVAL_MIN);
    }

    public record PositionInfo(int baseSlot, float offsetX, float offsetZ) {}
}
