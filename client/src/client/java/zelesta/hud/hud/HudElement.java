package zelesta.hud.hud;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.setting.ActionSetting;
import zelesta.hud.setting.ChoiceSetting;
import zelesta.hud.setting.NumberSetting;
import zelesta.hud.setting.Setting;

@Environment(EnvType.CLIENT)
public abstract class HudElement extends HudModule {
    private static final String ZELESTA_HUD_STYLE = "zelesta.hud.style";
    private static final double MAX_COORDINATE = 8192.0;
    private static final String ZELESTA_HUD_PLACEMENT = "zelesta.hud.placement";
    public static final float MIN_SCALE = 0.5F;
    public static final float MAX_SCALE = 3.0F;
    private final ChoiceSetting<Anchor> anchor;
    private final NumberSetting x;
    private final NumberSetting y;
    private final NumberSetting scale;
    public final Spring presence = new Spring(0.0, 0.28, 1.0);
    final Spring animatedWidth = new Spring(0.0, 0.34, 0.9);
    final Spring animatedHeight = new Spring(0.0, 0.34, 0.9);
    final Spring animatedX = new Spring(0.0, 0.34, 0.9);
    final Spring animatedY = new Spring(0.0, 0.34, 0.9);
    final Spring animatedScale = new Spring(1.0, 0.34, 0.9);
    final Spring lift = new Spring(0.0, 0.3, 0.58);
    private final Spring visibilitySpring = new Spring(1.0, 0.24, 1.0);
    private boolean movedLastFrame;
    private boolean movedThisFrame;
    final Spring dim = new Spring(0.0, 0.3, 0.9);
    final Spring pushX = new Spring(0.0, 0.36, 0.92);
    final Spring pushY = new Spring(0.0, 0.36, 0.92);
    int pushSide;
    float homeX;
    float homeY;
    float drawnScale = 1.0F;
    float drawnScaleFactor = 1.0F;
    boolean measured;
    boolean placed;
    boolean justEnabled;
    final float[] bounds = new float[4];
    float innerWidth;
    float contentHeight;
    float restingContentHeight;
    float smallestContentHeight;
    private PieceLayout pieceLayout;
    private int ownSettingsStart;
    private int ownSettingsEnd = -1;
    private boolean customPosition = false;

    protected HudElement(String text, boolean flag3, Anchor anchor, float f, float f2) {
        super(text, HudCategory.HUD, flag3);
        this.section("placement_hud", 57633);
        this.scale = this.add(new NumberSetting("scale", 100.0, 50.0, 300.0, 1.0, "zelesta.unit.percent")).translatedAs(ZELESTA_HUD_STYLE);
        this.add(new ActionSetting("reset_position", 57672, () -> {
            this.resetPlacement();
            this.setScale(1.0F);
        })).translatedAs(ZELESTA_HUD_PLACEMENT);
        this.anchor = this.add(new ChoiceSetting<>("anchor", anchor)).visibleWhen(() -> false);
        this.x = this.add(new NumberSetting("x", f, -8192.0, MAX_COORDINATE, 0.5, "")).visibleWhen(() -> false);
        this.y = this.add(new NumberSetting("y", f2, -8192.0, MAX_COORDINATE, 0.5, "")).visibleWhen(() -> false);
        this.section("");
        this.ownSettingsStart = this.settings().size();
    }

    @Override
    protected void onRegistered() {
        this.ownSettingsEnd = this.settings().size();
    }

    public final List<Setting<?>> ownSettings() {
        List<Setting<?>> settings = this.settings();
        return settings.subList(Math.min(this.ownSettingsStart, settings.size()), this.ownSettingsEnd < 0 ? settings.size() : this.ownSettingsEnd);
    }

    public final PieceLayout pieceLayout() {
        return this.pieceLayout;
    }

    protected final PieceLayout.Builder pieces() {
        this.section("layout", 58010);
        return new PieceLayout.Builder(this);
    }

    final void addPiece(Setting<?> option) {
        this.add(option);
    }

    final void finishPieces(PieceLayout pieceLayout) {
        this.section("");
        this.pieceLayout = pieceLayout;
    }

    protected abstract PieceSize measure(HudContext hudContext);

    protected abstract void render(HudContext hudContext, float f, float f2);

    protected boolean hasEnoughInfo(HudContext hudContext) {
        return true;
    }

    protected float minimumStackHeight() {
        return 1.0F;
    }

    protected float[] trackedPosition(HudContext hudContext, float f, float f2, float f3, float f4) {
        return null;
    }

    protected boolean drawsBackground() {
        return true;
    }

    protected boolean popsIn() {
        return true;
    }

    final boolean settling() {
        return this.reshaping()
            || isInMotion(this.pushX)
            || isInMotion(this.pushY)
            || isInMotion(this.lift)
            || this.presence.getFloat() < 0.995F;
    }

    final void markMotion() {
        this.movedThisFrame = true;
    }

    final void rollMotion() {
        this.movedLastFrame = this.movedThisFrame;
        this.movedThisFrame = false;
        if (!this.movedLastFrame && !this.settling()) {
            this.visibilitySpring.setOwner(1.0);
        } else {
            this.visibilitySpring.snap(0.0);
        }
    }

    final float crispness() {
        return Math.clamp(this.visibilitySpring.getFloat(), 0.0F, 1.0F);
    }

    final boolean reshaping() {
        return isInMotion(this.animatedX)
            || isInMotion(this.animatedY)
            || isInMotion(this.animatedWidth)
            || isInMotion(this.animatedHeight)
            || isInMotion(this.animatedScale);
    }

    final void clearPush() {
        this.pushX.snap(0.0);
        this.pushY.snap(0.0);
        this.pushSide = 0;
    }

    private static boolean isInMotion(Spring spring) {
        return Math.abs(spring.velocity()) > 0.02 || Math.abs(spring.get() - spring.owner()) > 0.01;
    }

    protected float popScale(float f) {
        return 1.0F;
    }

    final float displayScale(float f) {
        return this.popScale(f);
    }

    public final void kick(double d) {
        if (Math.abs(this.lift.velocity()) < Math.abs(d) * 0.5) {
            this.lift.push(d);
        }
    }

    protected float defaultRoundness() {
        return 0.45F;
    }

    protected Background defaultBackground() {
        return Background.GLASS;
    }

    public final Anchor anchor() {
        return this.anchor.get();
    }

    public final float x() {
        return this.x.floatValue();
    }

    public final float y() {
        return this.y.floatValue();
    }

    public final boolean isCustomPosition() {
        return this.customPosition;
    }

    public final void setCustomPosition(boolean customPosition) {
        this.customPosition = customPosition;
    }

    public final void place(Anchor anchor, float f, float f2) {
        this.customPosition = true;
        this.anchor.setter(anchor);
        this.x.setter((double)f);
        this.y.setter((double)f2);
    }

    public final void snapPosition(float previousPosition, float previousPosition2) {
        this.animatedX.snap(previousPosition);
        this.animatedY.snap(previousPosition2);
    }

    public final void resetPlacement() {
        this.customPosition = false;
        this.anchor.clearCurrent();
        this.x.clearCurrent();
        this.y.clearCurrent();
    }

    public final Background background() {
        return this.defaultBackground();
    }

    public final int backgroundColor() {
        return -1072425960;
    }

    public final float roundness() {
        return this.defaultRoundness();
    }

    public final boolean shadow() {
        return true;
    }

    public final float scaleFactor() {
        return this.scale.floatValue() / 100.0F;
    }

    public final void setScale(float scale) {
        this.scale.setter((double)Math.round(Math.clamp(scale, MIN_SCALE, MAX_SCALE) * 100.0F));
    }

    public final float[] bounds() {
        return this.bounds;
    }

    @Override
    public void onConfigLoaded() {
        super.onConfigLoaded();
        this.placed = false;
        this.measured = false;
        this.restingContentHeight = 0.0F;
        this.smallestContentHeight = 0.0F;
    }

    @Environment(EnvType.CLIENT)
    public static enum Background {
        GLASS,
        SOLID,
        NONE;
    }
}
