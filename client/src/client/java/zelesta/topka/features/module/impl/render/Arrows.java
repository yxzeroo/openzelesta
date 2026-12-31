package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.Direction;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.TeamUtil;

@ModuleInfo(
    name = "Arrows",
    desc = "Directional player arrows",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Arrows extends Module {
    private static final Identifier ARROW_TEXTURE = Identifier.of("client", "textures/arrow.png");
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
    private static final int TEXTURE_SIZE = 64;
    private static final float FADE_DISTANCE = 96.0F;
    public final SliderSetting arrowsDistance = new SliderSetting(this, "Distance", 25.0F, 1.0F, 60.0F, 1.0F);
    public final SliderSetting arrowSize = new SliderSetting(this, "Size", 16.0F, 8.0F, 32.0F, 1.0F);
    public final ModeSetting colorMode = new ModeSetting(this, "Color mode", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting arrowColor = new ColorSetting(this, "Color", -4057030).setVisible(() -> this.colorMode.is("Custom"));
    public final ColorSetting friendColor = new ColorSetting(this, "Friend color", -11141291);
    public final ModeSetting teammates = new ModeSetting(this, "Teammates", "Normal", "Team color", "Hide");
    public final ColorSetting teammateColor = new ColorSetting(this, "Teammate color", -13395457)
        .setVisible(() -> this.teammates.is("Team color"));
    public final BooleanSetting glow = new BooleanSetting(this, "Glow", true);
    public final BooleanSetting shadow = new BooleanSetting(this, "Shadow", true);
    public final BooleanSetting distanceFade = new BooleanSetting(this, "Distance fade", true);
    public final BooleanSetting showOnF5 = new BooleanSetting(this, "Show on F5", false);
    private final List<Arrow> arrows = new ArrayList<>();
    private float currentRadius = -1.0F;
    private long lastFrameNanos = 0L;

    public static Arrows get() {
        return Instance.get(Arrows.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.arrows.clear();
        this.currentRadius = -1.0F;
        this.lastFrameNanos = 0L;
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player != null && mc.world != null) {
            if (mc.options.getPerspective() == Perspective.FIRST_PERSON || this.showOnF5.getValue()) {
                DrawContext drawContext = event.getDrawContext();
                float partialTicks = event.getPartialTicks();
                long nanoTime = System.nanoTime();
                float f = this.lastFrameNanos == 0L ? 0.0F : Math.min((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.1F);
                this.lastFrameNanos = nanoTime;
                float f2 = 45.0F + this.arrowsDistance.getValue();
                if (mc.currentScreen instanceof InventoryScreen) {
                    f2 += 80.0F;
                }

                if (mc.player.isSneaking()) {
                    f2 -= 20.0F;
                }

                if (this.isMoving()) {
                    f2 += 10.0F;
                }

                this.currentRadius = this.currentRadius < 0.0F ? f2 : approach(this.currentRadius, f2, 12.0F, f);
                this.updateArrows();
                float f3 = mc.getWindow().getScaledWidth() / 2.0F;
                float f4 = mc.getWindow().getScaledHeight() / 2.0F;
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                float yaw = mc.gameRenderer.getCamera().getYaw();
                float value = yaw * (float) (Math.PI / 180.0);
                float f5 = MathHelper.cos(value);
                float f6 = MathHelper.sin(value);
                int arrowColor = this.getArrowColor();

                for (Arrow helper : this.arrows) {
                    float output = helper.fadeAnimation.getOutput();
                    if (!(output <= 0.001F)) {
                        PlayerEntity player = helper.player;
                        double d = MathHelper.lerp((double)partialTicks, player.lastRenderX, player.getX()) - cameraPos.x;
                        double d2 = MathHelper.lerp((double)partialTicks, player.lastRenderY, player.getY()) - cameraPos.y;
                        double d3 = MathHelper.lerp((double)partialTicks, player.lastRenderZ, player.getZ()) - cameraPos.z;
                        double d4 = -(d3 * f5 - d * f6);
                        double d5 = -(d * f5 + d3 * f6);
                        float degrees = (float)Math.toDegrees(Math.atan2(d4, d5));
                        if (Float.isNaN(helper.angle)) {
                            helper.angle = degrees;
                        } else {
                            float f7 = MathHelper.wrapDegrees(degrees - helper.angle);
                            helper.angle = helper.angle + f7 * Math.min(1.0F, f * 18.0F);
                        }

                        float f8 = (float)Math.sqrt(d * d + d2 * d2 + d3 * d3);
                        float f9 = this.distanceFade.getValue() ? 1.0F - MathHelper.clamp(f8 / FADE_DISTANCE, 0.0F, 1.0F) : 1.0F;
                        float f10 = output * (0.45F + 0.55F * f9);
                        float f11 = (0.7F + 0.3F * output) * (0.85F + 0.15F * f9);
                        float f12 = this.currentRadius * (0.75F + 0.25F * output);
                        float value2 = helper.angle * (float) (Math.PI / 180.0);
                        float f13 = f3 + f12 * MathHelper.cos(value2);
                        float f14 = f4 + f12 * MathHelper.sin(value2);
                        boolean friend = Client.get().friendManager().isFriend(player.getName().getString());
                        int i2 = friend
                            ? this.friendColor.getValue()
                            : (
                                this.teammates.is("Team color") && TeamUtil.isTeammate(mc.player, player)
                                    ? this.teammateColor.getValue()
                                    : arrowColor
                            );
                        this.drawArrow(drawContext, f13, f14, helper.angle, this.arrowSize.getValue() * f11, i2, f10);
                    }
                }
            }
        }
    }

    private void updateArrows() {
        Set<AbstractClientPlayerEntity> set = new HashSet<>();

        for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            if (this.shouldPointTo(player)) {
                set.add(player);
                Arrow helper = this.findArrow(player);
                if (helper == null) {
                    this.arrows.add(new Arrow(player, new EaseAnimation(220, 1.0, Direction.FORWARDS)));
                } else {
                    helper.fadeAnimation.setDirection(Direction.FORWARDS);
                }
            }
        }

        this.arrows.removeIf(helper2 -> {
            if (set.contains(helper2.player)) {
                return false;
            } else {
                helper2.fadeAnimation.setDirection(Direction.BACKWARDS);
                return helper2.fadeAnimation.isDone();
            }
        });
    }

    private Arrow findArrow(PlayerEntity player) {
        for (Arrow helper : this.arrows) {
            if (helper.player == player) {
                return helper;
            }
        }

        return null;
    }

    private int getArrowColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.arrowColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    private void drawArrow(DrawContext context, float f, float f2, float f3, float f4, int i, float f5) {
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(f, f2);
        matrices.rotate((f3 + 90.0F) * (float) (Math.PI / 180.0));
        if (this.glow.getValue()) {
            this.drawSprite(context, GLOW_TEXTURE, f4 * 2.4F, withAlpha(i, f5 * 0.55F));
        }

        if (this.shadow.getValue()) {
            this.drawSprite(context, ARROW_TEXTURE, f4 * 1.18F, withAlpha(0, f5 * 0.45F));
        }

        this.drawSprite(context, ARROW_TEXTURE, f4, withAlpha(i, f5));
        this.drawSprite(context, ARROW_TEXTURE, f4 * 0.55F, withAlpha(ColorUtil.interpolateColor(i, -1, 0.55F), f5 * 0.35F));
        matrices.popMatrix();
    }

    private void drawSprite(DrawContext context, Identifier sprite, float f, int color) {
        if (color >>> 24 != 0) {
            Matrix3x2fStack matrices = context.getMatrices();
            float f2 = f / 64.0F;
            int b = 32;
            matrices.pushMatrix();
            matrices.scale(f2, f2);
            context.drawTexture(RenderPipelines.GUI_TEXTURED, sprite, -b, -b, 0.0F, 0.0F, 64, 64, 64, 64, color);
            matrices.popMatrix();
        }
    }

    private static float approach(float f, float f2, float f3, float f4) {
        return f + (f2 - f) * Math.min(1.0F, f4 * f3);
    }

    private static int withAlpha(int i, float f) {
        int i2 = MathHelper.clamp((int)(f * 255.0F), 0, 255);
        return i2 << 24 | i & 16777215;
    }

    private boolean shouldPointTo(PlayerEntity player) {
        return player != mc.player
            && !player.isRemoved()
            && player.isAlive()
            && (!this.teammates.is("Hide") || !TeamUtil.isTeammate(mc.player, player));
    }

    private boolean isMoving() {
        return mc.player.input.getMovementInput().y != 0.0F || mc.player.input.getMovementInput().x != 0.0F;
    }

    @Environment(EnvType.CLIENT)
    private static class Arrow {
        final PlayerEntity player;
        final Animation fadeAnimation;
        float angle = Float.NaN;

        Arrow(PlayerEntity player, Animation fadeAnimation) {
            this.player = player;
            this.fadeAnimation = fadeAnimation;
        }
    }
}
