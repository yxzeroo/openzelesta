package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.emotes.Emote;
import zelesta.topka.features.module.impl.render.emotes.EmotePose;
import zelesta.topka.features.module.impl.render.emotes.EmoteProp;
import zelesta.topka.features.module.impl.render.emotes.EmoteState;
import zelesta.topka.features.module.impl.render.emotes.EmoteWheelScreen;
import zelesta.topka.features.module.impl.render.emotes.EmotesAnimator;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Emotes",
    category = Category.RENDER,
    desc = "Radial emote wheel"
)
@Environment(EnvType.CLIENT)
public class Emotes extends Module {
    public final BindSetting bindKey = new BindSetting(this, "Open wheel key", 66);
    public final SliderSetting speed = new SliderSetting(this, "Speed", 1.0F, 0.25F, 2.5F, 0.05F);
    public final BooleanSetting loop = new BooleanSetting(this, "Loop", true);
    public final BooleanSetting thirdPerson = new BooleanSetting(this, "Third person", true);
    public final BooleanSetting interruptOnMove = new BooleanSetting(this, "Interrupt on move", true);
    public final SliderSetting panelScale = new SliderSetting(this, "Panel scale", 1.0F, 0.5F, 2.0F, 0.1F);
    public final BooleanSetting previewRotation = new BooleanSetting(this, "Preview rotation", true);
    public static Emote previewEmote = null;
    public static float previewTime = 0.0F;
    private static Emote emote = null;
    private static long startTime = 0L;
    private static float playbackSpeed = 1.0F;
    private static final float BLEND_IN_SECONDS = 0.3F;
    private static final EmotePose MODEL_POSE = new EmotePose();
    private static final EmotePose PARTICLE_POSE = new EmotePose();
    private static final float PROP_SCALE = 0.8F;
    private static final float MAX_ROOT_HEIGHT = 8.0F;
    private static float lastParticleTime;
    private Perspective perspective = null;

    public static Emotes get() {
        return Instance.get(Emotes.class);
    }

    @Override
    public void onEnable() {
        this.stopEmote();
    }

    @Override
    public void onDisable() {
        this.stopEmote();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.stopEmote();
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player != null && mc.world != null) {
            int bindKey = this.bindKey.get();
            if (bindKey > 0 && event.getKey() == bindKey && mc.currentScreen == null) {
                mc.setScreen(new EmoteWheelScreen(this));
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null && emote != null) {
            if (this.interruptOnMove.getValue()) {
                PlayerInput playerInput = mc.player.input.playerInput;
                boolean flag = playerInput.forward() || playerInput.backward() || playerInput.left() || playerInput.right() || playerInput.jump();
                if (flag) {
                    this.stopEmote();
                    return;
                }
            }

            float emoteTime = getEmoteTime();
            if (!this.loop.getValue() && emoteTime >= emote.getDuration()) {
                this.stopEmote();
            } else {
                EmoteProp prop = emote.getProp();
                if (prop != EmoteProp.NONE) {
                    PARTICLE_POSE.reset();
                    emote.apply(PARTICLE_POSE, emoteTime);
                    EmotesAnimator.spawnParticles(prop, PARTICLE_POSE, emoteTime, lastParticleTime, mc.player, mc.world);
                }

                lastParticleTime = emoteTime;
            }
        }
    }

    private static float getEmoteTime() {
        return (float)(System.currentTimeMillis() - startTime) / 1000.0F * playbackSpeed;
    }

    public void playEmote(Emote emoteKind) {
        if (emoteKind != null && mc.player != null) {
            emote = emoteKind;
            startTime = System.currentTimeMillis();
            lastParticleTime = 0.0F;
            playbackSpeed = this.speed.getValue();
            if (this.thirdPerson.getValue()) {
                if (this.perspective == null) {
                    this.perspective = mc.options.getPerspective();
                }

                mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            }
        } else {
            this.stopEmote();
        }
    }

    public void stopEmote() {
        emote = null;
        startTime = 0L;
        MODEL_POSE.reset();
        if (this.perspective != null && mc.options != null) {
            mc.options.setPerspective(this.perspective);
            this.perspective = null;
        }
    }

    public static boolean isPlaying() {
        return emote != null;
    }

    public static void stamp(PlayerEntityRenderState playerEntityRenderState) {
        Emote emoteKind = previewEmote != null ? previewEmote : emote;
        MinecraftClient client = MinecraftClient.getInstance();
        if (emoteKind != null && client.player != null && playerEntityRenderState.id == client.player.getId()) {
            float f = previewEmote != null ? previewTime : getEmoteTime();
            float f2 = previewEmote != null ? 1.0F : MathHelper.clamp(f / BLEND_IN_SECONDS, 0.0F, 1.0F);
            ((EmoteState)playerEntityRenderState).stampEmote(emoteKind, f, f2 * f2 * (3.0F - 2.0F * f2), previewEmote != null);
        }
    }

    public static void onModelPosed(BipedEntityRenderState bipedEntityRenderState, BipedEntityModel<?> bipedEntityModel) {
        if (bipedEntityRenderState instanceof EmoteState emoteState && emoteState.getStampedEmote() != null) {
            Emote stampedEmote = emoteState.getStampedEmote();
            MODEL_POSE.reset();
            stampedEmote.apply(MODEL_POSE, emoteState.getStampedTime());
            boolean flag = emoteState.isStampedPreview() && stampedEmote.getProp() != EmoteProp.NONE;
            if (flag) {
                MODEL_POSE.rootX = 0.0F;
                MODEL_POSE.rootZ = 0.0F;
                MODEL_POSE.rootUp = Math.min(MODEL_POSE.rootUp, MAX_ROOT_HEIGHT);
            }

            MODEL_POSE.applyTo(bipedEntityModel, emoteState.getStampedWeight());
            if (flag) {
                ModelPart rootPart = bipedEntityModel.getRootPart();
                rootPart.xScale = 0.8F;
                rootPart.yScale = 0.8F;
                rootPart.zScale = 0.8F;
            }
        }
    }
}
