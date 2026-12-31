package zelesta.topka.features.module.impl.render;

import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import org.joml.Matrix4f;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.features.module.impl.render.pet.CatBrain;
import zelesta.topka.features.module.impl.render.pet.CatRenderer;
import zelesta.topka.features.module.impl.render.pet.PetBrain;
import zelesta.topka.features.module.impl.render.piesek.PiesekBone;
import zelesta.topka.features.module.impl.render.piesek.PiesekBrain;
import zelesta.topka.features.module.impl.render.piesek.PiesekModel;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.other.SoundUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "AnimatedPet",
    desc = "Client pet companion",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class AnimatedPet extends Module {
    public ModeSetting pet = new ModeSetting(this, "Pet", "Dog", "Cat");
    public StringSetting dogName = new StringSetting(this, "Dog name", "Parowkowski Piesek 67").setVisible(this::dog);
    public StringSetting catName = new StringSetting(this, "Cat name", "Mruczka").setVisible(this::cat);
    public BooleanSetting showName = new BooleanSetting(this, "Show name", true);
    public SliderSetting scale = new SliderSetting(this, "Scale", 1.0F, 0.5F, 1.8F, 0.05F);
    public SliderSetting speed = new SliderSetting(this, "Speed", 1.0F, 0.3F, 2.5F, 0.05F);
    public SliderSetting hoverHeight = new SliderSetting(this, "Hover height", 0.0F, 0.0F, 1.5F, 0.05F);
    public SliderSetting maxDistance = new SliderSetting(this, "Max distance", 20.0F, 10.0F, 40.0F, 1.0F);
    public SliderSetting idleInterval = new SliderSetting(this, "Idle interval", 14.0F, 6.0F, 60.0F, 1.0F);
    public BooleanSetting firstPerson = new BooleanSetting(this, "Render in first person", true);
    public MultiBooleanSetting catBehaviors = new MultiBooleanSetting(
            this,
            "Cat behaviors",
            new BooleanSetting("Stretch", true),
            new BooleanSetting("Sit", true),
            new BooleanSetting("Groom", true),
            new BooleanSetting("Sleep", true),
            new BooleanSetting("Chase tail", true),
            new BooleanSetting("Pounce", true),
            new BooleanSetting("Meow", true),
            new BooleanSetting("Zoomies", true)
        )
        .setVisible(this::cat);
    public BooleanSetting flee = new BooleanSetting(this, "Flee", true).setVisible(this::dog);
    public SliderSetting fleeChance = new SliderSetting(this, "Flee chance", 12.0F, 0.0F, 50.0F, 1.0F).setVisible(this::canFlee);
    public SliderSetting fleeDistance = new SliderSetting(this, "Flee distance", 5.0F, 2.0F, 12.0F, 0.5F)
        .setVisible(this::canFlee);
    public BooleanSetting lieDown = new BooleanSetting(this, "Lie down", true).setVisible(this::dog);
    public SliderSetting lieChance = new SliderSetting(this, "Lie chance", 14.0F, 0.0F, 50.0F, 1.0F).setVisible(this::canLieDown);
    public BooleanSetting dig = new BooleanSetting(this, "Dig", true).setVisible(this::dog);
    public SliderSetting digChance = new SliderSetting(this, "Dig chance", 10.0F, 0.0F, 50.0F, 1.0F).setVisible(this::canDig);
    public BooleanSetting bark = new BooleanSetting(this, "Bark", true).setVisible(this::dog);
    public SliderSetting barkChance = new SliderSetting(this, "Bark chance", 12.0F, 0.0F, 50.0F, 1.0F).setVisible(this::canBark);
    public BooleanSetting playBow = new BooleanSetting(this, "Play bow", true).setVisible(this::dog);
    public SliderSetting playBowChance = new SliderSetting(this, "Play bow chance", 10.0F, 0.0F, 50.0F, 1.0F)
        .setVisible(this::canPlayBow);
    public BooleanSetting shake = new BooleanSetting(this, "Shake", true).setVisible(this::dog);
    public SliderSetting shakeChance = new SliderSetting(this, "Shake chance", 8.0F, 0.0F, 50.0F, 1.0F).setVisible(this::canShake);
    public BooleanSetting sniff = new BooleanSetting(this, "Sniff", true).setVisible(this::dog);
    public SliderSetting sniffChance = new SliderSetting(this, "Sniff chance", 25.0F, 0.0F, 50.0F, 1.0F)
        .setVisible(this::canSniff);
    public BooleanSetting hideInBlock = new BooleanSetting(this, "Hide in block", true).setVisible(this::dog);
    public SliderSetting hideChance = new SliderSetting(this, "Hide chance", 6.0F, 0.0F, 50.0F, 1.0F).setVisible(this::canHideInBlock);
    public BooleanSetting jumping = new BooleanSetting(this, "Jumping", true).setVisible(this::dog);
    public SliderSetting jumpChance = new SliderSetting(this, "Jump chance", 20.0F, 0.0F, 50.0F, 1.0F).setVisible(this::canJump);
    public BooleanSetting bite = new BooleanSetting(this, "Bite", true);
    public SliderSetting biteRange = new SliderSetting(this, "Bite range", 8.0F, 3.0F, 16.0F, 0.5F).setVisible(this::canBite);
    public BooleanSetting petting = new BooleanSetting(this, "Petting", true);
    public SliderSetting bellyChance = new SliderSetting(this, "Belly chance", 50.0F, 0.0F, 100.0F, 1.0F)
        .setVisible(this::canBePetted);
    public BooleanSetting barkAtStrangers = new BooleanSetting(this, "Bark at strangers", true).setVisible(this::dog);
    public SliderSetting strangerRadius = new SliderSetting(this, "Stranger radius", 6.0F, 3.0F, 12.0F, 0.5F)
        .setVisible(this::canBarkAtStrangers);
    public BooleanSetting aport = new BooleanSetting(this, "Aport", true).setVisible(this::dog);
    public BooleanSetting sounds = new BooleanSetting(this, "Sounds", true);
    public SliderSetting volume = new SliderSetting(this, "Sound volume", 50.0F, 0.0F, 100.0F, 1.0F).setVisible(this::areSoundsEnabled);
    public MultiBooleanSetting particles = new MultiBooleanSetting(
        this,
        "Particles",
        new BooleanSetting("Hearts", true),
        new BooleanSetting("Flee marks", true),
        new BooleanSetting("Blood", true),
        new BooleanSetting("Dig dust", true),
        new BooleanSetting("Sniff dust", true)
    );
    private static final Identifier BONE_TEXTURE = Identifier.of("minecraft", "textures/item/bone.png");
    private static final long DIG_SOUND_MS = SoundUtil.durationMs("piesek/dig");
    private static final long PETTING_SOUND_MS = SoundUtil.durationMs("piesek/glask");
    private static final double DOG_HITBOX_HEIGHT = 0.95;
    private static final double CAT_HITBOX_HEIGHT = 0.9;
    private static final float PURRING_VOLUME = 1.4F;
    private static final float IDLE_PURR_VOLUME = 0.4F;
    private final PiesekBrain piesekBrain = new PiesekBrain();
    private final PiesekModel piesekModel = new PiesekModel();
    private final CatBrain catBrain = new CatBrain();
    private final CatRenderer catRenderer = new CatRenderer();
    private final Random random = new Random();
    private PiesekBone piesekBone;
    private boolean useWasPressed;
    private long nextHeartTime;
    private long nextFleeMarkTime;
    private long nextDustTime;
    private long nextSniffTime;
    private long nextLaySoundTime;
    private long nextDigSoundTime;
    private long nextPetHeartTime;
    private long nextStrangerCheckTime;
    private long nextSqueakTime;
    private long nextPetSoundTime;
    private long nextPurrTime;

    public static AnimatedPet get() {
        return Instance.get(AnimatedPet.class);
    }

    public boolean dog() {
        return this.pet.is("Dog");
    }

    public boolean cat() {
        return this.pet.is("Cat");
    }

    private boolean canFlee() {
        return this.dog() && this.flee.getValue();
    }

    private boolean canLieDown() {
        return this.dog() && this.lieDown.getValue();
    }

    private boolean canDig() {
        return this.dog() && this.dig.getValue();
    }

    private boolean canBark() {
        return this.dog() && this.bark.getValue();
    }

    private boolean canPlayBow() {
        return this.dog() && this.playBow.getValue();
    }

    private boolean canShake() {
        return this.dog() && this.shake.getValue();
    }

    private boolean canSniff() {
        return this.dog() && this.sniff.getValue();
    }

    private boolean canHideInBlock() {
        return this.dog() && this.hideInBlock.getValue();
    }

    private boolean canJump() {
        return this.dog() && this.jumping.getValue();
    }

    private boolean canBite() {
        return this.bite.getValue();
    }

    private boolean canBePetted() {
        return this.dog() && this.petting.getValue();
    }

    private boolean canBarkAtStrangers() {
        return this.dog() && this.barkAtStrangers.getValue();
    }

    private boolean areSoundsEnabled() {
        return this.sounds.getValue();
    }

    private PetBrain activeBrain() {
        return (this.dog() ? this.piesekBrain : this.catBrain);
    }

    private double hitboxHeight() {
        return this.dog() ? DOG_HITBOX_HEIGHT : CAT_HITBOX_HEIGHT;
    }

    public boolean startFetch() {
        if (this.dog() && this.aport.getValue() && this.piesekBone == null && !this.piesekBrain.isEngaged() && mc.player != null && mc.world != null
            )
         {
            PiesekBrain.PiesekState state = this.piesekBrain.getState();
            if (state != PiesekBrain.PiesekState.FOLLOW && state != PiesekBrain.PiesekState.LAY && state != PiesekBrain.PiesekState.BELLY) {
                return false;
            } else {
                Vec3d eyePos = mc.player.getEyePos();
                float f = this.random.nextFloat() * 360.0F;
                double d = 4.0 + this.random.nextDouble() * 4.0;
                Vec3d vec3d = this.snapToGround(
                    eyePos.x + Math.cos(Math.toRadians(f)) * d, eyePos.z + Math.sin(Math.toRadians(f)) * d, eyePos.y
                );
                this.piesekBone = new PiesekBone();
                this.piesekBone.throwTo(eyePos, vec3d);
                this.piesekBrain.requestFetch(this.piesekBone);
                SoundUtil.playSound_wav("piesek/bark", this.getVolumeScale(), 1.15F);
                return true;
            }
        } else {
            return false;
        }
    }

    public void triggerDog(PiesekBrain.PiesekState piesekState) {
        this.piesekBrain.forceState(piesekState);
    }

    public void triggerCat(CatBrain.State state) {
        this.catBrain.trigger(state);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetPets();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetPets();
    }

    private void resetPets() {
        this.piesekBrain.reset();
        this.catBrain.reset();
        this.piesekBone = null;
        this.useWasPressed = false;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            if (this.dog()) {
                if (this.piesekBone != null) {
                    this.piesekBone.update();
                    if (this.piesekBone.isDone()) {
                        this.piesekBone = null;
                    }
                }

                this.piesekBrain.tick();
                this.updateDogPetting(currentTimeMillis);
                this.aggroAtStrangers(currentTimeMillis);
                this.spawnDogEffects(currentTimeMillis);
                this.playDogSounds(currentTimeMillis);
            } else {
                this.catBrain.tick();
                this.updateCatPetting(currentTimeMillis);
                this.spawnCatEffects(currentTimeMillis);
                this.playCatSounds(currentTimeMillis);
            }

            this.handleStrike();
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (this.bite.getValue()
            && mc.player != null
            && event.getTarget() instanceof LivingEntity entity
            && entity.isAlive()
            && !(entity.distanceTo(mc.player) > this.biteRange.getValue())) {
            if (this.dog()) {
                this.piesekBone = null;
            }

            this.activeBrain().engage(entity);
        }
    }

    private void handleStrike() {
        PetBrain petBrain = this.activeBrain();
        if (petBrain.consumeStrike() && petBrain.getPrey() != null) {
            Vec3d attachPoint = petBrain.getAttachPoint();
            boolean dog = this.dog();
            if (this.sounds.getValue() && this.random.nextInt(3) == 0) {
                if (dog) {
                    SoundUtil.playSound_wav("piesek/squeak", this.getVolumeScale() * 0.7F, 0.85F + this.random.nextFloat() * 0.3F);
                } else {
                    mc.world
                        .playSound(
                            mc.player,
                            BlockPos.ofFloored(attachPoint),
                            SoundEvents.ENTITY_CAT_HISS,
                            SoundCategory.NEUTRAL,
                            this.getVolumeScale(),
                            0.9F + this.random.nextFloat() * 0.3F
                        );
                }
            }

            if (!dog || this.particles.getValue("Blood")) {
                for (int i = 0; i < 3; i++) {
                    mc.particleManager
                        .addParticle(
                            dog ? ParticleTypes.DAMAGE_INDICATOR : ParticleTypes.CRIT,
                            attachPoint.x + (this.random.nextDouble() - 0.5) * 0.3,
                            attachPoint.y + (this.random.nextDouble() - 0.5) * 0.25,
                            attachPoint.z + (this.random.nextDouble() - 0.5) * 0.3,
                            (this.random.nextDouble() - 0.5) * 0.12,
                            0.06,
                            (this.random.nextDouble() - 0.5) * 0.12
                        );
                }
            }
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null && this.activeBrain().isSpawned()) {
            if (!mc.options.getPerspective().isFirstPerson() || this.firstPerson.getValue()) {
                float tickDelta = event.getTickDelta();
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                Vec3d pos = this.activeBrain().getPos(tickDelta);
                Immediate entityVertexConsumers = mc.getBufferBuilders().getEntityVertexConsumers();
                MatrixStack matrixStack = event.getMatrixStack();
                int lightAt = this.lightAt(pos);
                float f = mc.player.age + tickDelta;
                matrixStack.push();
                matrixStack.translate(pos.x - cameraPos.x, pos.y - cameraPos.y, pos.z - cameraPos.z);
                if (this.dog()) {
                    this.piesekModel.render(matrixStack, entityVertexConsumers, this.piesekBrain, f, tickDelta, this.scale.getValue(), lightAt);
                } else {
                    this.catRenderer.render(matrixStack, entityVertexConsumers, this.catBrain, f, tickDelta, this.scale.getValue(), lightAt);
                }

                matrixStack.pop();
                if (this.dog() && this.piesekBone != null) {
                    this.renderBone(matrixStack, entityVertexConsumers, cameraPos, tickDelta);
                }

                entityVertexConsumers.draw();
            }
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (this.showName.getValue() && mc.player != null && mc.world != null && this.activeBrain().isSpawned()) {
            Vec3d vec = this.activeBrain()
                .getPos(event.getPartialTicks())
                .add(0.0, this.hitboxHeight() * this.scale.getValue().floatValue() + 0.18, 0.0);
            Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(vec);
            if (!(worldSpaceToScreenSpace.z <= 0.0) && !(worldSpaceToScreenSpace.z >= 1.0)) {
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                if (!(cameraPos.distanceTo(vec) > 32.0)) {
                    String text = this.dog() ? this.dogName.getValue() : this.catName.getValue();
                    float width = Fonts.sf_regular.getWidth(text, 6.0F);
                    float x = (float)worldSpaceToScreenSpace.x;
                    float y = (float)worldSpaceToScreenSpace.y;
                    Draw2D.rect(
                        x - width / 2.0F - 3.0F, y - 2.0F, width + 6.0F, 10.0F, ColorUtil.replAlpha(ColorUtil.background(), 90), 3.0F
                    );
                    Fonts.sf_regular.drawCentered(text, x, y, 6.0F, ColorUtil.WHITE);
                }
            }
        }
    }

    private void updateDogPetting(long l) {
        boolean pressed = mc.options.useKey.isPressed();
        boolean flag2 = pressed && !this.useWasPressed;
        this.useWasPressed = pressed;
        if (this.petting.getValue()) {
            boolean flag3 = pressed && this.isLookingAtPet();
            if (flag2 && flag3 && this.piesekBrain.getPos().distanceTo(mc.player.getEntityPos()) < 3.5) {
                boolean onPetted = this.piesekBrain.onPetted();
                if (onPetted) {
                    this.spawnHearts(this.piesekBrain.getPos().add(0.0, 0.55 * this.scale.getValue().floatValue(), 0.0), 7);
                    if (PETTING_SOUND_MS > 0L) {
                        this.nextPetSoundTime = l + PETTING_SOUND_MS + 200L;
                        SoundUtil.playSound_wav("piesek/glask", this.getVolumeScale() * 0.6F, 1.0F);
                    }
                }

                this.nextPetHeartTime = l + 350L;
            }

            if (flag3 && this.piesekBrain.isBeingPetted()) {
                if (l >= this.nextPetHeartTime) {
                    this.nextPetHeartTime = l + 380L;
                    this.spawnHearts(this.piesekBrain.getPos().add(0.0, 0.5 * this.scale.getValue().floatValue(), 0.0), 2);
                }

                if (PETTING_SOUND_MS > 0L && l >= this.nextPetSoundTime) {
                    this.nextPetSoundTime = l + PETTING_SOUND_MS + 200L;
                    SoundUtil.playSound_wav("piesek/glask", this.getVolumeScale() * 0.5F, 1.0F);
                }
            }
        }
    }

    private void updateCatPetting(long nextPurrTime) {
        boolean pressed = mc.options.useKey.isPressed();
        boolean flag2 = pressed && !this.useWasPressed;
        this.useWasPressed = pressed;
        if (this.petting.getValue()) {
            boolean flag3 = pressed && this.isLookingAtPet();
            boolean flag4 = this.catBrain.getPos().distanceTo(mc.player.getEntityPos()) < 3.5;
            if (flag3 && flag4 && this.catBrain.getState() == CatBrain.State.PURR) {
                this.catBrain.onPetted();
            } else if (flag2 && flag3 && flag4 && this.catBrain.onPetted()) {
                this.spawnHearts(this.catBrain.getPos().add(0.0, 0.5 * this.scale.getValue().floatValue(), 0.0), 5);
                this.nextPetHeartTime = nextPurrTime + 450L;
                this.nextPurrTime = nextPurrTime;
            }

            if (flag3 && this.catBrain.getState() == CatBrain.State.PURR && nextPurrTime >= this.nextPetHeartTime) {
                this.nextPetHeartTime = nextPurrTime + 600L;
                this.spawnHearts(this.catBrain.getPos().add(0.0, 0.5 * this.scale.getValue().floatValue(), 0.0), 2);
            }
        }
    }

    private boolean isLookingAtPet() {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d rotationVec = mc.player.getRotationVec(1.0F);
        Vec3d to = eyePos.add(rotationVec.multiply(4.0));
        Vec3d pos = this.activeBrain().getPos();
        double floatValue = this.scale.getValue().floatValue();
        double d = this.dog() ? 0.55 : 0.4;
        Box box = new Box(
            pos.x - d * floatValue,
            pos.y,
            pos.z - d * floatValue,
            pos.x + d * floatValue,
            pos.y + this.hitboxHeight() * floatValue,
            pos.z + d * floatValue
        );
        return box.raycast(eyePos, to).isPresent();
    }

    private void aggroAtStrangers(long l) {
        if (this.barkAtStrangers.getValue() && !this.piesekBrain.isEngaged() && this.piesekBrain.getState() == PiesekBrain.PiesekState.FOLLOW) {
            if (l >= this.nextStrangerCheckTime) {
                this.nextStrangerCheckTime = l + 2000L;

                for (PlayerEntity player : mc.world.getPlayers()) {
                    if (player != mc.player
                        && player.isAlive()
                        && !Client.get().friendManager().isFriend(player.getName().getString())
                        && player.getEntityPos().distanceTo(mc.player.getEntityPos()) < this.strangerRadius.getValue().floatValue()
                        && this.random.nextInt(100) < 50) {
                        this.piesekBrain.aggroAt(player);
                        return;
                    }
                }
            }
        }
    }

    private void spawnDogEffects(long l) {
        Vec3d pos = this.piesekBrain.getPos();
        PiesekBrain.PiesekState state = this.piesekBrain.getState();
        if (this.piesekBrain.consumePoof()) {
            for (int i = 0; i < 6; i++) {
                double d = (this.random.nextDouble() - 0.5) * 0.5;
                double d2 = (this.random.nextDouble() - 0.5) * 0.5;
                mc.particleManager.addParticle(ParticleTypes.POOF, pos.x + d, pos.y + 0.15, pos.z + d2, 0.0, 0.01, 0.0);
            }
        }

        switch (state) {
            case FOLLOW:
                if (this.particles.getValue("Hearts") && pos.distanceTo(mc.player.getEntityPos()) < 2.8 && l >= this.nextHeartTime) {
                    this.nextHeartTime = l + 2800L + this.random.nextLong(2200L);
                    this.spawnHearts(pos.add(0.0, 0.85 * this.scale.getValue().floatValue(), 0.0), 1);
                }
                break;
            case FLEE:
                if (this.particles.getValue("Flee marks") && l >= this.nextFleeMarkTime) {
                    this.nextFleeMarkTime = l + 450L;
                    mc.particleManager
                        .addParticle(
                            ParticleTypes.ANGRY_VILLAGER, pos.x, pos.y + 0.85 * this.scale.getValue().floatValue(), pos.z, 0.0, 0.0, 0.0
                        );
                }
                break;
            case DIG:
                if (this.particles.getValue("Dig dust") && l >= this.nextDustTime) {
                    this.nextDustTime = l + 140L;
                    BlockPos pos2 = BlockPos.ofFloored(pos.x, pos.y - 0.2, pos.z);
                    BlockStateParticleEffect parameters = new BlockStateParticleEffect(ParticleTypes.BLOCK, mc.world.getBlockState(pos2));
                    float radians = (float)Math.toRadians(this.piesekBrain.getBodyYaw());

                    for (int j = 0; j < 2; j++) {
                        double d3 = (j == 0 ? 1.0 : -1.0) * 0.16;
                        mc.particleManager
                            .addParticle(
                                parameters,
                                pos.x - Math.sin(radians) * 0.35 + Math.cos(radians) * d3,
                                pos.y + 0.08,
                                pos.z + Math.cos(radians) * 0.35 + Math.sin(radians) * d3,
                                (this.random.nextDouble() - 0.5) * 0.18,
                                0.14,
                                (this.random.nextDouble() - 0.5) * 0.18
                            );
                    }
                }
                break;
            case SHAKE:
                if (l >= this.nextDustTime) {
                    this.nextDustTime = l + 110L;

                    for (int k = 0; k < 3; k++) {
                        mc.particleManager
                            .addParticle(
                                ParticleTypes.SPLASH,
                                pos.x + (this.random.nextDouble() - 0.5) * 0.7,
                                pos.y + 0.35 * this.scale.getValue().floatValue(),
                                pos.z + (this.random.nextDouble() - 0.5) * 0.7,
                                (this.random.nextDouble() - 0.5) * 0.3,
                                0.12,
                                (this.random.nextDouble() - 0.5) * 0.3
                            );
                    }
                }
                break;
            case SNIFF:
                if (this.particles.getValue("Sniff dust") && l >= this.nextSniffTime) {
                    this.nextSniffTime = l + 260L;
                    Vec3d mouthWorldPos = this.piesekBrain.mouthWorldPos();
                    mc.particleManager.addParticle(ParticleTypes.SNEEZE, mouthWorldPos.x, mouthWorldPos.y - 0.28, mouthWorldPos.z, 0.0, 0.01, 0.0);
                }
        }
    }

    private void spawnCatEffects(long l) {
        Vec3d pos = this.catBrain.getPos();
        CatBrain.State state = this.catBrain.getState();
        if (state == CatBrain.State.FOLLOW
            && this.particles.getValue("Hearts")
            && pos.distanceTo(mc.player.getEntityPos()) < 2.8
            && l >= this.nextHeartTime) {
            this.nextHeartTime = l + 3200L + this.random.nextLong(2600L);
            this.spawnHearts(pos.add(0.0, 0.8 * this.scale.getValue().floatValue(), 0.0), 1);
        }

        if (state == CatBrain.State.ZOOM && l >= this.nextDustTime) {
            this.nextDustTime = l + 180L;
            mc.particleManager.addParticle(ParticleTypes.POOF, pos.x, pos.y + 0.1, pos.z, 0.0, 0.01, 0.0);
        }
    }

    private void playDogSounds(long l) {
        boolean consumeBarkPulse = this.piesekBrain.consumeBarkPulse();
        boolean consumeTap = this.piesekBrain.consumeTap();
        boolean consumeStep = this.piesekBrain.consumeStep();
        if (this.sounds.getValue()) {
            PiesekBrain.PiesekState state = this.piesekBrain.getState();
            if (consumeStep) {
                this.playStepSound(this.piesekBrain, 1.5F, 0.35F);
            }

            if (consumeBarkPulse) {
                float f = state == PiesekBrain.PiesekState.BARK_ANGRY ? 0.9F : (state == PiesekBrain.PiesekState.BELLY ? 1.2F : 1.0F);
                SoundUtil.playSound_wav(state == PiesekBrain.PiesekState.BARK_ANGRY ? "piesek/bark2" : "piesek/bark", this.getVolumeScale(), f);
            }

            if (consumeTap) {
                SoundUtil.playSound_wav("piesek/step", this.getVolumeScale() * 0.4F, 0.9F + this.random.nextFloat() * 0.3F);
            }

            if (state == PiesekBrain.PiesekState.BELLY && l >= this.nextSqueakTime) {
                this.nextSqueakTime = l + 900L + this.random.nextLong(700L);
                this.piesekBrain.openMouth(0.7F);
                SoundUtil.playSound_wav("piesek/squeak2", this.getVolumeScale() * 0.7F, 1.05F + this.random.nextFloat() * 0.15F);
            }

            if (state == PiesekBrain.PiesekState.LAY && l >= this.nextLaySoundTime) {
                this.nextLaySoundTime = l + 1600L + this.random.nextLong(600L);
                if (mc.player != null && mc.world != null) {
                    mc.world
                        .playSound(
                            mc.player,
                            mc.player.getBlockPos(),
                            SoundEvents.ENTITY_FOX_SLEEP,
                            SoundCategory.NEUTRAL,
                            this.getVolumeScale() * 0.6F,
                            1.0F
                        );
                }
            }

            if (state == PiesekBrain.PiesekState.DIG && l >= this.nextDigSoundTime) {
                this.nextDigSoundTime = l + Math.max(600L, DIG_SOUND_MS);
                SoundUtil.playSound_wav("piesek/dig", this.getVolumeScale() * 0.7F, 1.0F);
            }
        }
    }

    private void playCatSounds(long l) {
        boolean consumeMeow = this.catBrain.consumeMeow();
        boolean consumeStep = this.catBrain.consumeStep();
        if (this.sounds.getValue()) {
            if (consumeStep) {
                this.playStepSound(this.catBrain, 1.9F, 0.18F);
            }

            if (consumeMeow) {
                SoundUtil.playSound_wav("meow", this.getVolumeScale(), 1.15F + this.random.nextFloat() * 0.25F);
            }

            if (this.catBrain.isPurring() && l >= this.nextPurrTime) {
                this.nextPurrTime = l + 2800L;
                float f = this.catBrain.getState() == CatBrain.State.PURR ? PURRING_VOLUME : 0.4F;
                mc.world
                    .playSound(
                        mc.player,
                        BlockPos.ofFloored(this.catBrain.getPos()),
                        SoundEvents.ENTITY_CAT_PURR,
                        SoundCategory.NEUTRAL,
                        this.getVolumeScale() * f,
                        1.0F
                    );
            }
        }
    }

    private void playStepSound(PetBrain petBrain, float f, float f2) {
        Vec3d pos = petBrain.getPos();
        BlockPos pos2 = BlockPos.ofFloored(pos.x, pos.y - 0.2, pos.z);
        BlockSoundGroup soundGroup = mc.world.getBlockState(pos2).getSoundGroup();
        mc.world
            .playSound(
                mc.player,
                pos2,
                soundGroup.getStepSound(),
                SoundCategory.NEUTRAL,
                this.getVolumeScale() * f2,
                soundGroup.getPitch() * f * (0.9F + this.random.nextFloat() * 0.2F)
            );
    }

    private void spawnHearts(Vec3d vec, int i) {
        for (int j = 0; j < i; j++) {
            mc.particleManager
                .addParticle(
                    ParticleTypes.HEART,
                    vec.x + (this.random.nextDouble() - 0.5) * 0.5,
                    vec.y + this.random.nextDouble() * 0.3,
                    vec.z + (this.random.nextDouble() - 0.5) * 0.5,
                    0.0,
                    0.02,
                    0.0
                );
        }
    }

    private float getVolumeScale() {
        return this.volume.getValue() / 100.0F;
    }

    private int lightAt(Vec3d vec) {
        BlockPos pos = BlockPos.ofFloored(vec.x, vec.y + 0.4, vec.z);
        return LightmapTextureManager.pack(mc.world.getLightLevel(LightType.BLOCK, pos), mc.world.getLightLevel(LightType.SKY, pos));
    }

    private Vec3d snapToGround(double x, double z, double y) {
        for (double d = y + 2.0; d >= y - 6.0; d -= 0.5) {
            BlockPos pos = BlockPos.ofFloored(x, d - 0.1, z);
            if (!mc.world.getBlockState(pos).getCollisionShape(mc.world, pos).isEmpty()) {
                return new Vec3d(x, pos.getY() + 1.05, z);
            }
        }

        return new Vec3d(x, y, z);
    }

    private void renderBone(MatrixStack matrices, Immediate immediate, Vec3d vec, float f) {
        Vec3d pos = this.piesekBone.getPos(f);
        float alpha = this.piesekBone.getAlpha();
        if (!(alpha <= 0.02F)) {
            matrices.push();
            matrices.translate(pos.x - vec.x, pos.y - vec.y, pos.z - vec.z);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(this.piesekBone.getSpin()));
            float f2 = 0.16F;
            VertexConsumer buffer = immediate.getBuffer(RenderLayers.entityTranslucent(BONE_TEXTURE, false));
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
            this.boneVertex(buffer, positionMatrix, -f2, -f2, 0.0F, 0.0F, 1.0F, alpha);
            this.boneVertex(buffer, positionMatrix, f2, -f2, 0.0F, 1.0F, 1.0F, alpha);
            this.boneVertex(buffer, positionMatrix, f2, f2, 0.0F, 1.0F, 0.0F, alpha);
            this.boneVertex(buffer, positionMatrix, -f2, f2, 0.0F, 0.0F, 0.0F, alpha);
            matrices.pop();
        }
    }

    private void boneVertex(VertexConsumer vertexConsumer, Matrix4f matrix, float x, float y, float z, float u, float v, float alpha) {
        vertexConsumer.vertex(matrix, x, y, z)
            .color(1.0F, 1.0F, 1.0F, alpha)
            .texture(u, v)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
    }
}
