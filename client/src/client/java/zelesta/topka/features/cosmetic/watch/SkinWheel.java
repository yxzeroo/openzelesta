package zelesta.topka.features.cosmetic.watch;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;
import zelesta.topka.features.cosmetic.CosmeticManager;
import zelesta.topka.features.cosmetic.CosmeticSlot;
import zelesta.topka.features.cosmetic.CosmeticSounds;
import zelesta.topka.features.cosmetic.skin.SkinAddon;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class SkinWheel {
    public static final SkinWheel INSTANCE = new SkinWheel();
    private static final long OPEN_MILLIS = 500L;
    private static final long CLOSE_MILLIS = 500L;
    private static final long PRESS_MILLIS = 400L;
    private static final long CHARGE_MILLIS = 180L;
    private static final long FLASH_FADE_MILLIS = 420L;
    private static final long ACTIVATE_MILLIS = 1000L;
    private static final long SWAP_MILLIS = 240L;
    private static final long IDLE_CLOSE_MILLIS = 7000L;
    private static final long LONG_NEG_9223372036854775808 = Long.MIN_VALUE;
    private static final float DIAL_STEP_DEGREES = 90.0F;
    private static final float DIAL_EASE_RATE = 0.014F;
    private static final float MAX_FRAME_MILLIS = 120.0F;
    private static final float DIAL_PRESS_DEGREES = 8.0F;
    private static final String DEFAULT = "Default";
    private static final float OPEN_VOLUME = 0.5F;
    private static final float CLOSE_VOLUME = 0.45F;
    private static final float CYCLE_VOLUME = 0.6F;
    private static final float TRANSFORM_VOLUME = 0.55F;
    private static final float CYCLE_UP_PITCH = 1.06F;
    private static final float CYCLE_DOWN_PITCH = 0.94F;
    private static final int CYCLE_SOUND_COUNT = 4;
    private static final float LABEL_FONT_SIZE = 10.0F;
    private static final float LABEL_PADDING_X = 6.0F;
    private static final float LABEL_PADDING_Y = 3.5F;
    private static final float LABEL_HEIGHT_FRACTION = 0.6F;
    private static final float LABEL_BACKGROUND_ALPHA = 0.45F;
    private static final float LABEL_CORNER_RADIUS = 3.0F;
    private final List<SkinAddon> skins = SkinAddon.ALL;
    private Phase phase = Phase.CLOSED;
    private long measuringTimeMs2;
    private long lastInteractionTime;
    private long lastFrameTime;
    private long measuringTimeMs = Long.MIN_VALUE;
    private int selectedIndex;
    private int previousIndex;
    private int spinDirection = 1;
    private int cycleSoundIndex;
    private float targetDialAngle;
    private float currentDialAngle;
    private float openAmount;
    private boolean selectionApplied;

    private SkinWheel() {
    }

    public static boolean rendersHands() {
        return CosmeticManager.skinWheelEnabled() && INSTANCE.isActive();
    }

    public static boolean blocksInteraction() {
        return CosmeticManager.skinWheelEnabled()
            && INSTANCE.phase != Phase.CLOSED
            && INSTANCE.phase != Phase.CLOSING;
    }

    public boolean isActive() {
        return this.phase != Phase.CLOSED;
    }

    public boolean acceptsInput() {
        return this.phase == Phase.OPENING || this.phase == Phase.OPEN;
    }

    public void onKey(int i) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (CosmeticManager.skinWheelEnabled() && client.currentScreen == null && client.player != null) {
            int skinWheelKey = CosmeticManager.skinWheelKey();
            if (skinWheelKey != -1 && i == skinWheelKey) {
                boolean flag2 = !this.acceptsInput();
                this.toggle();
                playSound(flag2 ? "watch.arm_open" : "watch.arm_close", flag2 ? 0.5F : 0.45F, 1.0F);
                playSound(flag2 ? "watch.activate" : "watch.deactivate", flag2 ? 0.5F : 0.45F, 1.0F);
            } else if (this.acceptsInput()) {
                if (i == 0) {
                    if (this.activate()) {
                        playSound("watch.arm_open", 0.5F, 1.0F);
                    }
                } else if (i == 1) {
                    this.close();
                    playSound("watch.arm_close", 0.45F, 1.0F);
                    playSound("watch.deactivate", 0.45F, 1.0F);
                }
            }
        }
    }

    public boolean onScroll(double d) {
        if (CosmeticManager.skinWheelEnabled() && this.acceptsInput() && MinecraftClient.getInstance().currentScreen == null) {
            if (this.cycle(d)) {
                this.cycleSoundIndex = (this.cycleSoundIndex + 1) % CYCLE_SOUND_COUNT;
                playSound("watch.cycle_" + (this.cycleSoundIndex + 1), 0.6F, d > 0.0 ? CYCLE_UP_PITCH : CYCLE_DOWN_PITCH);
            }

            return true;
        } else {
            return false;
        }
    }

    private void toggle() {
        if (this.phase == Phase.CLOSED || this.phase == Phase.CLOSING) {
            this.open();
        } else if (this.acceptsInput()) {
            this.close();
        }
    }

    private void open() {
        if (this.phase != Phase.ACTIVATING) {
            this.selectEquipped();
            this.previousIndex = this.selectedIndex;
            this.measuringTimeMs = Long.MIN_VALUE;
            this.enterPhase(Phase.OPENING);
        }
    }

    public void close() {
        if (this.phase != Phase.CLOSED && this.phase != Phase.CLOSING) {
            this.enterPhase(Phase.CLOSING);
        }
    }

    public void reset() {
        this.phase = Phase.CLOSED;
        this.openAmount = 0.0F;
        this.targetDialAngle = 0.0F;
        this.currentDialAngle = 0.0F;
        this.measuringTimeMs = Long.MIN_VALUE;
        this.selectionApplied = false;
    }

    private boolean cycle(double d) {
        if (d != 0.0 && this.acceptsInput() && !this.skins.isEmpty()) {
            int spinDirection = d > 0.0 ? -1 : 1;
            this.previousIndex = this.selectedIndex;
            this.selectedIndex = Math.floorMod(this.selectedIndex + spinDirection, this.skins.size() + 1);
            this.spinDirection = spinDirection;
            this.targetDialAngle += DIAL_STEP_DEGREES * spinDirection;
            this.measuringTimeMs = Util.getMeasuringTimeMs();
            this.lastInteractionTime = this.measuringTimeMs;
            return true;
        } else {
            return false;
        }
    }

    private boolean activate() {
        if (!this.acceptsInput()) {
            return false;
        } else {
            this.selectionApplied = false;
            this.enterPhase(Phase.ACTIVATING);
            return true;
        }
    }

    public void update() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || !CosmeticManager.skinWheelEnabled()) {
            this.reset();
        } else if (client.currentScreen != null && this.acceptsInput()) {
            this.close();
        } else {
            if (this.phase == Phase.OPEN && Util.getMeasuringTimeMs() - this.lastInteractionTime > IDLE_CLOSE_MILLIS) {
                this.close();
            }
        }
    }

    public void advance() {
        long measuringTimeMs = Util.getMeasuringTimeMs();
        float f = this.lastFrameTime == 0L ? 0.0F : Math.min((float)(measuringTimeMs - this.lastFrameTime), MAX_FRAME_MILLIS);
        this.lastFrameTime = measuringTimeMs;
        long l = measuringTimeMs - this.measuringTimeMs2;
        switch (this.phase) {
            case CLOSED:
                this.openAmount = 0.0F;
                break;
            case OPENING:
                this.openAmount = WatchArm.raise(l, 500L);
                if (l >= 500L) {
                    this.enterPhase(Phase.OPEN);
                    this.openAmount = 1.0F;
                }
                break;
            case OPEN:
                this.openAmount = 1.0F;
                break;
            case ACTIVATING:
                this.openAmount = 1.0F;
                if (!this.selectionApplied && l >= 400L) {
                    this.applySelection();
                }

                if (l >= ACTIVATE_MILLIS) {
                    this.enterPhase(Phase.CLOSING);
                }
                break;
            case CLOSING:
                this.openAmount = 1.0F - WatchArm.retract(l, 500L);
                if (l >= 500L) {
                    this.phase = Phase.CLOSED;
                    this.openAmount = 0.0F;
                }
        }

        this.currentDialAngle = this.currentDialAngle + (this.targetDialAngle - this.currentDialAngle) * (1.0F - (float)Math.exp(-f * DIAL_EASE_RATE));
    }

    public float openAmount() {
        return this.openAmount;
    }

    public float dialAngle() {
        return this.currentDialAngle - this.pressProgress() * DIAL_PRESS_DEGREES * this.spinDirection;
    }

    public float pressProgress() {
        if (this.phase != Phase.ACTIVATING) {
            return 0.0F;
        } else {
            long l = Util.getMeasuringTimeMs() - this.measuringTimeMs2;
            return l >= 400L ? 1.0F : WatchArm.ease(l, 400L);
        }
    }

    public float chargeProgress() {
        if (this.phase != Phase.ACTIVATING) {
            return 0.0F;
        } else {
            long l = Util.getMeasuringTimeMs() - this.measuringTimeMs2;
            return l < 400L ? 0.0F : WatchArm.ease(l - 400L, 180L);
        }
    }

    public float flashAmount() {
        if (this.phase != Phase.ACTIVATING) {
            return 0.0F;
        } else {
            long l = Util.getMeasuringTimeMs() - this.measuringTimeMs2;
            if (l < 400L) {
                return 0.0F;
            } else {
                long l2 = l - 400L;
                if (l2 < 180L) {
                    return WatchArm.ease(l2, 180L);
                } else {
                    long l3 = l2 - 180L;
                    return l3 >= 420L ? 0.0F : 1.0F - WatchArm.ease(l3, 420L);
                }
            }
        }
    }

    public float swapProgress() {
        if (this.measuringTimeMs == Long.MIN_VALUE) {
            return 1.0F;
        } else {
            long l = Util.getMeasuringTimeMs() - this.measuringTimeMs;
            return l >= 240L ? 1.0F : WatchArm.ease(l, 240L);
        }
    }

    public int spinDirection() {
        return this.spinDirection;
    }

    public SkinAddon selectedSkin() {
        return this.skinAt(this.selectedIndex);
    }

    public String selectedLabel() {
        SkinAddon selectedSkin = this.selectedSkin();
        return selectedSkin == null ? DEFAULT : selectedSkin.displayName();
    }

    private SkinAddon skinAt(int i) {
        int i2 = i - 1;
        return i2 >= 0 && i2 < this.skins.size() ? this.skins.get(i2) : null;
    }

    private void enterPhase(Phase phase) {
        this.phase = phase;
        this.measuringTimeMs2 = Util.getMeasuringTimeMs();
        this.lastInteractionTime = this.measuringTimeMs2;
    }

    private void selectEquipped() {
        SkinAddon skinAddon = CosmeticManager.equipped(CosmeticSlot.SKINS);
        this.selectedIndex = skinAddon == null ? 0 : this.skins.indexOf(skinAddon) + 1;
    }

    private void applySelection() {
        this.selectionApplied = true;
        SkinAddon selectedSkin = this.selectedSkin();
        if (selectedSkin == null) {
            CosmeticManager.unequip(CosmeticSlot.SKINS);
        } else {
            CosmeticManager.equip(selectedSkin);
        }

        playSound("watch.arm_close", 0.5F, 1.0F);
        playSound(selectedSkin == null ? "watch.detransform" : "watch.transform", TRANSFORM_VOLUME, 1.0F);
    }

    private static void playSound(String text, float volume, float pitch) {
        CosmeticSounds.play(text, volume, pitch);
    }

    public void renderLabel() {
        float openAmount = this.openAmount;
        if (!(openAmount <= 0.0F) && CosmeticManager.skinWheelEnabled()) {
            MinecraftClient client = MinecraftClient.getInstance();
            float f = 2.0F / client.getWindow().getScaleFactor();
            float f2 = client.getWindow().getScaledWidth() / f;
            float f3 = client.getWindow().getScaledHeight() / f;
            ClientFont sf_bold = Fonts.sf_bold;
            String selectedLabel = this.selectedLabel();
            float f4 = sf_bold.getWidth(selectedLabel, 10.0F) + 12.0F;
            float f5 = sf_bold.getHeight(10.0F) + 7.0F;
            float f6 = (f2 - f4) / 2.0F;
            float f7 = f3 * 0.6F;
            Draw2D.rect(f6, f7, f4, f5, ColorUtil.reAlphaInt(0, Math.round(114.75F * openAmount)), LABEL_CORNER_RADIUS);
            sf_bold.draw(selectedLabel, f6 + LABEL_PADDING_X, f7 + LABEL_PADDING_Y, 10.0F, ColorUtil.reAlphaInt(16777215, Math.round(255.0F * openAmount)));
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Phase {
        CLOSED,
        OPENING,
        OPEN,
        ACTIVATING,
        CLOSING;
    }
}
