package zelesta.hud.module.impl.hud;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import zelesta.hud.animation.Spring;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.HudManager;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.TargetTracker;
import zelesta.hud.hud.WorldProjection;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.gpu.GuiDraws;
import zelesta.hud.render.style.CornerRadius;
import zelesta.hud.render.style.Corners;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.setting.ChoiceSetting;
import zelesta.hud.util.ArgbUtil;
import zelesta.topka.features.module.impl.render.NameTag;
import zelesta.topka.features.module.impl.utils.NameProtect;

@Environment(EnvType.CLIENT)
public final class TargetHudModule extends HudElement {
    private static final float MIN_WIDTH = 140.0F;
    private static final float CARD_HEIGHT = 38.0F;
    private static final float ROW_HEIGHT = 20.0F;
    private static final float PREVIEW_DISTANCE = 3.0F;
    private static final float MERGE_SECONDS = 0.42F;
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = new EquipmentSlot[]{
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };
    private static final float HEAD_MARGIN_X = 5.0F;
    private static final float HEAD_MARGIN_Y = 5.0F;
    private static final float HEAD_SIZE = 28.0F;
    private static final double HIT_PUNCH_IMPULSE = 12.0;
    private static final float MAX_HIT_FLASH = 0.4F;
    private static final int INT_NEG_50373 = -50373;
    private static final int INT_NEG_670398 = -670398;
    private static final long PREVIEW_HIT_INTERVAL_MILLIS = 2200L;
    private static final int MAX_SPARKS = 40;
    private static final int SPARKS_PER_HIT = 9;
    private static final float SPARK_DRAG = 2.4F;
    private static final float SPARK_GRAVITY = 12.0F;
    private static final float TRACKING_OFFSET_X = 10.0F;
    private static final String NDV5X63V = "ndv5x63v";
    private static final float NAME_FONT_SIZE = 13.5F;
    private static final float BAR_LAYOUT_PADDING = 48.0F;
    private static final float HEAD_CORNER_RADIUS = 6.0F;
    private static final float DISTANCE_FONT_SIZE = 10.5F;
    private static final float RING_RADIUS = 12.5F;
    private static final float RING_THICKNESS = 2.5F;
    private static final float RING_TEXT_OFFSET = 31.0F;
    private static final float RING_FONT_SIZE = 10.5F;
    private static final float EQUIPMENT_GAP = 3.0F;
    private final BooleanSetting track = this.add(new BooleanSetting("track", false));
    private final BooleanSetting mainHand = this.add(new BooleanSetting("main_hand", false));
    private final BooleanSetting offHand = this.add(new BooleanSetting("off_hand", false));
    private final ChoiceSetting<Type> health = this.add(new ChoiceSetting<>("health", Type.BAR));
    private final BooleanSetting distance = this.add(new BooleanSetting("distance", false));
    private final PieceLayout pieceLayout;
    private float[] sideOffsets;
    private LivingEntity displayedTarget;
    private float displayedHealth = 1.0F;
    private float displayedAbsorption = 0.0F;
    private float trailingHealth = 1.0F;
    private float mergeProgress = -1.0F;
    private long lastFrameNanos = System.nanoTime();
    private final Particle[] sparks = new Particle[40];
    private LivingEntity lastHitEntity;
    private int lastHurtTime;
    private long nextPreviewHitMillis;
    private static int entityViewSize;

    public TargetHudModule() {
        super("target_hud", false, Anchor.CENTER, 16.0F, 10.0F);
        this.pieceLayout = this.pieces()
            .header(PieceLayout.HeaderSide.BOTTOM)
            .icon(PieceLayout.Side.LEFT)
            .merge()
            .mergeRow()
            .lockRowOnMerge()
            .missing()
            .reorder()
            .build();
    }

    @Override
    public int icon() {
        return 57728;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    @Override
    protected boolean hasEnoughInfo(HudContext hudContext) {
        return TargetTracker.owner(4000L, true) != null;
    }

    @Override
    protected float[] trackedPosition(HudContext hudContext, float f, float f2, float f3, float f4) {
        if (!this.track.isOn()) {
            return null;
        } else {
            LivingEntity livingEntity = TargetTracker.owner(4000L, true);
            if (livingEntity == null) {
                if (this.presence.getFloat() <= 0.01F) {
                    this.sideOffsets = null;
                    this.displayedTarget = null;
                }

                return this.sideOffsets != null ? this.sideOffsets : new float[]{-f - 500.0F, -f2 - 500.0F};
            } else {
                Vec3d lerpedPos = livingEntity.getLerpedPos(hudContext.partialTick);
                Vec3d vec = lerpedPos.add(0.0, livingEntity.getHeight() * 0.5, 0.0);
                float[] floats = WorldProjection.project(vec, f3, f4);
                if (floats == null) {
                    floats = WorldProjection.project(lerpedPos.add(0.0, livingEntity.getHeight() * 0.8, 0.0), f3, f4);
                }

                if (floats == null) {
                    floats = WorldProjection.project(lerpedPos.add(0.0, livingEntity.getHeight() * 0.2, 0.0), f3, f4);
                }

                if (floats == null) {
                    if (this.sideOffsets != null) {
                        float f5 = this.sideOffsets[0] < f3 / 2.0F ? -f - 100.0F : f3 + 100.0F;
                        return new float[]{f5, this.sideOffsets[1]};
                    } else {
                        return new float[]{-f - 500.0F, -f2 - 500.0F};
                    }
                } else {
                    float f6 = floats[0] + 10.0F;
                    float f7 = floats[1] - f2 / 2.0F;
                    boolean inFront = WorldProjection.isInFront(vec);
                    if (inFront && floats[0] >= 0.0F && floats[0] <= f3 && f6 + f > f3 - 16.0F) {
                        f6 = floats[0] - f - 10.0F;
                    }

                    float[] amountArray = new float[]{f6, f7};
                    if (this.displayedTarget != livingEntity) {
                        this.displayedTarget = livingEntity;
                        this.snapPosition(f6, f7);
                    }

                    this.sideOffsets = amountArray;
                    return this.sideOffsets;
                }
            }
        }
    }

    private LivingEntity displayedTarget(HudContext hudContext) {
        LivingEntity entity = TargetTracker.owner(4000L, true);
        if (entity != null) {
            return entity;
        } else {
            return hudContext != null && hudContext.preview && hudContext.mc.player != null ? hudContext.mc.player : null;
        }
    }

    private static void drawEntityModel(HudContext hudContext, LivingEntity entity, float f, float f2, float f3) {
        Matrix4f matrix4f = GuiDraws.pose(hudContext.penalizedPathLength);
        Vector3f vector3f = matrix4f.transformPosition(new Vector3f(f, f2, 0.0F));
        Vector3f vector3f2 = matrix4f.transformPosition(new Vector3f(f + f3, f2 + f3, 0.0F));
        float f4 = vector3f2.x - vector3f.x;
        if (!(f4 < 2.0F)) {
            float f5 = Math.max(0.01F, entity.getScale());
            float scale = (entity.getStandingEyeHeight() + 0.05F - entity.getHeight() / 2.0F) / f5;
            float f6 = f4 * 0.95F / Math.clamp(entity.getWidth(), 0.5F, 1.4F);
            int x1 = Math.round(vector3f.x);
            int y1 = Math.round(vector3f.y);
            if (Math.abs(f4 - entityViewSize) > 0.75F) {
                entityViewSize = Math.round(f4);
            }

            int x2 = x1 + entityViewSize;
            int y2 = y1 + entityViewSize;
            InventoryScreen.drawEntity(
                hudContext.penalizedPathLength,
                x1,
                y1,
                x2,
                y2,
                Math.round(f6 * f5),
                scale,
                (x1 + x2) / 2.0F,
                (y1 + y2) / 2.0F,
                entity
            );
        }
    }

    private boolean wasJustHit(LivingEntity lastHitEntity) {
        if (lastHitEntity == null) {
            this.lastHitEntity = null;
            this.lastHurtTime = 0;
            long currentTimeMillis = System.currentTimeMillis();
            if (currentTimeMillis < this.nextPreviewHitMillis) {
                return false;
            } else {
                this.nextPreviewHitMillis = currentTimeMillis + PREVIEW_HIT_INTERVAL_MILLIS;
                return true;
            }
        } else {
            boolean flag = lastHitEntity == this.lastHitEntity && lastHitEntity.hurtTime > this.lastHurtTime;
            this.lastHitEntity = lastHitEntity;
            this.lastHurtTime = lastHitEntity.hurtTime;
            return flag;
        }
    }

    private void spawnSparks(float f, float f2) {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        int i = 0;

        for (int j = 0; j < 40 && i < SPARKS_PER_HIT; j++) {
            if (this.sparks[j] == null || !this.sparks[j].alive) {
                Particle helper = this.sparks[j] == null
                    ? (this.sparks[j] = new Particle())
                    : this.sparks[j];
                double d = current.nextDouble() * Math.PI * 2.0;
                float f3 = 26.0F + current.nextFloat() * 48.0F;
                helper.x = f + (float)Math.cos(d) * 9.0F;
                helper.y = f2 + (float)Math.sin(d) * 9.0F;
                helper.velocityX = (float)Math.cos(d) * f3;
                helper.velocityY = (float)Math.sin(d) * f3 - 8.0F;
                helper.age = 0.0F;
                helper.life = 0.45F + current.nextFloat() * 0.45F;
                helper.size = 1.0F + current.nextFloat() * 1.5F;
                helper.seed = current.nextFloat() * 6.28F;
                helper.accent = current.nextBoolean();
                helper.alive = true;
                i++;
            }
        }
    }

    private void updateSparks(HudContext hudContext, float f) {
        float f2 = (float)Math.exp(-2.4F * f);

        for (Particle helper : this.sparks) {
            if (helper != null && helper.alive) {
                helper.age += f;
                if (helper.age >= helper.life) {
                    helper.alive = false;
                } else {
                    helper.velocityX *= f2;
                    helper.velocityY = helper.velocityY * f2 + 12.0F * f;
                    helper.x = helper.x + helper.velocityX * f;
                    helper.y = helper.y + helper.velocityY * f;
                    float f3 = 1.0F - helper.age / helper.life;
                    float f4 = 0.7F + 0.3F * (float)Math.sin(helper.age * 32.0F + helper.seed);
                    float alpha = f3 * f3 * f4 * hudContext.getAlpha;
                    int i = helper.accent ? ZelestaHud.A() : -1;
                    float f6 = helper.size * 3.4F;
                    ZelestaHud.rr(
                        hudContext.penalizedPathLength,
                        helper.x - f6 / 2.0F,
                        helper.y - f6 / 2.0F,
                        f6,
                        f6,
                        f6 / 2.0F,
                        i,
                        alpha * 0.28F
                    );
                    ZelestaHud.rr(
                        hudContext.penalizedPathLength,
                        helper.x - helper.size / 2.0F,
                        helper.y - helper.size / 2.0F,
                        helper.size,
                        helper.size,
                        helper.size / 2.0F,
                        i,
                        alpha
                    );
                }
            }
        }
    }

    private float headerGap() {
        return this.pieceLayout.merged() ? 0.0F : 2.0F;
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        boolean merged = this.pieceLayout.merged();
        float getHeight = this.pieceLayout.headerHidden() ? 38.0F : (merged ? 61.0F : 38.0F + this.headerGap() + 20.0F);
        return new PieceSize(this.panelWidth(hudContext), getHeight);
    }

    private float panelWidth(HudContext hudContext) {
        LivingEntity entity = this.displayedTarget(hudContext);
        String text = entity == null ? NDV5X63V : NameProtect.apply(entity.getName().getString());
        float f = entity == null ? 20.0F : NameTag.get().displayedHealth(entity)[2];
        float f2 = ZelestaHud.measureText(hudContext, text, NAME_FONT_SIZE, true);
        float f3 = this.distance.isOn() ? ZelestaHud.measureText(hudContext, distanceLabel(hudContext, entity), 10.5F, false) : 0.0F;
        if (this.health.get() == Type.RING) {
            return Math.max(140.0F, 79.0F + Math.max(f2, f3));
        } else {
            String text2 = String.format(Locale.ROOT, "%.1f", f);
            float f4 = f2 + 6.0F + ZelestaHud.measureText(hudContext, text2, NAME_FONT_SIZE, true);
            return Math.max(140.0F, 48.0F + Math.max(f4, f3));
        }
    }

    private static String distanceLabel(HudContext hudContext, LivingEntity entity) {
        float f = entity != null && hudContext != null && hudContext.mc.player != null && entity != hudContext.mc.player
            ? hudContext.mc.player.distanceTo(entity)
            : 3.0F;
        return I18n.translate("zelesta.hud.target_hud.distance_label", String.format(Locale.ROOT, "%.1f", f));
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        LivingEntity entity = this.displayedTarget(hudContext);
        boolean flag = entity == null;
        String text = flag ? NDV5X63V : NameProtect.apply(entity.getName().getString());
        float[] floats = flag ? null : NameTag.get().displayedHealth(entity);
        float f3 = flag ? 20.0F : floats[0];
        float f4 = flag ? 20.0F : floats[2];
        float f5 = Math.clamp(f3 / f4, 0.0F, 1.0F);
        long nanoTime = System.nanoTime();
        float f6 = Math.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.001F, 0.1F);
        this.lastFrameNanos = nanoTime;
        long currentTimeMillis = System.currentTimeMillis();
        this.displayedHealth = this.displayedHealth + (f5 - this.displayedHealth) * Math.min(1.0F, f6 * 14.0F);
        float f7 = flag ? 0.0F : Math.clamp(entity.getAbsorptionAmount() / f4, 0.0F, 1.0F);
        this.displayedAbsorption = this.displayedAbsorption + (f7 - this.displayedAbsorption) * Math.min(1.0F, f6 * 14.0F);
        if (this.displayedHealth < this.trailingHealth) {
            this.trailingHealth = this.trailingHealth + (this.displayedHealth - this.trailingHealth) * Math.min(1.0F, f6 * 4.5F);
        } else {
            this.trailingHealth = this.displayedHealth;
        }

        boolean merged = this.pieceLayout.merged();
        boolean flag2 = !this.pieceLayout.headerHidden();
        boolean flag3 = flag2 && !this.pieceLayout.headerBottom();
        boolean iconRight = this.pieceLayout.iconRight();
        float headerGap = this.headerGap();
        if (this.mergeProgress < 0.0F) {
            this.mergeProgress = merged ? 1.0F : 0.0F;
        }

        this.mergeProgress = Math.clamp(this.mergeProgress + (merged ? f6 : -f6) / MERGE_SECONDS, 0.0F, 1.0F);
        float f9 = easeInOutCubic(this.mergeProgress);
        float f10 = hudContext.animate("thud:cardY", flag3 ? lerp(20.0F + headerGap, 23.0F, f9) : 0.0F, 0.34, 0.9);
        float f11 = hudContext.animate("thud:rowY", flag3 ? lerp(0.0F, 2.0F, f9) : lerp(38.0F + headerGap, 37.0F, f9), 0.34, 0.9);
        float f12 = Math.clamp(hudContext.animate("thud:side", iconRight ? 1.0F : 0.0F, 0.34, 0.9), 0.0F, 1.0F);
        float f13 = iconRight ? f - 5.0F - 28.0F : 5.0F;
        float f14 = iconRight ? 8.0F : 40.0F;
        float f15 = lerp(5.0F, f - 5.0F - 28.0F, f12);
        float f16 = lerp(40.0F, 8.0F, f12);
        float f17 = lerp(f - 8.0F, f - 5.0F - 28.0F - 7.0F, f12);
        float f18 = f17 - f16;
        float f19 = (float)Math.sin(f12 * Math.PI);
        float getAlpha = hudContext.getAlpha;
        float f20 = flag2 ? Math.max(0.0F, Math.min(f10, f11 - (flag3 ? 2.0F : 0.0F))) : f10;
        float f21 = flag2 ? Math.max(f10 + 38.0F, f11 + 20.0F + (flag3 ? 0.0F : 4.0F)) : f10 + 38.0F;
        float f22 = f10 + (f20 - f10) * f9;
        float f23 = f10 + 38.0F + (f21 - f10 - 38.0F) * f9;
        drawCard(hudContext, 0.0F, f22, f, f23 - f22, 8.0F, ZelestaHud.tileFill(), getAlpha);
        Spring spring = hudContext.spring("punch", 0.0, 0.36, 0.38).setOwner(0.0);
        Spring spring2 = hudContext.spring("shake_x", 0.0, 0.26, 0.32).setOwner(0.0);
        Spring spring3 = hudContext.spring("shake_y", 0.0, 0.26, 0.32).setOwner(0.0);
        if (this.wasJustHit(entity)) {
            ThreadLocalRandom current = ThreadLocalRandom.current();
            spring.push(-12.0);
            spring2.push((current.nextBoolean() ? 1.0 : -1.0) * (10.0 + current.nextDouble(6.0)));
            spring3.push((current.nextDouble() - 0.5) * HIT_PUNCH_IMPULSE);
            this.spawnSparks((iconRight ? f - 5.0F - 28.0F : 5.0F) + 14.0F, f10 + 5.0F + 14.0F);
        }

        float f24 = 1.0F + (float)Math.sin(currentTimeMillis / 900.0) * 0.012F;
        float f25 = Math.max(0.6F, (1.0F + spring.getFloat() * 0.25F) * f24 * (1.0F - 0.22F * f19));
        float f26 = 28.0F * f25;
        float f27 = f15 + (28.0F - f26) / 2.0F + spring2.getFloat() * 0.25F;
        float f28 = f10 + 5.0F + (28.0F - f26) / 2.0F + spring3.getFloat() * 0.25F;
        if (!flag && entity != null && !(entity instanceof AbstractClientPlayerEntity) && hudContext.getAlpha > 0.5F) {
            ZelestaHud.rr(hudContext.penalizedPathLength, f27, f28, f26, f26, 6.0F, ZelestaHud.chipFill(), hudContext.getAlpha);
            drawEntityModel(hudContext, entity, f27, f28, f26);
        } else {
            Identifier identifier = !flag && entity instanceof AbstractClientPlayerEntity player
                ? player.getSkin().body().texturePath()
                : DefaultSkinHelper.getTexture();
            hudContext.face(identifier, f27, f28, f26, 6.0F);
        }

        float f29 = Math.min(MAX_HIT_FLASH, Math.abs(spring.getFloat()) * 1.1F);
        if (f29 > 0.01F) {
            ZelestaHud.rr(hudContext.penalizedPathLength, f27, f28, f26, f26, 6.0F, -50373, f29 * hudContext.getAlpha);
        }

        this.updateSparks(hudContext, f6);
        boolean flag4 = this.health.get() == Type.RING;
        boolean isOn = this.distance.isOn();
        int i = ZelestaHud.A();
        boolean liquidGlass = ZelestaHud.isLiquidGlass();
        int color = liquidGlass ? -1250062 : i;
        int i3 = liquidGlass ? ArgbUtil.lerp(i, -1250062, 0.3F) : i;
        int color2 = ArgbUtil.lerp(-1250062, -7631975, 0.45F);
        if (flag4) {
            f16 += 31.0F * f12;
            f17 -= 31.0F * (1.0F - f12);
            float f30 = isOn ? f10 + NAME_FONT_SIZE : f10 + 19.0F;
            ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text, f16, f30, NAME_FONT_SIZE, -1250062, true, 0);
            if (isOn) {
                ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, distanceLabel(hudContext, entity), f16, f10 + 25.5F, 10.5F, color2, false, 0);
            }

            float f31 = lerp(f - 8.0F - RING_RADIUS, 20.5F, f12);
            float f32 = f10 + 19.0F;
            hudContext.ring(f31, f32, RING_RADIUS, 2.5F, 0.0F, i3, ZelestaHud.trackFill());
            if (this.trailingHealth > this.displayedHealth) {
                hudContext.ring(f31, f32, RING_RADIUS, 2.5F, this.trailingHealth, 1442840575, 0);
            }

            hudContext.ring(f31, f32, RING_RADIUS, 2.5F, this.displayedHealth, i3, 0);
            if (this.displayedAbsorption > 0.005F) {
                hudContext.ring(f31, f32, 16.0F, 1.5F, this.displayedAbsorption, -670398, 0);
            }

            ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, String.valueOf(Math.round(f3)), f31, f32, 10.5F, color, true, 2);
        } else {
            float f33 = f10 + (isOn ? 11.5F : 14.0F);
            ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text, f16, f33, NAME_FONT_SIZE, -1250062, true, 0);
            String text2 = String.format(Locale.ROOT, "%.1f", f3);
            ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text2, f17, f33, NAME_FONT_SIZE, color, true, 1);
            if (isOn) {
                ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, distanceLabel(hudContext, entity), f16, f10 + 21.5F, 10.5F, color2, false, 0);
            }

            float f34 = f10 + (isOn ? 28.0F : 24.0F);
            ZelestaHud.rr(hudContext.penalizedPathLength, f16, f34, f18, 4.0F, 2.0F, ZelestaHud.trackFill());
            if (this.trailingHealth > this.displayedHealth) {
                ZelestaHud.rr(hudContext.penalizedPathLength, f16, f34, f18 * this.trailingHealth, 4.0F, 2.0F, 1442840575);
            }

            if (this.displayedHealth > 0.005F) {
                ZelestaHud.rr(hudContext.penalizedPathLength, f16, f34, f18 * this.displayedHealth, 4.0F, 2.0F, i3);
            }

            if (this.displayedAbsorption > 0.005F) {
                float f35 = f18 * this.displayedAbsorption;
                ZelestaHud.rr(hudContext.penalizedPathLength, f16 + f18 - f35, f34, f35, 4.0F, 2.0F, -670398);
            }
        }

        float f36 = f - 5.0F - 28.0F - 7.0F - 8.0F;
        this.pieceLayout.piece(hudContext, "icon", f13, f10 + 5.0F, 28.0F, 28.0F);
        this.pieceLayout.piece(hudContext, "col0", f14, f10 + 4.0F, f36, 30.0F);
        float f37 = iconRight ? f14 + f36 : f13 + 28.0F;
        float f38 = Math.max(8.0F, Math.abs(f14 - (f13 + 28.0F)));
        this.pieceLayout.piece(hudContext, "sep:text", f37 - 1.0F, f10, f38, 38.0F);
        if (flag2) {
            boolean rowMerged = this.pieceLayout.rowMerged();
            int[] ints = PieceLayout.visible(
                this.pieceLayout.order(EQUIPMENT_SLOTS.length),
                new boolean[]{true, true, true, true, this.mainHand.isOn(), this.offHand.isOn()}
            );
            int length = ints.length;
            float f39 = Math.clamp(hudContext.animate("thud:rowMerge", rowMerged ? 1.0F : 0.0F, 0.34, 0.9), 0.0F, 1.0F);
            float f40 = Math.min(3.0F + 4.0F * (1.0F - f39), (f - 8.0F - length * 20.0F) / (length - 1));
            float f41 = length * 20.0F + (length - 1) * f40;
            float f42 = f / 2.0F - f41 / 2.0F;
            float f43 = Math.max(0.0F, f42 - 4.0F);
            float f44 = Math.min(f - f43, f41 + 8.0F);
            float f45 = Math.clamp((f9 - 0.45F) / 0.55F, 0.0F, 1.0F);
            float f46 = 1.0F - f45 * f45 * (3.0F - 2.0F * f45);
            if (f46 > 0.01F) {
                float f47 = Math.clamp(f9 / 0.5F, 0.0F, 1.0F);
                float f48 = Math.max(f39, f47 * f47 * (3.0F - 2.0F * f47));
                float f49 = 1.0F - f46;
                drawEquipmentBackground(hudContext, lerp(f43, 0.0F, f49), lerp(f44, f, f49), f42, f11, length, f40, f48, getAlpha * f46);
            }

            if (rowMerged && !merged) {
                this.pieceLayout.piece(hudContext, "sep:row", f43 - 6.0F, f11, 12.0F, 20.0F);
            }

            this.pieceLayout.items(EQUIPMENT_SLOTS.length);

            for (int j = 0; j < length; j++) {
                int i5 = ints[j];
                float f50 = f42 + hudContext.animate("thud:slot" + i5, j, 0.34, 0.9) * (20.0F + f40);
                ItemStack stack = !flag && entity != null ? entity.getEquippedStack(EQUIPMENT_SLOTS[i5]) : ItemStack.EMPTY;
                if (stack != null && !stack.isEmpty()) {
                    hudContext.slotItem(stack, f50, f11, 20.0F);
                } else if (HudManager.editing()) {
                    hudContext.slotItem(previewEquipment(EQUIPMENT_SLOTS[i5]), f50, f11, 20.0F);
                } else {
                    ZelestaHud.missing(hudContext, this.pieceLayout, f50, f11, 20.0F, 20.0F);
                }

                float f51 = f42 + j * (20.0F + f40);
                this.pieceLayout.piece(hudContext, "item" + i5, f51, f11, 20.0F, 20.0F);
                if (j < length - 1 && !merged) {
                    float f52 = f51 + 20.0F + f40 / 2.0F;
                    this.pieceLayout.piece(hudContext, "sep:row", f52 - 6.0F, f11, Math.max(f40 + 6.0F, 12.0F), 20.0F);
                }
            }

            this.pieceLayout.piece(hudContext, "header", f42, f11, f41, 20.0F);
            this.pieceLayout
                .piece(
                    hudContext, "sep:0", f / 4.0F, Math.min(f10, f11) + (flag3 ? 20.0F : 38.0F) - 3.0F, f / 2.0F, Math.max(headerGap, 8.0F)
                );
        }
    }

    private static ItemStack previewEquipment(EquipmentSlot equipmentSlot) {
        return new ItemStack(switch (equipmentSlot) {
            case HEAD -> Items.DIAMOND_HELMET;
            case CHEST -> Items.DIAMOND_CHESTPLATE;
            case LEGS -> Items.DIAMOND_LEGGINGS;
            case FEET -> Items.DIAMOND_BOOTS;
            case MAINHAND -> Items.DIAMOND_SWORD;
            default -> Items.TOTEM_OF_UNDYING;
        });
    }

    private static float lerp(float f, float f2, float f3) {
        return f + (f2 - f) * f3;
    }

    private static float easeInOutCubic(float f) {
        return f < 0.5F ? 4.0F * f * f * f : 1.0F - (float)Math.pow(-2.0F * f + 2.0F, 3.0) / 2.0F;
    }

    private static void drawEquipmentBackground(
        HudContext hudContext, float f, float f2, float f3, float f4, int i, float f5, float f6, float getAlpha
    ) {
        float getAlpha2 = hudContext.getAlpha;
        hudContext.getAlpha = getAlpha;
        boolean liquidGlass = ZelestaHud.isLiquidGlass();
        float f7 = liquidGlass ? ZelestaHud.glassRadius(20.0F, 20.0F) : 6.0F;
        float f8 = liquidGlass ? ZelestaHud.glassRadius(f2, 20.0F) : 8.0F;
        if (f6 >= (liquidGlass ? 1.0F : 0.985F)) {
            drawSlotBackdrop(hudContext, f, f4, f2, Corners.round(f8), ZelestaHud.tileFill());
        } else {
            float f9 = f7 * (1.0F - f6);
            float f10 = lerp(f7, f8, f6);
            float f11 = (f3 - f) * f6;
            float f12 = (f + f2 - f3 - i * 20.0F - (i - 1) * f5) * f6;
            int i2 = ArgbUtil.lerp(ZelestaHud.chipFill(), ZelestaHud.tileFill(), f6);

            for (int j = 0; j < i; j++) {
                boolean flag = j == 0;
                boolean flag2 = j == i - 1;
                float f13 = (f5 + (liquidGlass ? 2.0F : 0.0F)) * 0.5F * f6;
                float f14 = flag ? f11 : f13;
                float f15 = flag2 ? f12 : f13;
                CornerRadius topLeft = CornerRadius.round(flag ? f10 : f9);
                CornerRadius topRight = CornerRadius.round(flag2 ? f10 : f9);
                drawSlotBackdrop(
                    hudContext,
                    f3 + j * (20.0F + f5) - f14,
                    f4,
                    20.0F + f14 + f15,
                    new Corners(topLeft, topRight, topRight, topLeft),
                    i2
                );
            }
        }

        hudContext.getAlpha = getAlpha2;
    }

    private static void drawSlotBackdrop(HudContext hudContext, float f, float f2, float f3, Corners corners, int i) {
        ZelestaHud.drawHudGlass(hudContext, f, f2, f3, 20.0F, corners);
        if (!ZelestaHud.isLiquidGlass()) {
            ShapeBatch.fill(hudContext.penalizedPathLength, f, f2, f3, 20.0F, corners, i, i, i, i, hudContext.getAlpha);
        }
    }

    private static void drawCard(
        HudContext hudContext, float f, float f2, float f3, float f4, float f5, int i, float getAlpha
    ) {
        float getAlpha2 = hudContext.getAlpha;
        hudContext.getAlpha = getAlpha;
        ZelestaHud.drawHudGlass(hudContext, f, f2, f3, f4, f5);
        hudContext.getAlpha = getAlpha2;
        ZelestaHud.rr(hudContext.penalizedPathLength, f, f2, f3, f4, f5, i, getAlpha);
    }

    @Environment(EnvType.CLIENT)
    private static final class Particle {
        float x;
        float y;
        float velocityX;
        float velocityY;
        float age;
        float life;
        float size;
        float seed;
        boolean accent;
        boolean alive;
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        BAR,
        RING;
    }
}
