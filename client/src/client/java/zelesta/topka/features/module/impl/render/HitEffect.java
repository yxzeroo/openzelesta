package zelesta.topka.features.module.impl.render;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.BillboardEffects;
import zelesta.topka.other.utils.render.GlassRipplePipeline;
import zelesta.topka.other.utils.render.GlowSceneRenderer;
import zelesta.topka.other.utils.render.shader.ScanWorldRenderer;

@ModuleInfo(
    name = "Hit Effect",
    desc = "Custom hit visual FX",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class HitEffect extends Module {
    private static final int MAX_BUBBLES = 8;
    private static final int NORMAL_TINT_COLOR = 15267071;
    private static final float NORMAL_TINT_AMOUNT = 0.12F;
    private static final float FROST_SCALE = 10.0F;
    private static final float DOUBLE_RIPPLE_DELAY = 0.25F;
    private static final Identifier BUBBLE_SPRITE_1 = Identifier.of("client", "textures/effects/bubble_1.png");
    private static final Identifier BUBBLE_SPRITE_2 = Identifier.of("client", "textures/effects/bubble_2.png");
    private static final Identifier X_MARKER_TEXTURE = Identifier.of("client", "textures/effects/hit_marker_x.png");
    private static final Identifier BUBBLE_TEXTURE = Identifier.of("client", "textures/visuals/jumpcircle/bubble.png");
    private static final Identifier ORB_TEXTURE = Identifier.of("client", "textures/visuals/jumpcircle/bubble2.png");
    private static final Identifier DONUT_TEXTURE = Identifier.of("client", "textures/visuals/jumpcircle/bubbl2e.png");
    private static final Identifier TYPE_1_TEXTURE = Identifier.of("client", "textures/visuals/jumpcircle/type1.jpg");
    private static final Identifier TYPE_2_TEXTURE = Identifier.of("client", "textures/visuals/jumpcircle/type2.jpg");
    private static final Identifier TYPE_3_TEXTURE = Identifier.of("client", "textures/visuals/jumpcircle/type3.jpg");
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Bubble", "Scan", "Both", "Sprite", "X Marker");
    public final ModeSetting spriteType = new ModeSetting(
            this, "Sprite type", "Default", "Bubble", "Orb", "Donut", "Type 1", "Type 2", "Type 3"
        )
        .setVisible(() -> this.mode.is("Sprite"));
    public final SliderSetting spriteSize = new SliderSetting(this, "Sprite size", 0.35F, 0.1F, 2.0F, 0.05F).setVisible(this::showsSprite);
    public final SliderSetting spriteTime = new SliderSetting(this, "Sprite time", 600.0F, 200.0F, 2000.0F, 50.0F).setVisible(this::showsSprite);
    public final SliderSetting spinSpeed = new SliderSetting(this, "Spin speed", 1.0F, 0.0F, 3.0F, 0.05F).setVisible(this::showsSprite);
    public final BooleanSetting shaderGlow = new BooleanSetting(this, "Shader glow", false).setVisible(this::showsSprite);
    public final SliderSetting glowRadius = new SliderSetting(this, "Glow radius", 0.45F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> this.showsSprite() && this.shaderGlow.getValue());
    public final SliderSetting glowStrength = new SliderSetting(this, "Glow strength", 1.8F, 0.0F, 4.0F, 0.05F)
        .setVisible(() -> this.showsSprite() && this.shaderGlow.getValue());
    public final ModeSetting bubbleAnimation = new ModeSetting(this, "Bubble animation", "Smooth", "Elastic", "Pulse", "Double")
        .setVisible(this::showsBubble);
    public final ModeSetting surface = new ModeSetting(this, "Surface", "Ripples", "Clean", "Hex").setVisible(this::showsBubble);
    public final SliderSetting bubbleRadius = new SliderSetting(this, "Bubble radius", 7.0F, 2.0F, 24.0F, 0.5F).setVisible(this::showsBubble);
    public final SliderSetting bubbleDuration = new SliderSetting(this, "Bubble duration", 1.8F, 0.5F, 5.0F, 0.1F).setVisible(this::showsBubble);
    public final SliderSetting refraction = new SliderSetting(this, "Refraction", 1.0F, 0.0F, 3.0F, 0.05F).setVisible(this::showsBubble);
    public final SliderSetting frost = new SliderSetting(this, "Frost", 0.6F, 0.0F, 3.0F, 0.1F).setVisible(this::showsBubble);
    public final SliderSetting wallShift = new SliderSetting(this, "Wall shift", 1.0F, 0.0F, 3.0F, 0.05F).setVisible(this::showsBubble);
    public final SliderSetting shiftWidth = new SliderSetting(this, "Shift width", 1.6F, 0.3F, 5.0F, 0.1F)
        .setVisible(() -> this.showsBubble() && this.wallShift.getValue() > 0.0F);
    public final SliderSetting chromatic = new SliderSetting(this, "Chromatic", 0.6F, 0.0F, 2.0F, 0.05F).setVisible(this::showsBubble);
    public final SliderSetting rimGlow = new SliderSetting(this, "Rim glow", 0.7F, 0.0F, 2.0F, 0.05F).setVisible(this::showsBubble);
    public final ModeSetting tint = new ModeSetting(this, "Tint", "Normal", "Colored").setVisible(this::showsBubble);
    public final SliderSetting tintAmount = new SliderSetting(this, "Tint amount", 0.35F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> this.tint.is("Colored"));
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom")
        .setVisible(() -> this.showsScan() || this.showsSprite() || this.showsBubble() && this.tint.is("Colored"));
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -6862849).setVisible(() -> this.colorMode.is("Custom"));
    public final SliderSetting scanDuration = new SliderSetting(this, "Scan duration", 2.5F, 0.5F, 8.0F, 0.1F).setVisible(this::showsScan);
    public final SliderSetting scanWidth = new SliderSetting(this, "Scan width", 10.0F, 1.0F, 32.0F, 1.0F).setVisible(this::showsScan);
    public final SliderSetting scanRadius = new SliderSetting(this, "Scan radius", 80.0F, 10.0F, 256.0F, 2.0F).setVisible(this::showsScan);
    private final List<Bubble> bubbles = new ArrayList<>();
    private final List<Mark> marks = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(8192);
    private int spriteCounter;

    public static HitEffect get() {
        return Instance.get(HitEffect.class);
    }

    private boolean showsBubble() {
        return this.mode.is("Bubble") || this.mode.is("Both");
    }

    private boolean showsSprite() {
        return this.mode.is("Sprite") || this.mode.is("X Marker");
    }

    private boolean showsScan() {
        return this.mode.is("Scan") || this.mode.is("Both");
    }

    public int getColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.bubbles.clear();
        this.marks.clear();
        GlowSceneRenderer.getInstance().invalidate();
        ScanWorldRenderer.getInstance().stopScan();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.bubbles.clear();
        this.marks.clear();
        ScanWorldRenderer.getInstance().stopScan();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.getTarget() != null && mc.world != null) {
            if (this.showsBubble()) {
                if (this.bubbles.size() >= 8) {
                    this.bubbles.remove(0);
                }

                this.bubbles.add(new Bubble(event.getTarget().getBoundingBox().getCenter(), System.currentTimeMillis()));
            }

            if (this.showsSprite()) {
                this.marks
                    .add(new Mark(this.hitPosition(event.getTarget()), this.pickSpriteTexture(), System.currentTimeMillis()));
            }

            if (this.showsScan()) {
                ScanWorldRenderer.getInstance().startScan(event.getTarget().getEntityPos());
            }
        }
    }

    private Vec3d hitPosition(Entity entity) {
        return mc.crosshairTarget instanceof EntityHitResult entityHitResult && entityHitResult.getEntity() == entity
            ? entityHitResult.getPos()
            : entity.getBoundingBox().getCenter();
    }

    private Identifier pickSpriteTexture() {
        if (this.mode.is("X Marker")) {
            return X_MARKER_TEXTURE;
        } else {
            return switch (this.spriteType.getValue()) {
                case "Type 1" -> TYPE_1_TEXTURE;
                case "Type 2" -> TYPE_2_TEXTURE;
                case "Type 3" -> TYPE_3_TEXTURE;
                case "Orb" -> ORB_TEXTURE;
                case "Donut" -> DONUT_TEXTURE;
                case "Bubble" -> BUBBLE_TEXTURE;
                default -> (this.spriteCounter++ & 1) == 0 ? BUBBLE_SPRITE_1 : BUBBLE_SPRITE_2;
            };
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            if (this.showsBubble()) {
                this.renderBubbles(event);
            }

            if (this.showsSprite()) {
                this.renderSprites(event);
            }

            if (this.showsScan()) {
                this.renderScan(event);
            }
        }
    }

    private void renderSprites(EventRender3D event) {
        long currentTimeMillis = System.currentTimeMillis();
        boolean flag = this.mode.is("X Marker");
        float longValue = (float)this.spriteTime.getValue().longValue();
        this.marks.removeIf(particle -> (float)(currentTimeMillis - particle.born()) >= longValue);
        if (!this.marks.isEmpty()) {
            int color = this.getColor();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            GlowSceneRenderer glowSceneRenderer = null;
            if (this.shaderGlow.getValue()) {
                glowSceneRenderer = GlowSceneRenderer.getInstance();
                glowSceneRenderer.captureBefore();
            }

            for (Mark mark : this.marks) {
                float f = (float)(currentTimeMillis - mark.born()) / longValue;
                float value;
                float f2;
                float f3;
                if (flag) {
                    if (f < 0.15F) {
                        value = f / 0.15F;
                    } else if (f < 0.55F) {
                        value = 1.0F;
                    } else {
                        value = 1.0F - (f - 0.55F) / 0.45F;
                    }

                    f2 = 0.65F + Math.min(f / 0.2F, 1.0F) * 0.35F;
                    f3 = f * 30.0F;
                } else {
                    value = f < 0.15F ? f / 0.15F : (1.0F - f) / 0.3F;
                    f2 = f < 0.2F ? 0.4F + f * 4.0F : 1.0F;
                    f3 = f * 90.0F * this.spinSpeed.getValue();
                }

                value = MathHelper.clamp(value, 0.0F, 1.0F);
                if (!(value <= 0.02F)) {
                    int argb = color & 16777215 | (int)(value * 255.0F) << 24;
                    BillboardEffects.draw(
                        immediate,
                        positionMatrix,
                        mark.texture(),
                        mc.gameRenderer.getCamera(),
                        cameraPos,
                        mark.position(),
                        this.spriteSize.getValue() * f2,
                        f3,
                        argb
                    );
                }
            }

            immediate.draw();
            if (glowSceneRenderer != null) {
                glowSceneRenderer.finishSolid(color, this.glowRadius.getValue(), this.glowStrength.getValue(), 1.2F, 1.0F);
            }
        }
    }

    private void renderBubbles(EventRender3D event) {
        long currentTimeMillis = System.currentTimeMillis();
        long l = (long)(this.bubbleDuration.getValue() * 1000.0F);
        this.bubbles.removeIf(particle -> currentTimeMillis - particle.startMs() > l);
        if (!this.bubbles.isEmpty()) {
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            float bubbleRadius = this.bubbleRadius.getValue();
            List<GlassRipplePipeline.Ripple> spots = new ArrayList<>(this.bubbles.size() * 2);

            for (Bubble bubble : this.bubbles) {
                float ageSeconds = (float)(currentTimeMillis - bubble.startMs()) / 1000.0F;
                float f3 = (float)(currentTimeMillis - bubble.startMs()) / (float)l;
                spots.add(this.createRipple(bubble.center(), cameraPos, bubbleRadius, f3, ageSeconds));
                if (this.bubbleAnimation.is("Double") && f3 > 0.25F) {
                    float f4 = (f3 - 0.25F) / 0.75F;
                    spots.add(this.createRipple(bubble.center(), cameraPos, bubbleRadius * 0.7F, f4, ageSeconds));
                }
            }

            boolean flag = this.tint.is("Colored");
            GlassRipplePipeline.JumpLook data = new GlassRipplePipeline.JumpLook(
                this.surface.getIndex(),
                this.refraction.getValue(),
                this.frost.getValue() * 10.0F,
                flag ? this.getColor() : NORMAL_TINT_COLOR,
                flag ? this.tintAmount.getValue() : NORMAL_TINT_AMOUNT,
                this.wallShift.getValue(),
                this.chromatic.getValue(),
                this.rimGlow.getValue()
            );
            GlassRipplePipeline.renderBubbles(spots, data, event.getMatrixStack().peek().getPositionMatrix(), event.getProjectionMatrix());
        }
    }

    private GlassRipplePipeline.Ripple createRipple(Vec3d vec, Vec3d vec2, float maxRadius, float f2, float ageSeconds) {
        float f5 = 1.0F - f2;
        float f6 = switch (this.bubbleAnimation.getValue()) {
            case "Elastic" -> elasticOut(f2);
            case "Pulse" -> (float)Math.pow(MathHelper.sin((float) Math.PI * f2), 0.7);
            default -> 1.0F - f5 * f5 * f5;
        };
        float f7 = Math.min(1.0F, f2 * 10.0F);
        float f8 = 1.0F - smoothstep(0.55F, 1.0F, f2);
        return GlassRipplePipeline.bubble(vec, vec2, maxRadius, maxRadius * f6, f7 * f8, ageSeconds, this.shiftWidth.getValue());
    }

    private static float elasticOut(float f) {
        if (f <= 0.0F) {
            return 0.0F;
        } else {
            return f >= 1.0F
                ? 1.0F
                : (float)(Math.pow(2.0, -10.0 * f) * Math.sin((f * 10.0 - 0.75) * (Math.PI * 2.0 / 3.0)) + 1.0);
        }
    }

    private static float smoothstep(float f, float f2, float f3) {
        float f4 = MathHelper.clamp((f3 - f) / (f2 - f), 0.0F, 1.0F);
        return f4 * f4 * (3.0F - 2.0F * f4);
    }

    private void renderScan(EventRender3D event) {
        int color = this.getColor();
        int i = color >> 16 & 0xFF;
        int i2 = color >> 8 & 0xFF;
        int i3 = color & 0xFF;
        ScanWorldRenderer scanWorldRenderer = ScanWorldRenderer.getInstance();
        scanWorldRenderer.setDuration(this.scanDuration.getValue());
        scanWorldRenderer.setWidth(this.scanWidth.getValue());
        scanWorldRenderer.setMaxRadius(this.scanRadius.getValue());
        scanWorldRenderer.setOuterColor(new Color(i, i2, i3, 90));
        scanWorldRenderer.setMidColor(new Color(i, i2, i3, 90));
        scanWorldRenderer.setInnerColor(new Color(i, i2, i3, 180));
        scanWorldRenderer.setScanlineColor(new Color(i, i2, i3, 90));
        scanWorldRenderer.render(event.getMatrixStack().peek().getPositionMatrix(), event.getProjectionMatrix());
    }

    @Environment(EnvType.CLIENT)
    private record Bubble(Vec3d center, long startMs) {
    }

    @Environment(EnvType.CLIENT)
    private record Mark(Vec3d position, Identifier texture, long born) {
    }
}
