package zelesta.topka.features.module.impl.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Item Replacer",
    category = Category.RENDER,
    desc = "Custom 3D weapons"
)
@Environment(EnvType.CLIENT)
public class ItemReplacer extends Module {
    public final MultiBooleanSetting applyTo = new MultiBooleanSetting(
        this,
        "Apply to",
        BooleanSetting.of("Swords", true),
        BooleanSetting.of("Axes", true),
        BooleanSetting.of("Maces", true),
        BooleanSetting.of("Crossbows", false)
    );
    public final BooleanSetting selfOnly = new BooleanSetting(this, "Self only", true);
    public final ModeSetting weaponModel = new ModeSetting(
        this, "Weapon model", "Cyber Katana", "Scythe", "Excalibur", "Warhammer", "Dagger", "Demon Blade"
    );
    public final SliderSetting scale = new SliderSetting(this, "Scale", 1.0F, 0.4F, 2.5F, 0.05F);
    public final SliderSetting offsetX = new SliderSetting(this, "Offset X", 0.0F, -1.0F, 1.0F, 0.05F);
    public final SliderSetting offsetY = new SliderSetting(this, "Offset Y", 0.0F, -1.0F, 1.0F, 0.05F);
    public final SliderSetting offsetZ = new SliderSetting(this, "Offset Z", 0.0F, -1.0F, 1.0F, 0.05F);
    public final SliderSetting rotationX = new SliderSetting(this, "Rotation X", 0.0F, -180.0F, 180.0F, 5.0F);
    public final SliderSetting rotationY = new SliderSetting(this, "Rotation Y", 0.0F, -180.0F, 180.0F, 5.0F);
    public final SliderSetting rotationZ = new SliderSetting(this, "Rotation Z", 0.0F, -180.0F, 180.0F, 5.0F);
    public final BooleanSetting spinAnimation = new BooleanSetting(this, "Spin animation", false);
    public final SliderSetting spinSpeed = new SliderSetting(this, "Spin speed", 1.5F, 0.5F, 5.0F, 0.1F)
        .setVisible(() -> this.spinAnimation.getValue());
    private static final float UV_SCALE = 32.0F;
    private final BufferAllocator bufferAllocator = new BufferAllocator(262144);
    private final Map<String, List<Bounds>> modelCache = new HashMap<>();
    private static final RenderPipeline WEAPON_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/weapon_triangles"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.TRIANGLES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    public static final RenderLayer WEAPON_TRIANGLES_LAYER = RenderLayer.of(
        "client:weapon_triangles", RenderSetup.builder(WEAPON_PIPELINE).expectedBufferSize(16384).build()
    );

    public static ItemReplacer get() {
        return Instance.get(ItemReplacer.class);
    }

    @Override
    public void onDisable() {
        this.bufferAllocator.clear();
        this.modelCache.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.bufferAllocator.clear();
        this.modelCache.clear();
    }

    public boolean shouldReplace(LivingEntity entity, ItemStack stack) {
        if (!this.isEnabled() || stack == null || stack.isEmpty()) {
            return false;
        } else if (this.selfOnly.getValue() && entity != mc.player) {
            return false;
        } else if (stack.isIn(ItemTags.SWORDS) && this.applyTo.get("Swords").getValue()) {
            return true;
        } else if (stack.isIn(ItemTags.AXES) && this.applyTo.get("Axes").getValue()) {
            return true;
        } else {
            return stack.isOf(Items.MACE) && this.applyTo.get("Maces").getValue()
                ? true
                : stack.isOf(Items.CROSSBOW) && this.applyTo.get("Crossbows").getValue();
        }
    }

    public void renderCustomWeapon(
        LivingEntity entity, ItemStack stack, ItemDisplayContext itemDisplayContext, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i
    ) {
        if (mc.player != null && mc.world != null) {
            matrices.push();
            matrices.translate(this.offsetX.getValue(), this.offsetY.getValue(), this.offsetZ.getValue());
            float x = this.scale.getValue();
            matrices.scale(x, x, x);
            if (this.rotationX.getValue() != 0.0F) {
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(this.rotationX.getValue()));
            }

            if (this.rotationY.getValue() != 0.0F) {
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(this.rotationY.getValue()));
            }

            if (this.rotationZ.getValue() != 0.0F) {
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(this.rotationZ.getValue()));
            }

            if (this.spinAnimation.getValue()) {
                float deg = (float)(System.currentTimeMillis() % 360000L) * 0.36F * this.spinSpeed.getValue();
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(deg));
            }

            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            VertexConsumer buffer = immediate.getBuffer(WEAPON_TRIANGLES_LAYER);
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
            String text = this.weaponModel.getValue().toLowerCase().replace(" ", "_");
            List<Bounds> model = this.loadModel(text);
            if (model != null && !model.isEmpty()) {
                for (Bounds bounds : model) {
                    this.drawBox(buffer, positionMatrix, bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ, bounds.color);
                }
            } else {
                this.drawWeapon(buffer, positionMatrix, this.weaponModel.getValue());
            }

            immediate.draw();
            matrices.pop();
        }
    }

    private void drawWeapon(VertexConsumer vertexConsumer, Matrix4f matrix4f, String text) {
        switch (text) {
            case "Scythe" -> {
                this.drawScythe(vertexConsumer, matrix4f);
                return;
            }
            case "Excalibur" -> {
                this.drawExcalibur(vertexConsumer, matrix4f);
                return;
            }
            case "Cyber Katana" -> {
                this.drawCyberKatana(vertexConsumer, matrix4f);
                return;
            }
            case "Warhammer" -> {
                this.drawWarhammer(vertexConsumer, matrix4f);
                return;
            }
            case "Dagger" -> {
                this.drawDagger(vertexConsumer, matrix4f);
                return;
            }
        }

        this.drawDemonBlade(vertexConsumer, matrix4f);
    }

    private void drawCyberKatana(VertexConsumer vertexConsumer, Matrix4f matrix4f) {
        this.drawBox(vertexConsumer, matrix4f, -0.025F, -0.4F, -0.025F, 0.025F, -0.05F, 0.025F, -14937301);
        this.drawBox(vertexConsumer, matrix4f, -0.03F, -0.42F, -0.03F, 0.03F, -0.4F, 0.03F, -16718337);
        this.drawBox(vertexConsumer, matrix4f, -0.1F, -0.05F, -0.08F, 0.1F, -0.03F, 0.08F, -15658730);
        this.drawBox(vertexConsumer, matrix4f, -0.08F, -0.051F, -0.06F, 0.08F, -0.029F, 0.06F, -16718337);
        float f = 0.0F;

        for (int i = 0; i < 14; i++) {
            float f2 = -0.03F + i * 0.08F;
            float f3 = f2 + 0.08F;
            float f4 = f;
            f += 0.005F * i;
            this.drawBox(vertexConsumer, matrix4f, -0.012F, f2, f4, 0.012F, f3, f + 0.06F, -2038292);
            this.drawBox(vertexConsumer, matrix4f, -0.006F, f2, f + 0.058F, 0.006F, f3, f + 0.075F, -16718337);
        }
    }

    private void drawScythe(VertexConsumer vertexConsumer, Matrix4f matrix4f) {
        this.drawBox(vertexConsumer, matrix4f, -0.03F, -0.7F, -0.03F, 0.03F, 0.8F, 0.03F, -14409688);
        this.drawBox(vertexConsumer, matrix4f, -0.035F, 0.1F, -0.035F, 0.035F, 0.15F, 0.035F, -6862849);
        this.drawBox(vertexConsumer, matrix4f, -0.035F, -0.2F, -0.035F, 0.035F, -0.15F, 0.035F, -6862849);
        this.drawBox(vertexConsumer, matrix4f, -0.05F, 0.75F, -0.05F, 0.05F, 0.85F, 0.05F, -15066590);
        float f = 0.0F;
        float f2 = 0.0F;

        for (int i = 0; i < 12; i++) {
            float f3 = f;
            f += 0.07F;
            float f4 = 0.85F - f2;
            f2 += 0.015F * i;
            float f5 = 0.85F - f2;
            this.drawBox(vertexConsumer, matrix4f, f3, Math.min(f4, f5), -0.02F, f, Math.max(f4, f5) + 0.08F, 0.02F, -13752008);
            this.drawBox(vertexConsumer, matrix4f, f3, Math.min(f4, f5) - 0.03F, -0.01F, f, Math.min(f4, f5), 0.01F, -4177665);
        }

        this.drawBox(vertexConsumer, matrix4f, -0.15F, 0.76F, -0.02F, 0.0F, 0.82F, 0.02F, -5230354);
    }

    private void drawExcalibur(VertexConsumer vertexConsumer, Matrix4f matrix4f) {
        this.drawBox(vertexConsumer, matrix4f, -0.025F, -0.38F, -0.025F, 0.025F, -0.06F, 0.025F, -12703965);
        this.drawBox(vertexConsumer, matrix4f, -0.045F, -0.44F, -0.045F, 0.045F, -0.38F, 0.045F, -10496);
        this.drawBox(vertexConsumer, matrix4f, -0.22F, -0.06F, -0.04F, 0.22F, -0.02F, 0.04F, -10496);
        this.drawBox(vertexConsumer, matrix4f, -0.25F, -0.04F, -0.03F, -0.21F, 0.04F, 0.03F, -3365632);
        this.drawBox(vertexConsumer, matrix4f, 0.21F, -0.04F, -0.03F, 0.25F, 0.04F, 0.03F, -3365632);
        this.drawBox(vertexConsumer, matrix4f, -0.06F, -0.02F, -0.015F, 0.06F, 0.95F, 0.015F, -1182985);
        this.drawBox(vertexConsumer, matrix4f, -0.015F, -0.02F, -0.018F, 0.015F, 0.85F, 0.018F, -10496);
        this.drawBox(vertexConsumer, matrix4f, -0.04F, 0.95F, -0.01F, 0.04F, 1.05F, 0.01F, -1182985);
    }

    private void drawWarhammer(VertexConsumer vertexConsumer, Matrix4f matrix4f) {
        this.drawBox(vertexConsumer, matrix4f, -0.03F, -0.6F, -0.03F, 0.03F, 0.75F, 0.03F, -13154481);
        this.drawBox(vertexConsumer, matrix4f, -0.04F, 0.5F, -0.04F, 0.04F, 0.56F, 0.04F, -3155748);
        this.drawBox(vertexConsumer, matrix4f, -0.16F, 0.6F, -0.16F, 0.16F, 0.88F, 0.16F, -12232092);
        this.drawBox(vertexConsumer, matrix4f, -0.18F, 0.62F, -0.18F, 0.18F, 0.86F, -0.16F, -7297874);
        this.drawBox(vertexConsumer, matrix4f, -0.18F, 0.62F, 0.16F, 0.18F, 0.86F, 0.18F, -7297874);
        this.drawBox(vertexConsumer, matrix4f, -0.04F, 0.7F, 0.16F, 0.04F, 0.78F, 0.45F, -13154481);
        this.drawBox(vertexConsumer, matrix4f, -0.02F, 0.72F, 0.45F, 0.02F, 0.76F, 0.55F, -3155748);
        this.drawBox(vertexConsumer, matrix4f, -0.03F, 0.88F, -0.03F, 0.03F, 1.02F, 0.03F, -3155748);
    }

    private void drawDagger(VertexConsumer vertexConsumer, Matrix4f matrix4f) {
        this.drawBox(vertexConsumer, matrix4f, -0.02F, -0.24F, -0.02F, 0.02F, -0.04F, 0.02F, -14606047);
        this.drawBox(vertexConsumer, matrix4f, -0.035F, -0.28F, -0.035F, 0.035F, -0.24F, 0.035F, -5194043);
        this.drawBox(vertexConsumer, matrix4f, -0.08F, -0.04F, -0.03F, 0.08F, -0.02F, 0.03F, -12434878);
        this.drawBox(vertexConsumer, matrix4f, -0.035F, -0.02F, -0.012F, 0.035F, 0.38F, 0.012F, -1249295);
        this.drawBox(vertexConsumer, matrix4f, -0.02F, 0.38F, -0.008F, 0.02F, 0.46F, 0.008F, -1249295);
        this.drawBox(vertexConsumer, matrix4f, 0.035F, 0.02F, -0.01F, 0.055F, 0.18F, 0.01F, -3155748);
    }

    private void drawDemonBlade(VertexConsumer vertexConsumer, Matrix4f matrix4f) {
        this.drawBox(vertexConsumer, matrix4f, -0.03F, -0.38F, -0.03F, 0.03F, -0.05F, 0.03F, -15007744);
        this.drawBox(vertexConsumer, matrix4f, -0.05F, -0.42F, -0.05F, 0.05F, -0.38F, 0.05F, -59580);
        this.drawBox(vertexConsumer, matrix4f, -0.18F, -0.05F, -0.05F, 0.18F, 0.0F, 0.05F, -14613500);
        this.drawBox(vertexConsumer, matrix4f, -0.06F, -0.06F, -0.06F, 0.06F, 0.02F, 0.06F, -59580);

        for (int i = 0; i < 11; i++) {
            float f = i * 0.08F;
            float f2 = f + 0.08F;
            float f3 = i % 2 == 0 ? 0.025F : -0.01F;
            this.drawBox(vertexConsumer, matrix4f, -0.05F - f3, f, -0.018F, 0.05F + f3, f2, 0.018F, -15464434);
            this.drawBox(vertexConsumer, matrix4f, -0.06F - f3, f, -0.008F, -0.05F - f3, f2, 0.008F, -59580);
            this.drawBox(vertexConsumer, matrix4f, 0.05F + f3, f, -0.008F, 0.06F + f3, f2, 0.008F, -59580);
        }

        this.drawBox(vertexConsumer, matrix4f, -0.02F, 0.88F, -0.01F, 0.02F, 1.0F, 0.01F, -59580);
    }

    private void drawBox(
        VertexConsumer vertexConsumer, Matrix4f matrix4f, float f, float f2, float f3, float f4, float f5, float f6, int i
    ) {
        int red = i >> 16 & 0xFF;
        int green = i >> 8 & 0xFF;
        int blue = i & 0xFF;
        int alpha = i >> 24 & 0xFF;
        if (alpha == 0) {
            alpha = 255;
        }

        this.drawQuad(vertexConsumer, matrix4f, f, f2, f6, f4, f2, f6, f4, f5, f6, f, f5, f6, red, green, blue, alpha);
        this.drawQuad(vertexConsumer, matrix4f, f4, f2, f3, f, f2, f3, f, f5, f3, f4, f5, f3, red, green, blue, alpha);
        this.drawQuad(
            vertexConsumer,
            matrix4f,
            f,
            f2,
            f3,
            f,
            f2,
            f6,
            f,
            f5,
            f6,
            f,
            f5,
            f3,
            (int)(red * 0.8F),
            (int)(green * 0.8F),
            (int)(blue * 0.8F),
            alpha
        );
        this.drawQuad(
            vertexConsumer,
            matrix4f,
            f4,
            f2,
            f6,
            f4,
            f2,
            f3,
            f4,
            f5,
            f3,
            f4,
            f5,
            f6,
            (int)(red * 0.8F),
            (int)(green * 0.8F),
            (int)(blue * 0.8F),
            alpha
        );
        this.drawQuad(
            vertexConsumer,
            matrix4f,
            f,
            f5,
            f3,
            f,
            f5,
            f6,
            f4,
            f5,
            f6,
            f4,
            f5,
            f3,
            (int)Math.min(255.0F, red * 1.15F),
            (int)Math.min(255.0F, green * 1.15F),
            (int)Math.min(255.0F, blue * 1.15F),
            alpha
        );
        this.drawQuad(
            vertexConsumer,
            matrix4f,
            f,
            f2,
            f6,
            f,
            f2,
            f3,
            f4,
            f2,
            f3,
            f4,
            f2,
            f6,
            (int)(red * 0.65F),
            (int)(green * 0.65F),
            (int)(blue * 0.65F),
            alpha
        );
    }

    private void drawQuad(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        float f10,
        float f11,
        float f12,
        int red,
        int green,
        int blue,
        int alpha
    ) {
        boolean flag = f == f4 && f4 == f7;
        boolean flag2 = !flag && f2 == f5 && f5 == f8;
        this.addVertex(vertexConsumer, matrix4f, f, f2, f3, flag, flag2, red, green, blue, alpha);
        this.addVertex(vertexConsumer, matrix4f, f4, f5, f6, flag, flag2, red, green, blue, alpha);
        this.addVertex(vertexConsumer, matrix4f, f7, f8, f9, flag, flag2, red, green, blue, alpha);
        this.addVertex(vertexConsumer, matrix4f, f, f2, f3, flag, flag2, red, green, blue, alpha);
        this.addVertex(vertexConsumer, matrix4f, f7, f8, f9, flag, flag2, red, green, blue, alpha);
        this.addVertex(vertexConsumer, matrix4f, f10, f11, f12, flag, flag2, red, green, blue, alpha);
    }

    private void addVertex(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        float x,
        float y,
        float z,
        boolean flag,
        boolean flag2,
        int red,
        int green,
        int blue,
        int alpha
    ) {
        float u = (flag ? z : x) * 32.0F;
        float v = (flag2 ? z : y) * 32.0F;
        vertexConsumer.vertex(matrix, x, y, z).color(red, green, blue, alpha).texture(u, v);
    }

    private List<Bounds> loadModel(String text) {
        if (this.modelCache.containsKey(text)) {
            return this.modelCache.get(text);
        }

        Identifier id = Identifier.of("client", "zelesta/weapon_models/" + text + ".json");

        try (InputStream inputStream = MinecraftClient.getInstance().getResourceManager().open(id)) {
            JsonObject json = JsonParser.parseReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8)).getAsJsonObject();
            List<Bounds> bounds = new ArrayList<>();
            if (json.has("elements")) {
                for (JsonElement jsonElement : json.getAsJsonArray("elements")) {
                    if (jsonElement.isJsonObject()) {
                        JsonObject json2 = jsonElement.getAsJsonObject();
                        JsonArray jsonArray = json2.getAsJsonArray("from");
                        JsonArray to = json2.getAsJsonArray("to");
                        float minX = (jsonArray.get(0).getAsFloat() - 8.0F) / 16.0F;
                        float minY = (jsonArray.get(1).getAsFloat() - 8.0F) / 16.0F;
                        float minZ = (jsonArray.get(2).getAsFloat() - 8.0F) / 16.0F;
                        float maxX = (to.get(0).getAsFloat() - 8.0F) / 16.0F;
                        float maxY = (to.get(1).getAsFloat() - 8.0F) / 16.0F;
                        float maxZ = (to.get(2).getAsFloat() - 8.0F) / 16.0F;
                        int color = json2.has("color") ? json2.get("color").getAsInt() : -2236963;
                        bounds.add(new Bounds(minX, minY, minZ, maxX, maxY, maxZ, color));
                    }
                }
            }

            this.modelCache.put(text, bounds);
            return bounds;
        } catch (Throwable throwable) {
            this.modelCache.put(text, null);
            return null;
        }
    }

    @Environment(EnvType.CLIENT)
    private record Bounds(float minX, float minY, float minZ, float maxX, float maxY, float maxZ, int color) {
    }
}
