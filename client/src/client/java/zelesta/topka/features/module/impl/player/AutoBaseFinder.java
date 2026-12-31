package zelesta.topka.features.module.impl.player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jspecify.annotations.Nullable;
import zelesta.engine.Client;
import zelesta.hud.notify.Notifications;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.features.module.impl.player.basefinder.BaseControls;
import zelesta.topka.features.module.impl.player.basefinder.BaseDamage;
import zelesta.topka.features.module.impl.player.basefinder.BaseDescent;
import zelesta.topka.features.module.impl.player.basefinder.BaseExtent;
import zelesta.topka.features.module.impl.player.basefinder.BaseEyes;
import zelesta.topka.features.module.impl.player.basefinder.BaseGuard;
import zelesta.topka.features.module.impl.player.basefinder.BaseHome;
import zelesta.topka.features.module.impl.player.basefinder.BaseInventory;
import zelesta.topka.features.module.impl.player.basefinder.BaseKit;
import zelesta.topka.features.module.impl.player.basefinder.BaseLook;
import zelesta.topka.features.module.impl.player.basefinder.BasePlan;
import zelesta.topka.features.module.impl.player.basefinder.BaseRtp;
import zelesta.topka.features.module.impl.player.basefinder.BaseSeen;
import zelesta.topka.features.module.impl.player.basefinder.BaseSites;
import zelesta.topka.features.module.impl.player.basefinder.BaseStore;
import zelesta.topka.features.module.impl.player.basefinder.BaseWings;
import zelesta.topka.features.module.impl.utils.ChunkFinder;
import zelesta.topka.features.module.impl.utils.FindReporter;
import zelesta.topka.other.config.ZelestaPaths;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.roles.CommandBudget;

@ModuleInfo(
    name = "Auto Base Finder",
    desc = "Auto base & spawner scan",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public final class AutoBaseFinder extends Module {
    private static final int INT_NEG_1531075 = -1531075;
    private static final int LANDING_SETTLE_TICKS = 40;
    private static final int ACTION_PAUSE_TICKS = 15;
    private static final int INSPECT_TIMEOUT_TICKS = 2400;
    private static final int ROUTINE_INTERVAL_TICKS = 5;
    private static final int LOOK_INTERVAL_TICKS = 8;
    private static final int PLAN_REFRESH_TICKS = 60;
    private static final double SAME_BASE_DISTANCE = 40.0;
    private static final double MAX_SITE_DISTANCE = 140.0;
    private static final double ARRIVAL_DISTANCE = 8.0;
    private static final double MAX_CLUE_DISTANCE = 220.0;
    private final BooleanSetting rtpFirst = new BooleanSetting(this, "RTP First", true);
    private final StringSetting command = new StringSetting(this, "Command", "rtp");
    private final StringSetting region = new StringSetting(this, "Region", "");
    private final SliderSetting areaRadius = new SliderSetting(this, "Area Radius", 500.0F, 100.0F, 3000.0F, 50.0F);
    private final SliderSetting digY = new SliderSetting(this, "Dig Y", -30.0F, -60.0F, 20.0F, 1.0F);
    private final SliderSetting minStorage = new SliderSetting(this, "Min Storage", 12.0F, 1.0F, 100.0F, 1.0F);
    private final BooleanSetting bigBasesOnly = new BooleanSetting(this, "Big Bases Only", false);
    private final BooleanSetting farms = new BooleanSetting(this, "Farms", true);
    private final BooleanSetting loneSpawners = new BooleanSetting(this, "Lone Spawners", true);
    private final BooleanSetting followClues = new BooleanSetting(this, "Follow Clues", true);
    private final BooleanSetting openChests = new BooleanSetting(this, "Open Chests", true);
    private final BooleanSetting elytra = new BooleanSetting(this, "Elytra", true);
    private final ModeSetting pace = new ModeSetting(this, "Pace", "Normal", "Fast", "Save fireworks").setVisible(this.elytra::getValue);
    private final ModeSetting whenInDanger = new ModeSetting(
        this, "When In Danger", "RTP away", "Home, then RTP away", "Log out", "Pause", "Go on"
    );
    private final SliderSetting dangerHealth = new SliderSetting(this, "Danger Health", 6.0F, 1.0F, 9.0F, 0.5F);
    private final BooleanSetting watchPlayers = new BooleanSetting(this, "Watch Players", true);
    private final ModeSetting playerCloseBy = new ModeSetting(
            this, "Player Close By", "RTP away", "Home, then RTP away", "Log out", "Pause", "Go on"
        )
        .setVisible(this.watchPlayers::getValue);
    private final SliderSetting playerRange = new SliderSetting(this, "Player Range", 100.0F, 20.0F, 300.0F, 10.0F)
        .setVisible(this.watchPlayers::getValue);
    private final BooleanSetting playerBelowY0 = new BooleanSetting(this, "Player Below Y 0", true);
    private final BooleanSetting fightMobs = new BooleanSetting(this, "Fight Mobs", true);
    private final BooleanSetting takeOver = new BooleanSetting(this, "Take Over", true);
    private final SliderSetting resumeAfter = new SliderSetting(this, "Resume After", 8.0F, 2.0F, 60.0F, 1.0F)
        .setVisible(this.takeOver::getValue);
    private final ModeSetting afterFind = new ModeSetting(this, "After Find", "Keep going", "Stop");
    private final BooleanSetting setHome = new BooleanSetting(this, "Set Home", false);
    private final StringSetting homeCommand = new StringSetting(this, "Home Command", "sethome").setVisible(this.setHome::getValue);
    private final BooleanSetting notify = new BooleanSetting(this, "Notify", true);
    private final BooleanSetting log = new BooleanSetting(this, "Log", true);
    private final BooleanSetting waypoints = new BooleanSetting(this, "Waypoints", true);
    private final CommandBudget commandBudget = new CommandBudget();
    private final BaseKit baseKit = new BaseKit();
    private final BaseGuard baseGuard = new BaseGuard();
    private final BaseRtp baseRtp = new BaseRtp();
    private final BaseWings baseWings = new BaseWings();
    private final BaseDescent baseDescent = new BaseDescent();
    private final BaseLook baseLook = new BaseLook();
    private final BaseHome baseHome = new BaseHome();
    private final BaseControls baseControls = new BaseControls();
    private final BaseSeen baseSeen = new BaseSeen();
    private final List<Vec3d> foundBases = new ArrayList<>();
    private final Set<Long> visitedClues = new HashSet<>();
    private final BaseStore baseStore = new BaseStore(ZelestaPaths.MODULES.resolve("findings").resolve("judged.txt"));
    private Type type = Type.READY;
    @Nullable
    private BaseEyes baseEyes;
    @Nullable
    private BasePlan basePlan;
    @Nullable
    private BaseExtent baseExtent;
    @Nullable
    private int[] clueTarget;
    private BaseSites.@Nullable Spot spot;
    @Nullable
    private Vec3d lastBasePos;
    private int tickCount;
    private int landingStartTick;
    private int inspectStartTick;
    private int lookDoneTick;
    private int resumeAtTick;
    private int nextAlarmTick;
    private int nextElytraSwapTick;
    private int elytraSwapAttempts;
    private int placesSearched;
    private int basesFound;
    private boolean userInput;
    private boolean userTookOver;
    private boolean paused;
    private boolean readyAnnounced;
    private boolean chasingClue;
    private boolean rtpAfterHome;
    private boolean enabledChunkFinder;
    private String loadedStoreKey = "";

    public AutoBaseFinder() {
        new ButtonSetting(this, "Open bases.txt", () -> FindReporter.openLog("bases.txt"));
        new ButtonSetting(this, "Forget Findings", () -> {
            this.foundBases.clear();
            this.baseStore.clear();
            this.loadedStoreKey = "";
        });
        ClientReceiveMessageEvents.GAME.register(this::onGameMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register(this::onGameMessage);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.type = Type.READY;
        this.placesSearched = 0;
        this.basesFound = 0;
        this.elytraSwapAttempts = 0;
        this.nextElytraSwapTick = 0;
        this.resumeAtTick = 0;
        this.nextAlarmTick = 0;
        this.userTookOver = false;
        this.paused = false;
        this.userInput = false;
        this.readyAnnounced = false;
        this.chasingClue = false;
        this.rtpAfterHome = false;
        this.loadedStoreKey = "";
        this.clueTarget = null;
        this.spot = null;
        this.basePlan = null;
        this.enabledChunkFinder = false;
        if (this.followClues.getValue() && Client.get() != null && Client.get().moduleManager() != null) {
            ChunkFinder chunkFinder = Client.get().moduleManager().get(ChunkFinder.class);
            if (chunkFinder != null && !chunkFinder.isEnabled()) {
                chunkFinder.setEnabled(true);
                this.enabledChunkFinder = true;
            }
        }

        this.baseGuard.reset();
        this.commandBudget.reset();
        this.baseRtp.stop();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.stopActions();
        if (this.baseEyes != null) {
            this.baseEyes.stop();
        }

        this.baseEyes = null;
        this.basePlan = null;
        this.baseRtp.stop();
        this.baseControls.take(false);
        if (this.enabledChunkFinder && Client.get() != null && Client.get().moduleManager() != null) {
            ChunkFinder chunkFinder = Client.get().moduleManager().get(ChunkFinder.class);
            if (chunkFinder != null && chunkFinder.isEnabled()) {
                chunkFinder.setEnabled(false);
            }
        }

        this.enabledChunkFinder = false;
    }

    private void stopActions() {
        if (mc.player != null) {
            this.baseGuard.stop(mc);
        }

        this.baseDescent.stop();
        this.baseWings.stop(mc);
        this.baseLook.stop(mc);
        this.baseHome.stop();
        this.rtpAfterHome = false;
        this.chasingClue = false;
        this.clueTarget = null;
        this.spot = null;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.commandBudget.reset();
        this.baseGuard.reset();
        this.stopActions();
        this.userTookOver = false;
        this.paused = false;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend()) {
            this.commandBudget.packetSent(event.getPacket());
        } else {
            this.commandBudget.packetReceived(event.getPacket());
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        PlayerInput input = event.getInput();
        if (input != null && (input.forward() || input.backward() || input.left() || input.right() || input.jump())) {
            this.userInput = true;
        }

        this.baseControls.apply(event);
    }

    @EventHandler
    public void onTick(EventTick event) {
        this.commandBudget.tick();
        this.tickCount++;
        ClientPlayerEntity player = mc.player;
        if (player != null && mc.world != null) {
            boolean flag8 = this.baseRtp.tick(mc, player);
            boolean userInput = this.userInput;
            this.userInput = false;
            if (this.paused) {
                this.baseControls.take(false);
            } else {
                if (this.tickCount % ROUTINE_INTERVAL_TICKS == 0) {
                    this.baseKit.read(player, true);
                }

                if (this.takeOver.getValue() && userInput && this.type != Type.READY && this.type != Type.RTP) {
                    if (!this.userTookOver) {
                        this.userTookOver = true;
                        this.stopActions();
                        this.announce("You took over, going on in " + this.resumeAfter.getValue().intValue() + "s");
                    }

                    this.resumeAtTick = this.tickCount + this.resumeAfter.getValue().intValue() * 20;
                }

                if (this.userTookOver) {
                    this.baseControls.take(false);
                    if (this.tickCount < this.resumeAtTick) {
                        return;
                    }

                    this.userTookOver = false;
                    this.announce("Going on");
                    if (this.type == Type.PEEK
                        || this.type == Type.HOME
                        || this.type == Type.DOWN) {
                        this.type = Type.GO;
                    }
                }

                this.baseControls.take(true);
                if (flag8 && this.type != Type.RTP && this.type != Type.READY) {
                    this.stopActions();
                    this.startLanding();
                } else {
                    BaseGuard.GuardSettings data = new BaseGuard.GuardSettings(
                        this.dangerHealth.getValue().floatValue(),
                        this.watchPlayers.getValue(),
                        this.playerBelowY0.getValue(),
                        this.playerRange.getValue().floatValue(),
                        this.fightMobs.getValue()
                    );
                    if (!this.baseGuard.tick(mc, player, this.baseKit, data, this.baseWings.flying(), this.baseControls)) {
                        this.handleAlarms();
                        if (this.isEnabled() && !this.paused) {
                            switch (this.type) {
                                case READY:
                                    this.tickReady(player);
                                    break;
                                case RTP:
                                    this.tickRtp(flag8);
                                    break;
                                case LAND:
                                    this.tickLanding(player);
                                    break;
                                case GO:
                                    this.tickSearch(player);
                                    break;
                                case DOWN:
                                    this.tickClimbOut(player);
                                    break;
                                case PEEK:
                                    this.tickInspect(player);
                                    break;
                                case HOME:
                                    this.tickSetHome();
                            }
                        }
                    }
                }
            }
        } else {
            this.baseControls.take(false);
        }
    }

    private void onGameMessage(Text text2, boolean flag8) {
        if (!flag8 && this.isEnabled()) {
            String text3 = text2.getString().toLowerCase().strip();
            this.baseRtp.heard(text3);
            this.baseHome.heard(text3);
        }
    }

    private void handleAlarms() {
        for (BaseGuard.Type alarm : this.baseGuard.alarms()) {
            if (alarm == BaseGuard.Type.PLAYER) {
                this.reactToAlarm(this.playerCloseBy.getValue(), "Player " + this.baseGuard.who() + " is close");
            } else {
                this.reactToAlarm(this.whenInDanger.getValue(), alarm.name().toLowerCase() + " alarm");
            }
        }
    }

    private void reactToAlarm(String text2, String text3) {
        if (this.tickCount >= this.nextAlarmTick && !text2.equals("Go on")) {
            boolean flag8 = text2.equals("RTP away") || text2.equals("Home, then RTP away");
            if (!flag8 || this.type != Type.RTP && this.type != Type.READY) {
                this.nextAlarmTick = this.tickCount + 200;
                switch (text2) {
                    case "Home, then RTP away" -> {
                        this.announce(text3 + ", setting a home and leaving");
                        this.stopActions();
                        this.baseControls.keys(false, false, false, false, false, false);
                        this.baseHome.begin("escape");
                        this.rtpAfterHome = true;
                        this.type = Type.HOME;
                        return;
                    }
                    case "Pause" -> {
                        this.announce(text3 + ", paused. Turn the module off and on to go on");
                        this.stopActions();
                        this.paused = true;
                        return;
                    }
                    case "Log out" -> {
                        this.announce(text3 + ", logging out");
                        if (mc.getNetworkHandler() != null) {
                            mc.getNetworkHandler().getConnection().disconnect(Text.literal("Auto Base Finder: " + text3));
                        }

                        this.setEnabled(false);
                        return;
                    }
                }

                this.announce(text3 + ", leaving");
                this.startRtp();
            }
        }
    }

    private void tickReady(ClientPlayerEntity player) {
        if (this.baseKit.tool == -1) {
            this.disableWithMessage("Put a pickaxe in your inventory");
        } else if (this.elytra.getValue() && this.baseKit.change() && this.elytraSwapAttempts < 3) {
            if (this.tickCount >= this.nextElytraSwapTick
                && BaseInventory.ready(mc, player)
                && BaseInventory.wear(mc, player, this.baseKit.spareElytra, this.baseKit.hotbarRoom(player))) {
                this.elytraSwapAttempts++;
                this.nextElytraSwapTick = this.tickCount + 15;
            }
        } else {
            if (!this.readyAnnounced) {
                this.readyAnnounced = true;
                this.announce("Ready: " + this.baseKit.words());
            }

            if (this.rtpFirst.getValue()) {
                this.startRtp();
            } else {
                this.startLanding();
            }
        }
    }

    private void startRtp() {
        this.stopActions();
        this.baseControls.keys(false, false, false, false, false, false);
        this.baseRtp.begin();
        this.type = Type.RTP;
    }

    private void tickRtp(boolean flag8) {
        this.baseControls.keys(false, false, false, false, false, false);
        if (!flag8 && this.baseRtp.state() != BaseRtp.State.LANDED) {
            this.baseRtp.send(mc, this.commandBudget, this.command.getValue(), this.region.getValue());
            if (this.baseRtp.state() == BaseRtp.State.FAILED) {
                this.disableWithMessage(this.baseRtp.why());
            }
        } else {
            this.startLanding();
        }
    }

    private void startLanding() {
        this.baseRtp.stop();
        this.landingStartTick = this.tickCount;
        this.type = Type.LAND;
    }

    private void tickLanding(ClientPlayerEntity player) {
        this.baseControls.keys(false, false, false, false, false, false);
        if (this.tickCount - this.landingStartTick >= LANDING_SETTLE_TICKS) {
            if (this.baseEyes != null) {
                this.baseEyes.stop();
            }

            this.baseEyes = new BaseEyes();
            this.baseSeen.world(mc.world.getRegistryKey().getValue().toString());
            this.loadFoundBases();
            this.visitedClues.clear();
            this.chasingClue = false;
            this.baseExtent = BaseExtent.here(mc);
            int intValue = this.areaRadius.getValue().intValue();
            int blockX = player.getBlockX();
            int blockZ = player.getBlockZ();
            BasePlan.Bounds bounds = new BasePlan.Bounds(blockX - intValue, blockZ - intValue, blockX + intValue, blockZ + intValue);
            if (this.baseExtent != null) {
                bounds = this.baseExtent.clip(bounds);
            }

            if (bounds == null) {
                this.announce("This spot is outside the world border");
                this.startRtp();
            } else {
                this.basePlan = new BasePlan(List.of(bounds));
                this.basePlan.lay(this.baseEyes.radius(), player.getX(), player.getZ());
                this.basePlan.known(this::isChunkScanned);
                this.placesSearched++;
                this.clueTarget = null;
                this.type = Type.GO;
            }
        }
    }

    private String storeKey() {
        return (mc.getCurrentServerEntry() == null ? "" : mc.getCurrentServerEntry().address) + "@" + mc.world.getRegistryKey().getValue();
    }

    private void loadFoundBases() {
        String string = this.storeKey();
        if (!string.equals(this.loadedStoreKey)) {
            this.loadedStoreKey = string;

            for (Vec3d vec : this.baseStore.load(string)) {
                if (!this.isNearFoundBase(vec)) {
                    this.foundBases.add(vec);
                }
            }
        }
    }

    private void rememberBase(Vec3d vec) {
        this.foundBases.add(vec);
        if (mc.world != null) {
            this.baseStore.add(this.storeKey(), vec);
        }
    }

    private void markBlocked(BasePlan basePlan, int[] ints) {
        if (this.chasingClue) {
            this.chasingClue = false;
        } else {
            basePlan.blocked(ints);
        }
    }

    private void markPassed(BasePlan basePlan) {
        if (this.chasingClue) {
            this.chasingClue = false;
        } else {
            basePlan.passed();
        }
    }

    private boolean clueStop(ClientPlayerEntity player, BasePlan basePlan) {
        if (this.followClues.getValue() && Client.get() != null && Client.get().moduleManager() != null) {
            ChunkFinder chunkFinder = Client.get().moduleManager().get(ChunkFinder.class);
            if (chunkFinder != null && chunkFinder.isEnabled()) {
                Vec3d entityPos = player.getEntityPos();
                BlockPos pos = null;
                double d = MAX_CLUE_DISTANCE;

                for (BlockPos vec : chunkFinder.clueSpots()
                    .stream()
                    .sorted(Comparator.comparingDouble(pos2 -> pos2.getSquaredDistance(entityPos)))
                    .toList()) {
                    long l = (long)(vec.getX() >> 4) << 32 ^ vec.getZ() >> 4 & 4294967295L;
                    if (!this.visitedClues.contains(l) && basePlan.contains(vec.getX(), vec.getZ())) {
                        double d2 = Math.hypot(vec.getX() + 0.5 - entityPos.x, vec.getZ() + 0.5 - entityPos.z);
                        if (!(d2 > d) && !this.isNearFoundBase(Vec3d.ofCenter(vec))) {
                            pos = vec;
                            this.visitedClues.add(l);
                            break;
                        }
                    }
                }

                if (pos == null) {
                    return false;
                } else {
                    this.clueTarget = new int[]{pos.getX(), pos.getZ()};
                    this.chasingClue = true;
                    this.lookDoneTick = 0;
                    this.logFind("Following a clue at " + FindReporter.coordinates(pos));
                    return true;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private boolean isChunkScanned(int i, int i2) {
        int i3 = Math.clamp((long)(this.digY.getValue().intValue() - mc.world.getBottomY() >> 4), 0, 3);
        return this.baseSeen.has(i, i3, i2);
    }

    private void updateEyes(ClientPlayerEntity player) {
        BaseEyes baseEyes = this.baseEyes;
        if (baseEyes != null) {
            if (this.tickCount % LOOK_INTERVAL_TICKS == 0) {
                baseEyes.look(mc.world, player.getEntityPos(), this.baseExtent, null);
            }

            if (baseEyes.drain(this.baseSeen) && this.basePlan != null && this.tickCount % 60 == 0) {
                this.basePlan.known(this::isChunkScanned);
            }
        }
    }

    private void tickSearch(ClientPlayerEntity player) {
        BasePlan basePlan = this.basePlan;
        BaseEyes baseEyes = this.baseEyes;
        if (basePlan != null && baseEyes != null) {
            this.updateEyes(player);
            if (this.tickCount % 60 == 0) {
                basePlan.known(this::isChunkScanned);
            }

            if (!this.startInspectingSite(player)) {
                if (this.clueTarget == null && !this.clueStop(player, basePlan)) {
                    this.clueTarget = basePlan.next(player.getX(), player.getZ(), baseEyes.radius());
                    this.lookDoneTick = 0;
                    if (this.clueTarget == null || basePlan.done() >= 0.985) {
                        this.moveOn("area searched");
                        return;
                    }
                }

                int[] countArray = this.clueTarget;
                boolean flag8 = player.getY() <= this.digY.getValue().floatValue() + 10.0;
                if (flag8) {
                    this.tickUnderground(player, basePlan, baseEyes, countArray);
                } else {
                    double d = Math.hypot(countArray[0] + 0.5 - player.getX(), countArray[1] + 0.5 - player.getZ());
                    if (d <= ARRIVAL_DISTANCE) {
                        this.baseWings.stop(mc);
                        this.type = Type.DOWN;
                    } else {
                        if (this.baseWings.state() == BaseWings.State.IDLE) {
                            this.baseWings.pace(this.pace.getValue());
                            this.baseWings.to(mc, player, this.baseKit, this.elytra.getValue(), countArray[0] + 0.5, countArray[1] + 0.5, 6.0);
                        }

                        this.baseWings.tick(mc, player, this.baseKit, this.baseControls);
                        if (this.baseWings.state() == BaseWings.State.THERE) {
                            this.baseWings.stop(mc);
                            this.type = Type.DOWN;
                        } else if (this.baseWings.state() == BaseWings.State.FAILED) {
                            this.logFind("Could not reach " + countArray[0] + ", " + countArray[1] + ": " + this.baseWings.why());
                            this.markBlocked(basePlan, countArray);
                            this.baseWings.stop(mc);
                            this.clueTarget = null;
                        }
                    }
                }
            }
        } else {
            this.startLanding();
        }
    }

    private void tickClimbOut(ClientPlayerEntity player) {
        if (this.basePlan != null && this.clueTarget != null) {
            this.updateEyes(player);
            if (this.baseDescent.state() == BaseDescent.State.IDLE) {
                this.baseDescent.down(player, this.baseKit, this.digY.getValue().intValue(), 3);
            }

            this.baseDescent.tick(mc, player, this.baseKit, this.baseControls);
            if (this.baseDescent.state() == BaseDescent.State.THERE) {
                this.baseDescent.stop();
                this.type = Type.GO;
            } else if (this.baseDescent.state() == BaseDescent.State.STUCK) {
                String why = this.baseDescent.why();
                this.baseDescent.stop();
                if (player.getY() > 40.0) {
                    this.logFind("Could not dig down: " + why);
                    this.markBlocked(this.basePlan, this.clueTarget);
                    this.clueTarget = null;
                }

                this.type = Type.GO;
            }
        } else {
            this.type = Type.GO;
        }
    }

    private void tickUnderground(ClientPlayerEntity player, BasePlan basePlan, BaseEyes baseEyes, int[] ints) {
        if (this.baseDescent.state() == BaseDescent.State.IDLE && this.lookDoneTick == 0) {
            this.baseDescent.to(player, this.baseKit, ints[0], this.digY.getValue().intValue(), ints[1], 3);
        }

        this.baseDescent.tick(mc, player, this.baseKit, this.baseControls);
        if (this.baseDescent.state() == BaseDescent.State.THERE) {
            this.baseDescent.stop();
            this.lookDoneTick = this.tickCount + 15;
        } else if (this.baseDescent.state() == BaseDescent.State.STUCK) {
            this.logFind("Tunnel stopped at " + player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ() + ": " + this.baseDescent.why());
            basePlan.see(player.getX(), player.getZ(), baseEyes.radius());
            this.markBlocked(basePlan, ints);
            this.baseDescent.stop();
            this.clueTarget = null;
            return;
        }

        if (this.lookDoneTick != 0) {
            this.baseControls.keys(false, false, false, false, false, false);
            if (this.tickCount >= this.lookDoneTick) {
                basePlan.see(player.getX(), player.getZ(), baseEyes.radius());
                this.markPassed(basePlan);
                this.clueTarget = null;
                this.lookDoneTick = 0;
            }
        }
    }

    private boolean startInspectingSite(ClientPlayerEntity player) {
        BaseEyes baseEyes = this.baseEyes;
        if (baseEyes == null) {
            return false;
        } else {
            for (BaseSites.Spot site : baseEyes.sites()) {
                if (site.qualifies(
                    this.minStorage.getValue().intValue(),
                    this.bigBasesOnly.getValue(),
                    this.farms.getValue(),
                    this.loneSpawners.getValue()
                )) {
                    Vec3d vec = new Vec3d(site.x(), site.y(), site.z());
                    if (!this.isNearFoundBase(vec) && !(vec.distanceTo(player.getEntityPos()) > MAX_SITE_DISTANCE)) {
                        this.baseDescent.stop();
                        this.baseWings.stop(mc);
                        this.spot = site;
                        if (this.openChests.getValue()) {
                            this.baseLook.begin(mc, player, site, baseEyes.spawners, this.baseExtent);
                            this.inspectStartTick = this.tickCount;
                            this.type = Type.PEEK;
                        } else {
                            this.finishInspection(site, site.certain() ? BaseLook.Type.WHOLE : BaseLook.Type.UNSURE);
                        }

                        return true;
                    }
                }
            }

            return false;
        }
    }

    private boolean isNearFoundBase(Vec3d vec) {
        for (Vec3d foundBase : this.foundBases) {
            if (foundBase.distanceTo(vec) < 40.0) {
                return true;
            }
        }

        return false;
    }

    private void tickInspect(ClientPlayerEntity player) {
        BaseSites.Spot spot = this.spot;
        if (spot == null) {
            this.type = Type.GO;
        } else {
            if (this.tickCount - this.inspectStartTick > INSPECT_TIMEOUT_TICKS) {
                this.baseLook.stop(mc);
            }

            this.baseLook.tick(mc, player, this.baseKit, this.baseDescent, this.baseControls);
            if (!this.baseLook.working()) {
                this.baseDescent.stop();
                boolean flag8 = spot.farmSize() > 0 && spot.storage() == 0 && spot.spawners() == 0;
                BaseLook.Type type = this.baseLook.finish(mc, spot, flag8);
                this.type = Type.GO;
                this.spot = null;
                this.finishInspection(spot, type);
            }
        }
    }

    private void finishInspection(BaseSites.Spot spot, BaseLook.Type type) {
        Vec3d pos = new Vec3d(spot.x(), spot.y(), spot.z());
        this.rememberBase(pos);
        BlockPos ofFloored = BlockPos.ofFloored(pos);
        if (type == BaseLook.Type.RAIDED) {
            this.logFind("Raided base (" + (this.baseLook.damage() == BaseDamage.Type.CLEAR
                ? "looted"
                : this.baseLook.damage().name().toLowerCase().replace('_', ' ')) + ") at " + FindReporter.coordinates(ofFloored));
        } else {
            if (type == BaseLook.Type.WHOLE || spot.certain()) {
                this.reportBase(spot, ofFloored);
            }
        }
    }

    private void reportBase(BaseSites.Spot spot, BlockPos vec) {
        this.basesFound++;
        this.lastBasePos = Vec3d.ofCenter(vec);
        String text5 = spot.nearbyStorage() + " storage, " + spot.spawners() + " spawners" + (spot.farmSize() > 0 ? ", farm of " + spot.farmSize() : "") + " at " + FindReporter.coordinates(vec);
        FindReporter.announce("Auto Base Finder", text5, this.notify.getValue());
        if (this.log.getValue()) {
            FindReporter.log("bases.txt", text5);
        }

        if (this.waypoints.getValue()) {
            FindReporter.saveWaypoint("Base", vec, -1531075);
        }

        if (this.setHome.getValue()) {
            this.baseHome.begin("base");
            this.type = Type.HOME;
        } else {
            this.finishAfterFind();
        }
    }

    private void tickSetHome() {
        this.baseControls.keys(false, false, false, false, false, false);
        this.baseHome.tick(mc, this.commandBudget, this.homeCommand.getValue());
        if (!this.baseHome.working()) {
            if (this.rtpAfterHome) {
                this.rtpAfterHome = false;
                this.startRtp();
            } else {
                this.finishAfterFind();
            }
        }
    }

    private void finishAfterFind() {
        if (this.afterFind.is("Stop")) {
            this.announce("Base found, stopping. Bases: " + this.basesFound);
            this.setEnabled(false);
        } else {
            this.moveOn("found a base");
        }
    }

    private void moveOn(String text2) {
        this.announce("Done here (" + text2 + "). Places: " + this.placesSearched + ", bases: " + this.basesFound);
        this.startRtp();
    }

    private void disableWithMessage(String enabledInternal2) {
        this.announce(enabledInternal2);
        this.setEnabled(false);
    }

    private void logFind(String text2) {
        if (this.log.getValue()) {
            FindReporter.log("bases.txt", text2);
        }
    }

    private void announce(String text2) {
        ChatUtil.addChatMessage("[Auto Base Finder] " + text2);
        if (this.notify.getValue()) {
            Notifications.show(Notifications.Kind.INFO, "Auto Base Finder", text2);
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        READY,
        RTP,
        LAND,
        GO,
        DOWN,
        PEEK,
        HOME;
    }
}
