package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.BillboardEffects;

@ModuleInfo(
    name = "Crypto Pets",
    desc = "Orbiting 3D coins",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class CryptoPets extends Module {
    private static final int MESH_MAGIC = 1112818481;
    private static final int MAX_SPARKLES = 96;
    private static final Identifier MESH_FILE = Identifier.of("client", "models/pets/bitcoin/mesh.bin");
    private static final Identifier SPARKLE_TEXTURE = Identifier.of("client", "textures/particles/sparkle.png");
    private static final RenderPipeline COIN_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/crypto_coin"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.TRIANGLES)
            .withCull(true)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withoutBlend()
            .build()
    );
    private static final List<Entry> COINS = List.of(
        createCoin("Bitcoin", "bitcoin", -552166),
        createCoin("Ethereum", "ethereum", -10322198),
        createCoin("Litecoin", "litecoin", -13345379),
        createCoin("Solana", "solana", -6732289)
    );
    private final BooleanSetting bitcoin = new BooleanSetting("Bitcoin", true);
    private final BooleanSetting ethereum = new BooleanSetting("Ethereum", true);
    private final BooleanSetting litecoin = new BooleanSetting("Litecoin", true);
    private final BooleanSetting solana = new BooleanSetting("Solana", true);
    public final MultiBooleanSetting coins = new MultiBooleanSetting(this, "Coins", this.bitcoin, this.ethereum, this.litecoin, this.solana);
    public final SliderSetting count = new SliderSetting(this, "Count", 4.0F, 1.0F, 12.0F, 1.0F);
    public final SliderSetting size = new SliderSetting(this, "Size", 1.15F, 0.4F, 2.4F, 0.05F);
    public final SliderSetting radius = new SliderSetting(this, "Radius", 1.25F, 0.6F, 3.0F, 0.05F);
    public final SliderSetting orbitSpeed = new SliderSetting(this, "Orbit speed", 1.0F, 0.0F, 3.0F, 0.05F);
    public final SliderSetting heightOffset = new SliderSetting(this, "Height", 1.05F, 0.2F, 2.5F, 0.05F);
    public final BooleanSetting sparkleTrail = new BooleanSetting(this, "Sparkle trail", true);
    public final BooleanSetting inFirstPerson = new BooleanSetting(this, "In first person", true);
    private final BufferAllocator bufferAllocator = new BufferAllocator(262144);
    private final List<Particle> sparkles = new ArrayList<>();
    private final Random random = new Random();
    private final Quaternionf coinRotation = new Quaternionf();
    private final Vector3f rotatedVertex = new Vector3f();
    private float[] meshVertices;
    private int[] meshIndices;
    private boolean meshFailed;
    private double orbitAngle;
    private long lastFrameNanos = System.nanoTime();
    private long lastSparkleTime;

    private static Entry createCoin(String name, String folder, int sparkColor) {
        Identifier id = Identifier.of("client", "models/pets/" + folder + "/albedo.png");
        RenderLayer layer = RenderLayer.of(
            "crypto_coin_" + folder, RenderSetup.builder(COIN_PIPELINE).texture("Sampler0", id).expectedBufferSize(65536).build()
        );
        return new Entry(name, folder, sparkColor, layer);
    }

    private List<Entry> getEnabledCoins() {
        List<Entry> entries = new ArrayList<>(4);
        if (this.bitcoin.getValue()) {
            entries.add(COINS.get(0));
        }

        if (this.ethereum.getValue()) {
            entries.add(COINS.get(1));
        }

        if (this.litecoin.getValue()) {
            entries.add(COINS.get(2));
        }

        if (this.solana.getValue()) {
            entries.add(COINS.get(3));
        }

        return entries;
    }

    private boolean loadMesh() {
        if (this.meshVertices != null) {
            return true;
        } else if (this.meshFailed) {
            return false;
        } else {
            try {
                boolean flag2;
                try (
                    InputStream inputStream = mc.getResourceManager().getResourceOrThrow(MESH_FILE).getInputStream();
                    DataInputStream dataInputStream = new DataInputStream(inputStream);
                ) {
                    if (dataInputStream.readInt() != MESH_MAGIC) {
                        throw new IOException("Invalid coin mesh header");
                    }

                    int intValue = dataInputStream.readInt();
                    if (intValue < 3 || intValue > 3072 || intValue % 3 != 0) {
                        throw new IOException("Invalid coin vertex count: " + intValue);
                    }

                    float[] amountArray = new float[intValue * 5];
                    int[] countArray = new int[intValue];

                    for (int i = 0; i < intValue; i++) {
                        for (int j = 0; j < 5; j++) {
                            float floatValue = dataInputStream.readFloat();
                            if (!Float.isFinite(floatValue)) {
                                throw new IOException("Non-finite coin mesh value");
                            }

                            amountArray[i * 5 + j] = floatValue;
                        }

                        countArray[i] = dataInputStream.readInt();
                    }

                    this.meshVertices = amountArray;
                    this.meshIndices = countArray;
                    flag2 = true;
                }

                return flag2;
            } catch (Exception exception) {
                this.meshFailed = true;
                return false;
            }
        }
    }

    @Override
    protected void onDisable() {
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
        this.meshFailed = false;
    }

    private void reset() {
        this.sparkles.clear();
        this.orbitAngle = 0.0;
        this.lastFrameNanos = System.nanoTime();
    }

    @EventHandler
    public void onTick(EventTick event) {
        long currentTimeMillis = System.currentTimeMillis();
        this.sparkles.removeIf(particle -> currentTimeMillis - particle.born > 650L);

        for (Particle sparkle : this.sparkles) {
            sparkle.pos = sparkle.pos.add(sparkle.vel);
            sparkle.vel = sparkle.vel.multiply(0.92).add(0.0, 0.002, 0.0);
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            if (!mc.options.getPerspective().isFirstPerson() || this.inFirstPerson.getValue()) {
                List<Entry> enabledCoins = this.getEnabledCoins();
                if (!enabledCoins.isEmpty() && this.loadMesh()) {
                    long nanoTime = System.nanoTime();
                    float f = MathHelper.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.1F);
                    this.lastFrameNanos = nanoTime;
                    this.orbitAngle = this.orbitAngle + f * this.orbitSpeed.getValue() * 1.15;
                    float tickDelta = event.getTickDelta();
                    double d = MathHelper.lerp((double)tickDelta, mc.player.lastRenderX, mc.player.getX());
                    double d2 = MathHelper.lerp((double)tickDelta, mc.player.lastRenderY, mc.player.getY());
                    double d3 = MathHelper.lerp((double)tickDelta, mc.player.lastRenderZ, mc.player.getZ());
                    Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                    Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
                    int i = Math.max(1, this.count.getValue().intValue());
                    float radius = this.radius.getValue();
                    float f3 = this.size.getValue() * 0.42F;
                    double d4 = d2 + this.heightOffset.getValue().floatValue();
                    double d5 = nanoTime / 1.0E9;
                    long currentTimeMillis = System.currentTimeMillis();
                    boolean flag2 = this.sparkleTrail.getValue() && currentTimeMillis - this.lastSparkleTime > 45L;
                    if (flag2) {
                        this.lastSparkleTime = currentTimeMillis;
                    }

                    Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                    int length = this.meshIndices.length;

                    for (int j = 0; j < i; j++) {
                        Entry entry = enabledCoins.get(j % enabledCoins.size());
                        double d6 = (Math.PI * 2) * j / i;
                        double d7 = this.orbitAngle + d6;
                        double d8 = Math.sin(d5 * 2.4 + d6 * 1.5) * 0.14;
                        double d9 = d + Math.cos(d7) * radius;
                        double d10 = d4 + d8;
                        double d11 = d3 + Math.sin(d7) * radius;
                        float f4 = (float)(d9 - cameraPos.x);
                        float f5 = (float)(d10 - cameraPos.y);
                        float f6 = (float)(d11 - cameraPos.z);
                        float f7 = (float)(d5 * 2.2 + d6);
                        float f8 = (float)(Math.sin(d5 * 1.3 + d6) * 0.22);
                        this.coinRotation.identity().rotateY(f7).rotateX(f8);
                        VertexConsumer buffer = immediate.getBuffer(entry.layer());

                        for (int k = 0; k < length; k++) {
                            int i2 = k * 5;
                            this.rotatedVertex
                                .set(
                                    this.meshVertices[i2] * f3,
                                    this.meshVertices[i2 + 1] * f3,
                                    this.meshVertices[i2 + 2] * f3
                                );
                            this.coinRotation.transform(this.rotatedVertex);
                            buffer.vertex(positionMatrix, f4 + this.rotatedVertex.x, f5 + this.rotatedVertex.y, f6 + this.rotatedVertex.z)
                                .texture(this.meshVertices[i2 + 3], this.meshVertices[i2 + 4])
                                .color(this.meshIndices[k]);
                        }

                        if (flag2 && this.sparkles.size() < MAX_SPARKLES && this.random.nextFloat() < 0.65F) {
                            this.sparkles
                                .add(
                                    new Particle(
                                        new Vec3d(
                                            d9 + (this.random.nextDouble() - 0.5) * 0.18,
                                            d10 + (this.random.nextDouble() - 0.5) * 0.18,
                                            d11 + (this.random.nextDouble() - 0.5) * 0.18
                                        ),
                                        new Vec3d(
                                            (this.random.nextDouble() - 0.5) * 0.015,
                                            this.random.nextDouble() * 0.012,
                                            (this.random.nextDouble() - 0.5) * 0.015
                                        ),
                                        currentTimeMillis,
                                        entry.sparkColor(),
                                        0.11F + this.random.nextFloat() * 0.09F
                                    )
                                );
                        }
                    }

                    for (Particle particle : this.sparkles) {
                        float f9 = (float)(currentTimeMillis - particle.born) / 650.0F;
                        if (!(f9 >= 1.0F)) {
                            float f10 = 1.0F - f9;
                            int argb = ColorUtil.replAlpha(particle.color, (int)(210.0F * f10 * f10));
                            BillboardEffects.draw(
                                immediate,
                                positionMatrix,
                                SPARKLE_TEXTURE,
                                mc.gameRenderer.getCamera(),
                                cameraPos,
                                particle.pos,
                                particle.scale * (0.4F + 0.6F * f10),
                                f9 * 140.0F,
                                argb,
                                true
                            );
                        }
                    }

                    immediate.draw();
                }
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private record Entry(String name, String folder, int sparkColor, RenderLayer layer) {
    }

    @Environment(EnvType.CLIENT)
    private static final class Particle {
        Vec3d pos;
        Vec3d vel;
        final long born;
        final int color;
        final float scale;

        Particle(Vec3d pos, Vec3d vel, long born, int color, float scale) {
            this.pos = pos;
            this.vel = vel;
            this.born = born;
            this.color = color;
            this.scale = scale;
        }
    }
}
