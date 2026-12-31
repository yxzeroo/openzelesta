package zelesta.topka.features.module.impl.render.cars;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.ZelestaHud;
import zelesta.topka.features.module.impl.render.RealisticCars;
import zelesta.topka.other.utils.other.ProjectionUtil;

@Environment(EnvType.CLIENT)
public final class BoardPrompt {
    private static final float PROMPT_HEIGHT = 19.0F;
    private static final float FONT_SIZE = 12.0F;
    private static final double MAX_PROMPT_DISTANCE = 7.0;
    private static float promptAlpha;
    private static float readyHighlight;
    private static long lastFrameNanos;

    private BoardPrompt() {
    }

    static void reset() {
        promptAlpha = 0.0F;
        readyHighlight = 0.0F;
        lastFrameNanos = 0L;
    }

    public static boolean active() {
        return RealisticCars.get() != null && SpecHelper.visible() && (!SpecHelper.mounted() || promptAlpha > 0.0F);
    }

    public static void render(HudContext hudContext) {
        MinecraftClient client = MinecraftClient.getInstance();
        long nanoTime = System.nanoTime();
        float f = lastFrameNanos == 0L ? 0.0F : Math.min(0.1F, (float)(nanoTime - lastFrameNanos) / 1.0E9F);
        lastFrameNanos = nanoTime;
        float f2 = shouldShow(client) ? 1.0F : 0.0F;
        if (f2 != 0.0F || promptAlpha != 0.0F) {
            promptAlpha = promptAlpha + (f2 - promptAlpha) * (1.0F - (float)Math.exp(-f * 16.0F));
            if (promptAlpha < 0.01F) {
                promptAlpha = 0.0F;
            } else if (client.player != null && client.world != null) {
                float partialTick = hudContext.partialTick;
                Vec3d vec = SpecHelper.renderPosition(partialTick);
                Vec3d cameraPos = client.gameRenderer.getCamera().getCameraPos();
                double radians = Math.toRadians(SpecHelper.yaw(partialTick));
                Vec3d vec2 = cameraPos.subtract(vec);
                float f3 = Math.cos(radians) * vec2.x + Math.sin(radians) * vec2.z < 0.0 ? -1.0F : 1.0F;
                NamesHelper.Spec spec = SpecHelper.spec();
                float f4 = spec.height() * (spec.x5() ? 0.55F : 0.62F);
                float f5 = spec.bike() ? 0.36F : spec.halfWidth() * (spec.x5() ? 0.88F : 0.94F);
                Vec3d end = CompositeHelper.worldPoint(f3 * f5, f4, spec.bike() ? 0.0F : spec.seat().z, partialTick);
                if (hasLineOfSight(client, cameraPos, end) && hasLineOfSight(client, cameraPos, vec.add(0.0, 0.7, 0.0))) {
                    Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(end);
                    if (worldSpaceToScreenSpace.z > 0.0 && worldSpaceToScreenSpace.z < 1.0 && Double.isFinite(worldSpaceToScreenSpace.x) && Double.isFinite(worldSpaceToScreenSpace.y)) {
                        double distanceTo = client.player.getEntityPos().distanceTo(vec);
                        float getAlpha = promptAlpha * (float)MathHelper.clamp((MAX_PROMPT_DISTANCE - distanceTo) / 1.2, 0.0, 1.0);
                        if (!(getAlpha <= 0.01F)) {
                            boolean canEnter = SpecHelper.canEnter();
                            readyHighlight = readyHighlight + ((canEnter ? 1 : 0) - readyHighlight) * (1.0F - (float)Math.exp(-f * 14.0F));
                            String boardKeyName = SpecHelper.boardKeyName();
                            String text = canEnter ? "Board" : "Come closer";
                            float f6 = Math.max(15.0F, ZelestaHud.measureText(hudContext, boardKeyName, 12.0F, true) + 7.0F);
                            float w = 4.0F + f6 + 6.0F + ZelestaHud.measureText(hudContext, text, 12.0F, false) + 8.0F;
                            float f7 = 2.0F / client.getWindow().getScaleFactor();
                            float f8 = (float)worldSpaceToScreenSpace.x * f7;
                            float f9 = (float)worldSpaceToScreenSpace.y * f7;
                            DrawContext penalizedPathLength = hudContext.penalizedPathLength;
                            if (!(f8 < 0.0F)
                                && !(f9 < 0.0F)
                                && !(f8 > penalizedPathLength.getScaledWindowWidth())
                                && !(f9 > penalizedPathLength.getScaledWindowHeight())) {
                                float x = Math.clamp(
                                    f8 - w / 2.0F, 3.0F, Math.max(3.0F, penalizedPathLength.getScaledWindowWidth() - w - 3.0F)
                                );
                                float y = Math.clamp(
                                    f9 - 19.0F - 7.0F + (1.0F - getAlpha) * 4.0F,
                                    3.0F,
                                    Math.max(3.0F, penalizedPathLength.getScaledWindowHeight() - 19.0F - 3.0F)
                                );
                                float getAlpha2 = hudContext.getAlpha;

                                try {
                                    hudContext.getAlpha = getAlpha;
                                    ZelestaHud.Cell helper = new ZelestaHud.Cell();
                                    helper.x = x;
                                    helper.y = y;
                                    helper.width = w;
                                    helper.height = 19.0F;
                                    helper.fill = -16777216;
                                    ZelestaHud.el(penalizedPathLength, hudContext, helper);
                                    int accent = hudContext.accent();
                                    int i = accent & 16777215 | (int)(36.0F + 42.0F * readyHighlight) << 24;
                                    hudContext.fill(x + 3.0F, y + 3.0F, f6, 13.0F, 4.0F, i);
                                    ZelestaHud.txt(
                                        penalizedPathLength,
                                        hudContext,
                                        boardKeyName,
                                        x + 3.0F + f6 / 2.0F,
                                        y + 9.5F,
                                        12.0F,
                                        canEnter ? accent : -7631975,
                                        true,
                                        2
                                    );
                                    ZelestaHud.txt(penalizedPathLength, hudContext, text, x + f6 + 10.0F, y + 9.5F, 12.0F, -1250062, false, 0);
                                    hudContext.fill(f8 - 4.0F, f9 - 4.0F, 8.0F, 8.0F, 4.0F, i);
                                    hudContext.fill(f8 - 1.6F, f9 - 1.6F, 3.2F, 3.2F, 2.0F, accent);
                                } finally {
                                    hudContext.getAlpha = getAlpha2;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean shouldShow(MinecraftClient client) {
        RealisticCars realisticCars = RealisticCars.get();
        return realisticCars != null
            && realisticCars.isEnabled()
            && realisticCars.hud()
            && SpecHelper.available(client)
            && SpecHelper.visible()
            && !SpecHelper.mounted()
            && SpecHelper.boarding(CompositeHelper.partialTick()) <= 0.05F
            && realisticCars.boardKey() != -1
            && !client.options.hudHidden
            && client.currentScreen == null
            && client.getOverlay() == null;
    }

    private static boolean hasLineOfSight(MinecraftClient client, Vec3d start, Vec3d end) {
        return client.world.raycast(new RaycastContext(start, end, ShapeType.VISUAL, FluidHandling.NONE, ShapeContext.absent())).getType()
            == Type.MISS;
    }
}
