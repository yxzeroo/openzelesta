package zelesta.topka.features.module.api;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.combat.AimAssist;
import zelesta.topka.features.module.impl.combat.AnchorMacro;
import zelesta.topka.features.module.impl.combat.AntiAnchor;
import zelesta.topka.features.module.impl.combat.AntiBed;
import zelesta.topka.features.module.impl.combat.AntiBot;
import zelesta.topka.features.module.impl.combat.AntiCrystal;
import zelesta.topka.features.module.impl.combat.AntiTrap;
import zelesta.topka.features.module.impl.combat.ArrowCart;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.AttributeSwap;
import zelesta.topka.features.module.impl.combat.AutoAnchor;
import zelesta.topka.features.module.impl.combat.AutoCart;
import zelesta.topka.features.module.impl.combat.AutoDripstone;
import zelesta.topka.features.module.impl.combat.AutoEXP;
import zelesta.topka.features.module.impl.combat.AutoGApple;
import zelesta.topka.features.module.impl.combat.AutoSoup;
import zelesta.topka.features.module.impl.combat.AutoSwap;
import zelesta.topka.features.module.impl.combat.AutoTotem;
import zelesta.topka.features.module.impl.combat.AutoTrap;
import zelesta.topka.features.module.impl.combat.AutoWeb;
import zelesta.topka.features.module.impl.combat.BackTrack;
import zelesta.topka.features.module.impl.combat.BowAimbot;
import zelesta.topka.features.module.impl.combat.BowSpam;
import zelesta.topka.features.module.impl.combat.ClickPearl;
import zelesta.topka.features.module.impl.combat.Criticals;
import zelesta.topka.features.module.impl.combat.CrystalAura;
import zelesta.topka.features.module.impl.combat.CrystalMacro;
import zelesta.topka.features.module.impl.combat.ElytraTarget;
import zelesta.topka.features.module.impl.combat.FakeLag;
import zelesta.topka.features.module.impl.combat.HitBoxExpander;
import zelesta.topka.features.module.impl.combat.Hitboxes;
import zelesta.topka.features.module.impl.combat.MaceAura;
import zelesta.topka.features.module.impl.combat.MaceElytraTarget;
import zelesta.topka.features.module.impl.combat.MaceExploit;
import zelesta.topka.features.module.impl.combat.NoServerDesync;
import zelesta.topka.features.module.impl.combat.NoSlotChange;
import zelesta.topka.features.module.impl.combat.PearlFeint;
import zelesta.topka.features.module.impl.combat.ShieldBreaker;
import zelesta.topka.features.module.impl.combat.ShieldDesync;
import zelesta.topka.features.module.impl.combat.SprintReset;
import zelesta.topka.features.module.impl.combat.TargetPearl;
import zelesta.topka.features.module.impl.combat.TargetStrafe;
import zelesta.topka.features.module.impl.combat.TrapEscaper;
import zelesta.topka.features.module.impl.combat.TriggerBot;
import zelesta.topka.features.module.impl.combat.Velocity;
import zelesta.topka.features.module.impl.display.ClickGui;
import zelesta.topka.features.module.impl.display.HUD;
import zelesta.topka.features.module.impl.movement.AirJump;
import zelesta.topka.features.module.impl.movement.AirStuck;
import zelesta.topka.features.module.impl.movement.AntiLevitation;
import zelesta.topka.features.module.impl.movement.AntiVoid;
import zelesta.topka.features.module.impl.movement.AutoJump;
import zelesta.topka.features.module.impl.movement.AutoWalk;
import zelesta.topka.features.module.impl.movement.BoatControl;
import zelesta.topka.features.module.impl.movement.BoatFly;
import zelesta.topka.features.module.impl.movement.ClickTP;
import zelesta.topka.features.module.impl.movement.Disabler;
import zelesta.topka.features.module.impl.movement.EdgeJump;
import zelesta.topka.features.module.impl.movement.ElytraBoost;
import zelesta.topka.features.module.impl.movement.ElytraFly;
import zelesta.topka.features.module.impl.movement.Flight;
import zelesta.topka.features.module.impl.movement.HighJump;
import zelesta.topka.features.module.impl.movement.Jesus;
import zelesta.topka.features.module.impl.movement.LongJump;
import zelesta.topka.features.module.impl.movement.MoveFix;
import zelesta.topka.features.module.impl.movement.NoClip;
import zelesta.topka.features.module.impl.movement.NoFall;
import zelesta.topka.features.module.impl.movement.NoSlow;
import zelesta.topka.features.module.impl.movement.NoWeb;
import zelesta.topka.features.module.impl.movement.Phase;
import zelesta.topka.features.module.impl.movement.SafeWalk;
import zelesta.topka.features.module.impl.movement.Scaffold;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.features.module.impl.movement.Spider;
import zelesta.topka.features.module.impl.movement.Sprint;
import zelesta.topka.features.module.impl.movement.Step;
import zelesta.topka.features.module.impl.movement.Strafe;
import zelesta.topka.features.module.impl.movement.SuperFirework;
import zelesta.topka.features.module.impl.movement.Timer;
import zelesta.topka.features.module.impl.movement.TridentFly;
import zelesta.topka.features.module.impl.movement.WaterSpeed;
import zelesta.topka.features.module.impl.movement.WindHop;
import zelesta.topka.features.module.impl.player.AirPlace;
import zelesta.topka.features.module.impl.player.AntiAFK;
import zelesta.topka.features.module.impl.player.AutoAccept;
import zelesta.topka.features.module.impl.player.AutoArmor;
import zelesta.topka.features.module.impl.player.AutoBaseFinder;
import zelesta.topka.features.module.impl.player.AutoDodge;
import zelesta.topka.features.module.impl.player.AutoFish;
import zelesta.topka.features.module.impl.player.AutoLeave;
import zelesta.topka.features.module.impl.player.AutoReconnect;
import zelesta.topka.features.module.impl.player.AutoRespawn;
import zelesta.topka.features.module.impl.player.AutoSign;
import zelesta.topka.features.module.impl.player.AutoTPA;
import zelesta.topka.features.module.impl.player.AutoTool;
import zelesta.topka.features.module.impl.player.Avoid;
import zelesta.topka.features.module.impl.player.ChestSwap;
import zelesta.topka.features.module.impl.player.ClickHelper;
import zelesta.topka.features.module.impl.player.DeathCoords;
import zelesta.topka.features.module.impl.player.ElytraHelper;
import zelesta.topka.features.module.impl.player.Extinguish;
import zelesta.topka.features.module.impl.player.FastBreak;
import zelesta.topka.features.module.impl.player.FastPlace;
import zelesta.topka.features.module.impl.player.FreeCam;
import zelesta.topka.features.module.impl.player.FreeLook;
import zelesta.topka.features.module.impl.player.GhostHand;
import zelesta.topka.features.module.impl.player.InventoryMove;
import zelesta.topka.features.module.impl.player.MouseTweaks;
import zelesta.topka.features.module.impl.player.MultiTask;
import zelesta.topka.features.module.impl.player.NoDelay;
import zelesta.topka.features.module.impl.player.NoInteract;
import zelesta.topka.features.module.impl.player.NoPush;
import zelesta.topka.features.module.impl.player.Reach;
import zelesta.topka.features.module.impl.player.StashFinder;
import zelesta.topka.features.module.impl.player.UseWorldTracker;
import zelesta.topka.features.module.impl.player.XCarry;
import zelesta.topka.features.module.impl.render.Ambience;
import zelesta.topka.features.module.impl.render.AnimatedPet;
import zelesta.topka.features.module.impl.render.Animations;
import zelesta.topka.features.module.impl.render.Arrows;
import zelesta.topka.features.module.impl.render.AspectRatio;
import zelesta.topka.features.module.impl.render.AutoFart;
import zelesta.topka.features.module.impl.render.BabyMod;
import zelesta.topka.features.module.impl.render.BlockESP;
import zelesta.topka.features.module.impl.render.BlockHighlight;
import zelesta.topka.features.module.impl.render.Blur;
import zelesta.topka.features.module.impl.render.CameraClip;
import zelesta.topka.features.module.impl.render.Capes;
import zelesta.topka.features.module.impl.render.Chams;
import zelesta.topka.features.module.impl.render.ChunkAnimator;
import zelesta.topka.features.module.impl.render.ClickEffect;
import zelesta.topka.features.module.impl.render.ColorGrade;
import zelesta.topka.features.module.impl.render.CriticalHitEffect;
import zelesta.topka.features.module.impl.render.CrossHair;
import zelesta.topka.features.module.impl.render.CryptoPets;
import zelesta.topka.features.module.impl.render.CustomFog;
import zelesta.topka.features.module.impl.render.CustomSwords;
import zelesta.topka.features.module.impl.render.DashTrail;
import zelesta.topka.features.module.impl.render.DeathSound;
import zelesta.topka.features.module.impl.render.EchoHand;
import zelesta.topka.features.module.impl.render.Emotes;
import zelesta.topka.features.module.impl.render.EndCrystals;
import zelesta.topka.features.module.impl.render.EntityEsp;
import zelesta.topka.features.module.impl.render.ExplosionWave;
import zelesta.topka.features.module.impl.render.FireFlies;
import zelesta.topka.features.module.impl.render.FloatingPets;
import zelesta.topka.features.module.impl.render.FullBright;
import zelesta.topka.features.module.impl.render.Ghosted;
import zelesta.topka.features.module.impl.render.GlassVapor;
import zelesta.topka.features.module.impl.render.GroundTiles;
import zelesta.topka.features.module.impl.render.Hats;
import zelesta.topka.features.module.impl.render.HitColor;
import zelesta.topka.features.module.impl.render.HitEffect;
import zelesta.topka.features.module.impl.render.HitParticles;
import zelesta.topka.features.module.impl.render.HitSound;
import zelesta.topka.features.module.impl.render.HoldMyItems;
import zelesta.topka.features.module.impl.render.ItemChams;
import zelesta.topka.features.module.impl.render.ItemPhysics;
import zelesta.topka.features.module.impl.render.ItemReplacer;
import zelesta.topka.features.module.impl.render.JumpCircle;
import zelesta.topka.features.module.impl.render.JumpEffect;
import zelesta.topka.features.module.impl.render.JumpParticles;
import zelesta.topka.features.module.impl.render.KillEffect;
import zelesta.topka.features.module.impl.render.LineGlyphs;
import zelesta.topka.features.module.impl.render.LiquidArmor;
import zelesta.topka.features.module.impl.render.LogoutSpots;
import zelesta.topka.features.module.impl.render.MotionBlur;
import zelesta.topka.features.module.impl.render.NameTag;
import zelesta.topka.features.module.impl.render.Numbs;
import zelesta.topka.features.module.impl.render.PenisEsp;
import zelesta.topka.features.module.impl.render.PlaceAnimations;
import zelesta.topka.features.module.impl.render.PotionEffects;
import zelesta.topka.features.module.impl.render.Prediction;
import zelesta.topka.features.module.impl.render.Raindrops;
import zelesta.topka.features.module.impl.render.RealisticCars;
import zelesta.topka.features.module.impl.render.Removals;
import zelesta.topka.features.module.impl.render.Saturation;
import zelesta.topka.features.module.impl.render.SeeInvisibles;
import zelesta.topka.features.module.impl.render.ShaderSky;
import zelesta.topka.features.module.impl.render.ShulkerPreview;
import zelesta.topka.features.module.impl.render.SmoothCamera;
import zelesta.topka.features.module.impl.render.Spirits;
import zelesta.topka.features.module.impl.render.StorageTracker;
import zelesta.topka.features.module.impl.render.StormEffects;
import zelesta.topka.features.module.impl.render.SwingAnimation;
import zelesta.topka.features.module.impl.render.TNTTimer;
import zelesta.topka.features.module.impl.render.TargetEsp;
import zelesta.topka.features.module.impl.render.TextLyrics;
import zelesta.topka.features.module.impl.render.ThreeDCubes;
import zelesta.topka.features.module.impl.render.Time;
import zelesta.topka.features.module.impl.render.TotemPop;
import zelesta.topka.features.module.impl.render.TotemSound;
import zelesta.topka.features.module.impl.render.Tracers;
import zelesta.topka.features.module.impl.render.Trails;
import zelesta.topka.features.module.impl.render.Trajectories;
import zelesta.topka.features.module.impl.render.TridentHUD;
import zelesta.topka.features.module.impl.render.ViewModel;
import zelesta.topka.features.module.impl.render.Waypoints;
import zelesta.topka.features.module.impl.render.WetWorld;
import zelesta.topka.features.module.impl.render.WindSway;
import zelesta.topka.features.module.impl.render.Wings;
import zelesta.topka.features.module.impl.render.WorldCubes;
import zelesta.topka.features.module.impl.render.WorldParticles;
import zelesta.topka.features.module.impl.render.Zoom;
import zelesta.topka.features.module.impl.utils.AntiHunger;
import zelesta.topka.features.module.impl.utils.AntiKostka;
import zelesta.topka.features.module.impl.utils.AntiVanish;
import zelesta.topka.features.module.impl.utils.AnticheatDetect;
import zelesta.topka.features.module.impl.utils.AutoClicker;
import zelesta.topka.features.module.impl.utils.AutoPotion;
import zelesta.topka.features.module.impl.utils.CaveAnalyzer;
import zelesta.topka.features.module.impl.utils.ChestStealer;
import zelesta.topka.features.module.impl.utils.ChunkFinder;
import zelesta.topka.features.module.impl.utils.ClientSpoofer;
import zelesta.topka.features.module.impl.utils.CoordsMask;
import zelesta.topka.features.module.impl.utils.DiscordRPC;
import zelesta.topka.features.module.impl.utils.ErrorKillerFlager;
import zelesta.topka.features.module.impl.utils.FakePlayer;
import zelesta.topka.features.module.impl.utils.FlagDetector;
import zelesta.topka.features.module.impl.utils.FpsOptimizer;
import zelesta.topka.features.module.impl.utils.InventoryCleaner;
import zelesta.topka.features.module.impl.utils.InventoryTweaks;
import zelesta.topka.features.module.impl.utils.NameProtect;
import zelesta.topka.features.module.impl.utils.NoServerPack;
import zelesta.topka.features.module.impl.utils.Nuker;
import zelesta.topka.features.module.impl.utils.Panic;
import zelesta.topka.features.module.impl.utils.ServerAlerts;
import zelesta.topka.features.module.impl.utils.SoundBlocker;
import zelesta.topka.features.module.impl.utils.SpawnerRadar;
import zelesta.topka.features.module.impl.utils.VoiceAssistant;
import zelesta.topka.features.module.impl.utils.WaterSteal;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@Environment(EnvType.CLIENT)
public class ModuleManager extends LinkedHashMap<Class<? extends Module>, Module> {
    private List<Module> cachedModules;

    public void init() {
        this.addSorted(
            new AntiAnchor(),
            new AntiBed(),
            new AntiCrystal(),
            new AntiTrap(),
            new AutoAnchor(),
            new ArrowCart(),
            new AttackAura(),
            new AttributeSwap(),
            new AutoCart(),
            new AutoEXP(),
            new AutoGApple(),
            new AutoSoup(),
            new AutoSwap(),
            new AutoTotem(),
            new AutoTrap(),
            new AutoWeb(),
            new AutoDripstone(),
            new BackTrack(),
            new BowSpam(),
            new ClickPearl(),
            new Criticals(),
            new CrystalAura(),
            new CrystalMacro(),
            new AnchorMacro(),
            new ElytraTarget(),
            new FakeLag(),
            new AntiBot(),
            new Step(),
            new ClickTP(),
            new ShieldDesync(),
            new HitBoxExpander(),
            new Hitboxes(),
            new MaceAura(),
            new MaceElytraTarget(),
            new MaceExploit(),
            new NoServerDesync(),
            new NoServerPack(),
            new NoSlotChange(),
            new PearlFeint(),
            new BowAimbot(),
            new ShieldBreaker(),
            new SprintReset(),
            new TargetPearl(),
            new TargetStrafe(),
            new TrapEscaper(),
            new TriggerBot(),
            new AimAssist(),
            new VoiceAssistant(),
            new Velocity(),
            new AirJump(),
            new AirStuck(),
            new AntiLevitation(),
            new AntiVoid(),
            new AutoJump(),
            new AutoWalk(),
            new BoatControl(),
            new BoatFly(),
            new Disabler(),
            new EdgeJump(),
            new ElytraBoost(),
            new ElytraFly(),
            new Flight(),
            new HighJump(),
            new Jesus(),
            new LongJump(),
            new NoClip(),
            new NoFall(),
            new MoveFix(),
            new NoSlow(),
            new NoWeb(),
            new Phase(),
            new SafeWalk(),
            new Scaffold(),
            new Speed(),
            new Spider(),
            new Sprint(),
            new Strafe(),
            new SuperFirework(),
            new Timer(),
            new TridentFly(),
            new WaterSpeed(),
            new WindHop(),
            new AirPlace(),
            new AntiAFK(),
            new AutoAccept(),
            new AutoBaseFinder(),
            new AutoTPA(),
            new AutoArmor(),
            new AutoDodge(),
            new AutoFish(),
            new AutoLeave(),
            new AutoReconnect(),
            new AutoRespawn(),
            new AutoSign(),
            new AutoTool(),
            new Avoid(),
            new ChestSwap(),
            new ClickHelper(),
            new DeathCoords(),
            new ElytraHelper(),
            new Extinguish(),
            new FastBreak(),
            new FastPlace(),
            new FreeCam(),
            new FreeLook(),
            new GhostHand(),
            new InventoryMove(),
            new MouseTweaks(),
            new MultiTask(),
            new NoDelay(),
            new NoInteract(),
            new NoPush(),
            new Reach(),
            new StashFinder(),
            new UseWorldTracker(),
            new XCarry(),
            new AntiHunger(),
            new AutoClicker(),
            new AntiKostka(),
            new AutoPotion(),
            new CaveAnalyzer(),
            new ChunkFinder(),
            new ChestStealer(),
            new ClientSpoofer(),
            new CoordsMask(),
            new ErrorKillerFlager(),
            new FakePlayer(),
            new FlagDetector(),
            new FpsOptimizer(),
            new InventoryTweaks(),
            new NameProtect(),
            new Nuker(),
            new Panic(),
            new AnticheatDetect(),
            new InventoryCleaner(),
            new SoundBlocker(),
            new WaterSteal(),
            new AntiVanish(),
            new SpawnerRadar(),
            new ServerAlerts(),
            new DiscordRPC(),
            new Animations(),
            new Arrows(),
            new AspectRatio(),
            new AutoFart(),
            new BabyMod(),
            new BlockESP(),
            new BlockHighlight(),
            new Blur(),
            new MotionBlur(),
            new PlaceAnimations(),
            new RealisticCars(),
            new Capes(),
            new CameraClip(),
            new ChunkAnimator(),
            new SmoothCamera(),
            new ClickEffect(),
            new ColorGrade(),
            new CriticalHitEffect(),
            new CrossHair(),
            new CryptoPets(),
            new DeathSound(),
            new Emotes(),
            new EndCrystals(),
            new EntityEsp(),
            new FireFlies(),
            new FloatingPets(),
            new CustomFog(),
            new FullBright(),
            new Ghosted(),
            new GlassVapor(),
            new GroundTiles(),
            new ItemChams(),
            new LineGlyphs(),
            new EchoHand(),
            new HitColor(),
            new HitEffect(),
            new HitParticles(),
            new HitSound(),
            new HoldMyItems(),
            new ItemPhysics(),
            new ItemReplacer(),
            new CustomSwords(),
            new Waypoints(),
            new LiquidArmor(),
            new JumpCircle(),
            new JumpEffect(),
            new JumpParticles(),
            new KillEffect(),
            new LogoutSpots(),
            new NameTag(),
            new Hats(),
            new DashTrail(),
            new Numbs(),
            new AnimatedPet(),
            new PenisEsp(),
            new PotionEffects(),
            new Prediction(),
            new Raindrops(),
            new Removals(),
            new Saturation(),
            new SeeInvisibles(),
            new Chams(),
            new ShaderSky(),
            new ShulkerPreview(),
            new StorageTracker(),
            new ThreeDCubes(),
            new SwingAnimation(),
            new TargetEsp(),
            new Spirits(),
            new TextLyrics(),
            new Time(),
            new ExplosionWave(),
            new StormEffects(),
            new WindSway(),
            new TNTTimer(),
            new TotemPop(),
            new TotemSound(),
            new Tracers(),
            new Trails(),
            new Trajectories(),
            new TridentHUD(),
            new ViewModel(),
            new WetWorld(),
            new Wings(),
            new WorldCubes(),
            new WorldParticles(),
            new Ambience(),
            new Zoom(),
            new ClickGui(),
            new HUD()
        );
        this.values().stream().filter(Module::isAutoEnabled).forEach(module -> module.setEnabled(true, false));
        Client.eventHandler().subscribe(this);
    }

    public void addSorted(Module... modules) {
        Arrays.stream(modules).forEach(module -> this.put((Class<? extends Module>)module.getClass(), module));
    }

    public void unregister(Module... modules) {
        Arrays.stream(modules).forEach(module -> this.remove(module.getClass()));
    }

    @EventHandler
    public void onKeyboardPress(EventKey event) {
        Panic panic = this.get(Panic.class);
        boolean flag = panic != null && panic.isEnabled();
        this.values()
            .stream()
            .filter(module -> module.getKey() == event.getKey())
            .filter(module2 -> !flag || module2 == panic)
            .forEach(Module::toggle);
    }

    public <T extends Module> T get(String text) {
        return (T)this.values().stream().filter(module -> module.getName().equalsIgnoreCase(text)).findFirst().orElse(null);
    }

    public <T extends Module> T get(Class<T> classValue) {
        Module module = super.get(classValue);
        return (module != null
            ? classValue.cast(module)
            : this.values().stream().filter(module2 -> classValue.isAssignableFrom(module2.getClass())).map(classValue::cast).findFirst().orElse(null));
    }

    public List<Module> get(Category category) {
        return this.values().stream().filter(module -> module.getCategory() == category).collect(Collectors.toList());
    }

    public Module getModule(String text) {
        return this.values().stream().filter(module -> module.getName().equalsIgnoreCase(text)).findFirst().orElse(null);
    }

    public Module put(Class<? extends Module> classValue, Module module) {
        this.cachedModules = null;
        return super.put(classValue, module);
    }

    public Module remove(Object object) {
        this.cachedModules = null;
        return super.remove(object);
    }

    @Override
    public Collection<Module> values() {
        List<Module> modules = this.cachedModules;
        if (modules == null) {
            modules = super.values()
                .stream()
                .sorted(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toUnmodifiableList());
            this.cachedModules = modules;
        }

        return modules;
    }
}
