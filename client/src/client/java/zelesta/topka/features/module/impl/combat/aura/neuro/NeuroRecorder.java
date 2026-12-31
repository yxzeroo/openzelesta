package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import zelesta.engine.Client;
import zelesta.hud.module.impl.hud.NotificationsHudModule;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.AutoGApple;
import zelesta.topka.features.module.impl.combat.AutoSoup;
import zelesta.topka.features.module.impl.combat.AutoTotem;
import zelesta.topka.features.module.impl.combat.NoServerDesync;
import zelesta.topka.features.module.impl.combat.NoSlotChange;
import zelesta.topka.features.module.impl.player.ClickHelper;
import zelesta.topka.features.module.impl.player.GhostHand;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Component;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class NeuroRecorder extends Component {
    private static final double SEARCH_RANGE = 8.0;
    private static final double KEEP_RANGE = 10.0;
    private static final double DUMMY_ACQUIRE_RANGE = 6.0;
    private static final double DUMMY_KEEP_RANGE = 14.0;
    private static final float MAX_ACQUIRE_ANGLE = 60.0F;
    private static final float MAX_KEEP_ANGLE = 100.0F;
    private static final double CLOSE_RANGE = 4.5;
    private static final float CLOSE_ANGLE = 25.0F;
    private static final int COMBAT_MEMORY_TICKS = 100;
    private static final int PROGRESS_INTERVAL_TICKS = 10;
    private static final String NEURO_RECORDING = "Neuro recording";
    private static final int AUTOSAVE_FRAMES = 600;
    public static final int MIN_PART_FRAMES = 40;
    public static final int MIN_SESSION_FRAMES = 600;
    private static final Set<Class<? extends Module>> KEPT_COMBAT_MODULES = Set.of(
        AutoTotem.class, AutoGApple.class, AutoSoup.class, NoSlotChange.class, NoServerDesync.class
    );
    private static final Set<Class<? extends Module>> EXTRA_SUPPRESSED_MODULES = Set.of(GhostHand.class, ClickHelper.class);
    private static final List<NeuroFrame> bufferedFrames = new ArrayList<>();
    private static final List<Module> suppressedModules = new ArrayList<>();
    private static boolean recording;
    private static boolean autosaveFailed;
    private static int savedFrames;
    private static boolean attackPending;
    private static int lastAttackAge = -1073741824;
    private static int attackCount;
    private static int fightCount;
    private static LivingEntity trackedTarget;
    private static NeuroDummy neuroDummy;

    public NeuroRecorder() {
        ClientPlayConnectionEvents.DISCONNECT.register((clientPlayNetworkHandler, client) -> this.abortSession());
    }

    public static boolean isRecording() {
        return recording;
    }

    public static int start() {
        return start(null);
    }

    public static int start(NeuroDummy neuroDummy2) {
        bufferedFrames.clear();
        savedFrames = 0;
        autosaveFailed = false;
        attackCount = 0;
        fightCount = 0;
        trackedTarget = null;
        attackPending = false;
        lastAttackAge = -1073741824;
        recording = true;
        neuroDummy = neuroDummy2;
        AttackAura.target = null;

        for (Module module : Client.get().moduleManager().values()) {
            boolean flag3 = module.getCategory() == Category.COMBAT && !KEPT_COMBAT_MODULES.contains(module.getClass());
            if ((flag3 || EXTRA_SUPPRESSED_MODULES.contains(module.getClass())) && !module.isSuppressed()) {
                module.setSuppressed(true);
                suppressedModules.add(module);
            }
        }

        return suppressedModules.size();
    }

    public static int stop() throws IOException {
        recording = false;
        neuroDummy = null;
        trackedTarget = null;
        attackPending = false;

        for (Module module : suppressedModules) {
            module.setSuppressed(false);
        }

        suppressedModules.clear();
        if (!NeuroStore.isTraining()) {
            NotificationsHudModule.setProgress(null);
        }

        try {
            boolean flag3 = savedFrames + bufferedFrames.size() >= 600;
            if (flag3 && bufferedFrames.size() >= MIN_PART_FRAMES) {
                saveBufferedFrames();
            }
        } finally {
            bufferedFrames.clear();
        }

        return savedFrames;
    }

    public static boolean isPracticing() {
        return neuroDummy != null;
    }

    static int pendingFrames() {
        return bufferedFrames.size();
    }

    public static int frameCount() {
        return savedFrames + bufferedFrames.size();
    }

    private static void saveBufferedFrames() throws IOException {
        NeuroStore.saveRecord(bufferedFrames);
        savedFrames = savedFrames + bufferedFrames.size();
        bufferedFrames.clear();
    }

    private static void autosave() {
        try {
            saveBufferedFrames();
        } catch (IOException exception) {
            autosaveFailed = true;
            ChatUtil.addChatMessage("§cNeuro: autosave failed, the rest is kept in memory until §f.neuro stop§c: " + exception.getMessage());
        }
    }

    public static int attackCount() {
        return attackCount;
    }

    public static int fightCount() {
        return fightCount;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (recording && mc.player != null && mc.world != null) {
            if (neuroDummy != null && neuroDummy != NeuroDummy.get()) {
                this.abortSession();
            } else {
                LivingEntity entity = mc.currentScreen == null && mc.player.isAlive() && !RotationComponent.isRotating()
                    ? selectTarget()
                    : null;
                if (entity == null) {
                    trackedTarget = null;
                    if (mc.player.age - lastAttackAge > 5) {
                        attackPending = false;
                    }

                    if (mc.player.age % 10 == 0 && !NeuroStore.isTraining()) {
                        showProgress();
                    }
                } else {
                    boolean attackPending2 = attackPending;
                    attackPending = false;
                    if (entity != trackedTarget) {
                        trackedTarget = entity;
                        fightCount++;
                    }

                    bufferedFrames.add(NeuroCapture.frame(entity, attackPending2));
                    if (attackPending2) {
                        attackCount++;
                    }

                    if (bufferedFrames.size() >= 600 && !autosaveFailed) {
                        autosave();
                    }

                    if (mc.player.age % 10 == 0 && !NeuroStore.isTraining()) {
                        showProgress();
                    }
                }
            }
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (recording && neuroDummy == null && mc.player != null) {
            lastAttackAge = mc.player.age;
            attackPending = true;
            if (event.getTarget() instanceof PlayerEntity player && player != mc.player) {
                trackedTarget = player;
            }
        }
    }

    static void onDummyHit(NeuroDummy neuroDummy2) {
        if (neuroDummy == neuroDummy2 && mc.player != null) {
            lastAttackAge = mc.player.age;
            attackPending = true;
            trackedTarget = neuroDummy2;
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.abortSession();
    }

    private void abortSession() {
        NeuroDummy.remove();
        if (neuroDummy != null) {
            try {
                stop();
            } catch (IOException exception) {
                ChatUtil.addChatMessage("§cNeuro: could not save dummy practice: " + exception.getMessage());
            }
        }

        lastAttackAge = -1073741824;
        attackPending = false;
        trackedTarget = null;
    }

    private static LivingEntity selectTarget() {
        if (neuroDummy != null) {
            double distanceTo = mc.player.distanceTo(neuroDummy);
            if (trackedTarget == neuroDummy) {
                return distanceTo <= DUMMY_KEEP_RANGE ? neuroDummy : null;
            } else {
                return distanceTo <= DUMMY_ACQUIRE_RANGE && angleTo(neuroDummy) <= 60.0F && mc.player.canSee(neuroDummy) ? neuroDummy : null;
            }
        } else {
            boolean flag3 = mc.player.age - lastAttackAge <= COMBAT_MEMORY_TICKS || mc.player.hurtTime > 0;
            if (trackedTarget == null
                || !trackedTarget.isAlive()
                || trackedTarget.isRemoved()
                || !(mc.player.distanceTo(trackedTarget) <= KEEP_RANGE)
                || !flag3 && (!(mc.player.distanceTo(trackedTarget) <= 8.0) || !(angleTo(trackedTarget) <= MAX_KEEP_ANGLE))) {
                PlayerEntity player = null;
                float f = 60.0F;

                for (PlayerEntity entity : mc.world.getPlayers()) {
                    if (entity != mc.player && !(entity instanceof NeuroDummy) && entity.isAlive() && !(mc.player.distanceTo(entity) > 8.0)) {
                        float angleTo2 = angleTo(entity);
                        boolean flag4 = flag3 || mc.player.distanceTo(entity) <= CLOSE_RANGE && angleTo2 <= CLOSE_ANGLE;
                        if (flag4 && angleTo2 < f) {
                            f = angleTo2;
                            player = entity;
                        }
                    }
                }

                return player;
            } else {
                return trackedTarget;
            }
        }
    }

    private static float angleTo(LivingEntity entity) {
        Rotation rotation = Rotation.between(mc.player.getEyePos(), entity.getBoundingBox().getCenter());
        return (float)Math.hypot(MathHelper.wrapDegrees(rotation.yaw - mc.player.getYaw()), rotation.pitch - mc.player.getPitch());
    }

    private static void showProgress() {
        int i = frameCount() / 20;
        String text = String.format(Locale.ROOT, "%d:%02d", i / 60, i % 60);
        String detail = frameCount() < 600 ? text + " / min 0:30" : text;
        NotificationsHudModule.setProgress(
            new NotificationsHudModule.Progress(
                NEURO_RECORDING, detail, -1.0F, String.format(Locale.ROOT, "%d hits | %d fights", attackCount, fightCount)
            )
        );
    }
}
