package zelesta.topka.features.module.impl.player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.FreeLookUtil;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.math.KeyName;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.math.StopWatch;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "Click Helper",
    desc = "Item & macro keybinds",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class ClickHelper extends Module {
    public BindSetting friend = new BindSetting(this, "Add friend bind", -1);
    public BindSetting perka = new BindSetting(this, "Ender pearl bind", -1);
    public final BindSetting chorusKey = new BindSetting(this, "Chorus bind", -1);
    public final BindSetting expKey = new BindSetting(this, "XP bind", -1);
    public ModeSetting type = new ModeSetting(this, "Mode", "FunTime", "HolyWorld");
    public final BindSetting eyeKey = new BindSetting(this, "Disorientation bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting sugarKey = new BindSetting(this, "Obvious Dust bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting snowKey = new BindSetting(this, "Snowball bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting plastKey = new BindSetting(this, "Plast bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting trapKey = new BindSetting(this, "Trap bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting windKey = new BindSetting(this, "Wind Charge bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting bojAurakey = new BindSetting(this, "God Aura bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting keySerka = new BindSetting(this, "Radeyka bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting keyHilka = new BindSetting(this, "God Water bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting palladinKey = new BindSetting(this, "Paladin bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting assassinKey = new BindSetting(this, "Assassin bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting sleepKey = new BindSetting(this, "Sleeping Potion bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting angerKey = new BindSetting(this, "Wrath bind", -1).setVisible(() -> this.type.is("FunTime"));
    public final BindSetting holyStunKey = new BindSetting(this, "Stun bind", -1).setVisible(() -> this.type.is("HolyWorld"));
    public final BindSetting holyTrapKey = new BindSetting(this, "Trap bind", -1).setVisible(() -> this.type.is("HolyWorld"));
    public final BindSetting holyExplosiveTrapKey = new BindSetting(this, "Explosive Trap bind", -1)
        .setVisible(() -> this.type.is("HolyWorld"));
    public final BindSetting holyExplosiveKey = new BindSetting(this, "Explosive Item bind", -1)
        .setVisible(() -> this.type.is("HolyWorld"));
    public final BindSetting holySnowKey = new BindSetting(this, "Snow Clump bind", -1).setVisible(() -> this.type.is("HolyWorld"));
    private boolean expKeyWasDown = false;
    private int expSlot = -1;
    private int selectedSlot = -1;
    private int expStage = 0;
    private final StopWatch stopWatch = new StopWatch();
    private int selectedSlot2 = -1;
    private int itemStage = 0;
    private final StopWatch itemTimer = new StopWatch();
    private boolean chorusKeyWasDown = false;
    private int chorusSlot = -1;
    private int selectedSlot3 = -1;
    private int chorusStage = 0;
    private final StopWatch chorusTimer = new StopWatch();
    private int itemSlot = -1;
    private Item item = null;
    private String itemName = null;
    private final Map<Item, long[]> cooldownDurations = new ConcurrentHashMap<>();
    private static final int SLOTS_PER_ROW = 20;
    private static final int MIN_SLOT_SPACING = 24;
    private static final int ROW_HEIGHT = 24;
    private static final int SLOT_GAP = 1;
    private static final float LABEL_CORNER_RADIUS = 4.0F;
    private static final float COUNT_PADDING = 3.0F;
    private static final float LABEL_FONT_SIZE = 5.0F;
    private final Map<Item, Animation> cooldownAnimations = new HashMap<>();
    private static final Item[] ITEMS = new Item[]{
        Items.ENDER_EYE,
        Items.SUGAR,
        Items.SNOWBALL,
        Items.DRIED_KELP,
        Items.NETHERITE_SCRAP,
        Items.WIND_CHARGE,
        Items.PHANTOM_MEMBRANE,
        Items.NETHER_STAR,
        Items.POPPED_CHORUS_FRUIT,
        Items.PRISMARINE_SHARD,
        Items.FIRE_CHARGE
    };

    public static ClickHelper getInstance() {
        return Instance.get(ClickHelper.class);
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player != null && mc.world != null && mc.currentScreen == null) {
            this.onKeyPressed(event.getKey());
        }
    }

    private void setMovementKeys(boolean movementKeys) {
        KeyBinding[] keyBindings = new KeyBinding[]{
            mc.options.forwardKey, mc.options.backKey, mc.options.leftKey, mc.options.rightKey, mc.options.jumpKey
        };

        for (KeyBinding keyBinding : keyBindings) {
            boolean pressed = false;
            if (movementKeys) {
                Key fromTranslationKey = InputUtil.fromTranslationKey(keyBinding.getBoundKeyTranslationKey());
                if (fromTranslationKey.getCategory() == Type.MOUSE) {
                    pressed = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), fromTranslationKey.getCode()) == 1;
                } else if (fromTranslationKey.getCode() > 0) {
                    pressed = InputUtil.isKeyPressed(mc.getWindow(), fromTranslationKey.getCode());
                }
            }

            keyBinding.setPressed(pressed);
        }
    }

    private static boolean isKeyDown(int code) {
        if (code < 0 || mc.getWindow() == null) {
            return false;
        } else {
            return code <= 7
                ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), code) == 1
                : InputUtil.isKeyPressed(mc.getWindow(), code);
        }
    }

    @Override
    public void onDisable() {
        this.itemStage = 0;
        if (this.expStage != 0) {
            this.finishExpThrow();
        }

        this.expKeyWasDown = false;
        if (this.chorusStage != 0) {
            this.finishChorus();
        }

        this.chorusKeyWasDown = false;
        super.onDisable();
    }

    private void toggleFriend() {
        if (AttackAura.target == null) {
            HitResult crosshairTarget = mc.crosshairTarget;
            if (crosshairTarget != null && crosshairTarget.getType() == net.minecraft.util.hit.HitResult.Type.ENTITY) {
                if (((EntityHitResult)crosshairTarget).getEntity() instanceof PlayerEntity player) {
                    String string = player.getName().getString();
                    if (!Client.get().friendManager().isFriend(string)) {
                        Client.get().friendManager().add(string);
                    } else {
                        Client.get().friendManager().remove(string);
                    }
                }
            }
        }
    }

    @EventHandler
    public void onCooldownTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            for (Item item : ITEMS) {
                boolean coolingDown = mc.player.getItemCooldownManager().isCoolingDown(item.getDefaultStack());
                long[] cooldownDuration = this.cooldownDurations.get(item);
                if (coolingDown) {
                    if (cooldownDuration == null) {
                        this.cooldownDurations.put(item, new long[]{mc.world.getTime(), -1L});
                    } else if (cooldownDuration[1] < 0L) {
                        float cooldownProgress = mc.player.getItemCooldownManager().getCooldownProgress(item.getDefaultStack(), 0.0F);
                        long l = mc.world.getTime() - cooldownDuration[0];
                        if (l > 0L && cooldownProgress > 0.0F && cooldownProgress < 1.0F) {
                            long l2 = Math.round((float)l / (1.0F - cooldownProgress));
                            if (l2 > 0L) {
                                cooldownDuration[1] = l2;
                            }
                        }
                    }
                } else if (cooldownDuration != null) {
                    this.cooldownDurations.remove(item);
                }
            }
        }
    }

    private void onKeyPressed(int i) {
        if (i == this.friend.get() && i != -1) {
            this.toggleFriend();
        }

        if (i != -1 && this.itemStage == 0 && this.chorusSlot == -1) {
            Item item = null;
            if (i == this.perka.get()) {
                item = Items.ENDER_PEARL;
            }

            if (this.type.is("FunTime")) {
                if (i == this.sugarKey.get()) {
                    item = Items.SUGAR;
                } else if (i == this.eyeKey.get()) {
                    item = Items.ENDER_EYE;
                } else if (i == this.snowKey.get()) {
                    item = Items.SNOWBALL;
                } else if (i == this.plastKey.get()) {
                    item = Items.DRIED_KELP;
                } else if (i == this.trapKey.get()) {
                    item = Items.NETHERITE_SCRAP;
                } else if (i == this.windKey.get()) {
                    item = Items.WIND_CHARGE;
                } else if (i == this.bojAurakey.get()) {
                    item = Items.PHANTOM_MEMBRANE;
                }

                if (i == this.keyHilka.get()) {
                    RotationComponent.update(
                        new Rotation(mc.player.getYaw() + MathUtil.randomValue(-3.0F, 3.0F), 80.0F + MathUtil.randomValue(2.0F, 8.0F)),
                        360.0F,
                        360.0F,
                        2,
                        200
                    );
                    this.useItemByName("Holy Water");
                    return;
                }

                if (i == this.keySerka.get()) {
                    this.useItemByName("Radiation Potion");
                    return;
                }

                if (i == this.palladinKey.get()) {
                    RotationComponent.update(
                        new Rotation(mc.player.getYaw() + MathUtil.randomValue(-3.0F, 3.0F), 80.0F + MathUtil.randomValue(2.0F, 8.0F)),
                        360.0F,
                        360.0F,
                        2,
                        200
                    );
                    this.useItemByName("Paladin Potion");
                    return;
                }

                if (i == this.assassinKey.get()) {
                    RotationComponent.update(
                        new Rotation(mc.player.getYaw() + MathUtil.randomValue(-3.0F, 3.0F), 80.0F + MathUtil.randomValue(2.0F, 8.0F)),
                        360.0F,
                        360.0F,
                        2,
                        200
                    );
                    this.useItemByName("Assassin Potion");
                    return;
                }

                if (i == this.sleepKey.get()) {
                    this.useItemByName("Sedative");
                    return;
                }

                if (i == this.angerKey.get()) {
                    RotationComponent.update(
                        new Rotation(mc.player.getYaw() + MathUtil.randomValue(-3.0F, 3.0F), 80.0F + MathUtil.randomValue(2.0F, 8.0F)),
                        360.0F,
                        360.0F,
                        2,
                        200
                    );
                    this.useItemByName("Rage Potion");
                    return;
                }

                if (item != null) {
                    this.useItem(item);
                }
            } else if (this.type.is("HolyWorld")) {
                if (i == this.holyStunKey.get()) {
                    item = Items.NETHER_STAR;
                } else if (i == this.holyTrapKey.get()) {
                    item = Items.POPPED_CHORUS_FRUIT;
                } else if (i == this.holyExplosiveTrapKey.get()) {
                    item = Items.PRISMARINE_SHARD;
                } else if (i == this.holyExplosiveKey.get()) {
                    item = Items.FIRE_CHARGE;
                } else if (i == this.holySnowKey.get()) {
                    item = Items.SNOWBALL;
                }

                if (item != null) {
                    this.useItem(item);
                }
            }
        }
    }

    private void tickExpThrow() {
        if (mc.player != null && mc.interactionManager != null && mc.currentScreen == null) {
            int expKey = this.expKey.get();
            if (expKey == -1) {
                if (this.expStage != 0) {
                    this.finishExpThrow();
                }

                this.expKeyWasDown = false;
            } else {
                boolean expKeyWasDown = isKeyDown(expKey);
                if (!this.expKeyWasDown && expKeyWasDown && this.itemStage == 0 && this.expStage == 0) {
                    int expSlot = -1;

                    for (int j = 0; j < 36; j++) {
                        if (mc.player.getInventory().getStack(j).getItem() == Items.EXPERIENCE_BOTTLE) {
                            expSlot = j;
                            break;
                        }
                    }

                    if (expSlot == -1) {
                        mc.player.sendMessage(Text.literal("XP not found!").formatted(Formatting.RED), true);
                    } else {
                        this.expSlot = expSlot;
                        this.selectedSlot = mc.player.getInventory().getSelectedSlot();
                        this.expStage = 1;
                        this.stopWatch.reset();
                    }
                }

                this.expKeyWasDown = expKeyWasDown;
                if (this.expStage == 2 && !expKeyWasDown) {
                    this.expStage = 3;
                    this.stopWatch.reset();
                }

                switch (this.expStage) {
                    case 1:
                        if (this.expSlot >= 9) {
                            this.setMovementKeys(false);
                        }

                        if (this.stopWatch.hasTimePassed(50L)) {
                            if (this.expSlot < 9) {
                                mc.player.getInventory().setSelectedSlot(this.expSlot);
                                mc.interactionManager.syncSelectedSlot();
                            } else {
                                this.setMovementKeys(true);
                                mc.interactionManager
                                    .clickSlot(
                                        mc.player.playerScreenHandler.syncId, this.expSlot, this.selectedSlot, SlotActionType.SWAP, mc.player
                                    );
                            }

                            this.expStage = 2;
                        }
                        break;
                    case 2:
                        mc.options.useKey.setPressed(true);
                        RotationComponent.update(new Rotation(FreeLookUtil.freeYaw, 90.0F), 90.0F, 90.0F, 2, 25);
                        break;
                    case 3:
                        mc.options.useKey.setPressed(false);
                        if (this.expSlot >= 9) {
                            this.setMovementKeys(false);
                        }

                        if (this.stopWatch.hasTimePassed(50L)) {
                            if (this.expSlot < 9) {
                                mc.player.getInventory().setSelectedSlot(this.selectedSlot);
                                mc.interactionManager.syncSelectedSlot();
                            } else {
                                mc.interactionManager
                                    .clickSlot(
                                        mc.player.playerScreenHandler.syncId, this.expSlot, this.selectedSlot, SlotActionType.SWAP, mc.player
                                    );
                                mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
                                mc.player.closeHandledScreen();
                                this.setMovementKeys(true);
                            }

                            this.expSlot = -1;
                            this.expStage = 0;
                        }
                }
            }
        }
    }

    private void finishExpThrow() {
        if (mc.player != null && this.expSlot != -1) {
            if (this.expSlot < 9) {
                mc.player.getInventory().setSelectedSlot(this.selectedSlot);
                mc.interactionManager.syncSelectedSlot();
            } else {
                mc.interactionManager
                    .clickSlot(mc.player.playerScreenHandler.syncId, this.expSlot, this.selectedSlot, SlotActionType.SWAP, mc.player);
                mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
                mc.player.closeHandledScreen();
            }

            this.setMovementKeys(true);
        }

        this.expSlot = -1;
        this.expStage = 0;
    }

    private void useItem(Item item) {
        if (mc.player != null) {
            this.itemName = null;
            this.item = item;
            this.startItemUse();
        }
    }

    private void useItemByName(String text2) {
        if (mc.player != null) {
            this.item = null;
            this.itemName = text2.toLowerCase();
            this.startItemUse();
        }
    }

    private void startItemUse() {
        this.itemSlot = -1;

        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty()) {
                if (this.itemName != null) {
                    String toLowerCase = stack.getName().getString().toLowerCase();
                    if (toLowerCase.contains(this.itemName)) {
                        this.itemSlot = i;
                        break;
                    }
                } else if (this.item != null && stack.getItem() == this.item) {
                    this.itemSlot = i;
                    break;
                }
            }
        }

        if (this.itemSlot == -1) {
            String name = this.itemName != null ? this.itemName : this.item.getName().getString();
            mc.player.sendMessage(Text.literal("Item [" + name + "] not found!").formatted(Formatting.RED), true);
        } else {
            this.selectedSlot2 = mc.player.getInventory().getSelectedSlot();
            this.itemTimer.reset();
            this.itemStage = 1;
        }
    }

    private BindSetting[] getHudBinds() {
        return this.type.is("HolyWorld")
            ? new BindSetting[]{
                this.perka,
                this.holyStunKey,
                this.holyTrapKey,
                this.holyExplosiveTrapKey,
                this.holyExplosiveKey,
                this.holySnowKey,
                this.chorusKey
            }
            : new BindSetting[]{
                this.perka,
                this.eyeKey,
                this.sugarKey,
                this.snowKey,
                this.plastKey,
                this.trapKey,
                this.windKey,
                this.bojAurakey,
                this.chorusKey
            };
    }

    private Item[] getHudItems() {
        return this.type.is("HolyWorld")
            ? new Item[]{
                Items.ENDER_PEARL,
                Items.NETHER_STAR,
                Items.POPPED_CHORUS_FRUIT,
                Items.PRISMARINE_SHARD,
                Items.FIRE_CHARGE,
                Items.SNOWBALL,
                Items.CHORUS_FRUIT
            }
            : new Item[]{
                Items.ENDER_PEARL,
                Items.ENDER_EYE,
                Items.SUGAR,
                Items.SNOWBALL,
                Items.DRIED_KELP,
                Items.NETHERITE_SCRAP,
                Items.WIND_CHARGE,
                Items.PHANTOM_MEMBRANE,
                Items.CHORUS_FRUIT
            };
    }

    private List<Integer> getBoundIndices(BindSetting[] bindSettings) {
        List<Integer> list = new ArrayList<>();

        for (int i = 0; i < bindSettings.length; i++) {
            if (bindSettings[i].get() != -1) {
                list.add(i);
            }
        }

        return list;
    }

    private float getKeyLabelWidth(int i) {
        return Fonts.sf_regular.getWidth(KeyName.keyName(i), 5.0F) + 8.0F;
    }

    private float[] getSlotOffsets(List<Integer> list, BindSetting[] bindSettings) {
        float[] floats = new float[list.size()];
        float f = 0.0F;

        for (int i = 0; i < list.size(); i++) {
            if (i % 20 == 0) {
                f = 0.0F;
            } else {
                float keyLabelWidth = this.getKeyLabelWidth(bindSettings[list.get(i - 1)].get());
                float keyLabelWidth2 = this.getKeyLabelWidth(bindSettings[list.get(i)].get());
                f += Math.max(24.0F, (keyLabelWidth + keyLabelWidth2) / 2.0F) + 1.0F;
            }

            floats[i] = f;
        }

        return floats;
    }

    public Vector2f getHudSize() {
        BindSetting[] bindSettings = this.getHudBinds();
        List<Integer> boundIndices = this.getBoundIndices(bindSettings);
        if (boundIndices.isEmpty()) {
            return new Vector2f(0.0F, 0.0F);
        } else {
            float f = 1.0F;
            float[] slotOffsets = this.getSlotOffsets(boundIndices, bindSettings);
            float f2 = 24.0F * f;
            float f3 = 24.0F * f;
            float f4 = 1.0F * f;
            float f5 = 0.0F;

            for (int i = 0; i < boundIndices.size(); i++) {
                float f6 = this.getKeyLabelWidth(bindSettings[boundIndices.get(i)].get()) * f;
                float f7 = slotOffsets[i] * f;
                f5 = Math.max(f5, f7 + Math.max(f2, f2 / 2.0F + f6 / 2.0F));
            }

            int i2 = (boundIndices.size() + 20 - 1) / 20;
            return new Vector2f(f5, i2 * f3 + (i2 - 1) * f4);
        }
    }

    public void renderHud(DrawContext context, float f, float f2) {
        if (mc.player != null && mc.world != null) {
            BindSetting[] bindSettings = this.getHudBinds();
            Item[] items = this.getHudItems();
            List<Integer> boundIndices = this.getBoundIndices(bindSettings);
            if (!boundIndices.isEmpty()) {
                float f3 = 1.0F;
                float f4 = 20.0F * f3;
                float f5 = 20.0F * f3;
                float f6 = 0.0F * f3;
                float f7 = 1.0F * f3;
                float[] slotOffsets = this.getSlotOffsets(boundIndices, bindSettings);

                for (int i = 0; i < boundIndices.size(); i++) {
                    int i2 = boundIndices.get(i);
                    int i3 = bindSettings[i2].get();
                    Item item = items[i2];
                    int i4 = i / 20;
                    float f8 = f + slotOffsets[i] * f3;
                    float f9 = f2 + i4 * (f5 + f6 + f7);
                    RenderUtil.Shapes.glow(
                        f8, f9, f4, f5 - 0.5F * f3, ColorUtil.getColor(0, 0.1F), 5.0F * f3, 12.0F * f3, 1.0F
                    );
                    RenderUtil.Blur.blur(f8, f9, f4, f5, 1.0F, 5.0F * f3, ColorUtil.replAlpha(ColorUtil.background(), 0.6F));
                    Animation ifAbsent = this.cooldownAnimations.computeIfAbsent(item, item3 -> new Animation());
                    ifAbsent.update();
                    ifAbsent.animate(mc.player.getItemCooldownManager().getCooldownProgress(item.getDefaultStack(), 0.0F), 0.12F, Easings.LINEAR);
                    float f10 = MathUtil.clamp(ifAbsent.get(), 0.0F, 1.0F);
                    if (f10 > 0.001F) {
                        float f11 = f5 * f10;
                        float f12 = 5.0F * f3 * MathUtil.clamp((f10 - 0.85F) / 0.15F, 0.0F, 1.0F);
                        RenderUtil.Shapes.rect(
                            f8,
                            f9 + f5 - f11,
                            f4,
                            f11,
                            ColorUtil.getColor(80, 10, 10, 0.7F),
                            f12,
                            f12,
                            5.0F * f3,
                            5.0F * f3
                        );
                    }

                    float f13 = 2.0F;
                    float scaleFactor = mc.getWindow().getScaleFactor();
                    float f14 = f13 / scaleFactor;
                    context.getMatrices().pushMatrix();
                    context.getMatrices().translate((f8 + f4 / 2.0F) * f14, (f9 + f5 / 2.0F - 1.0F * f3) * f14);
                    context.getMatrices().scale(f14 * 0.5F * f3, f14 * 0.5F * f3);
                    context.drawItem(new ItemStack(item), -8, -9);
                    context.getMatrices().popMatrix();
                    String text2 = "x" + this.countItem(item);
                    float f15 = 5.0F * f3;
                    float width = Fonts.sf_regular.getWidth(text2, f15);
                    Fonts.sf_regular
                        .draw(text2, f8 + f4 - width - 3.0F * f3, f9 + f5 - 8.0F * f3, f15, ThemeProvider.getTextColor());
                    float f16 = f9 + f5 + f7;
                    RenderUtil.Shapes.rect(f8, f16, f4, f6, -870835936, 2.0F * f3);
                    boolean coolingDown = mc.player.getItemCooldownManager().isCoolingDown(item.getDefaultStack());
                    if (coolingDown) {
                        long[] cooldownDuration = this.cooldownDurations.get(item);
                        if (cooldownDuration != null && cooldownDuration[1] > 0L) {
                            float cooldownProgress = mc.player.getItemCooldownManager().getCooldownProgress(item.getDefaultStack(), 0.0F);
                            float f17 = (float)cooldownDuration[1] / 20.0F;
                            float f18 = cooldownProgress * f17;
                        }
                    }

                    String keyName = KeyName.keyName(i3);
                    float f19 = 5.0F * f3;
                    float height = Fonts.sf_regular.getHeight(f19);
                    float f20 = this.getKeyLabelWidth(i3) * f3;
                    float f21 = height + 6.0F * f3;
                    float f22 = f8 - f20 / 2.0F + f4 / 2.0F;
                    float f23 = f9 - f21 / 2.0F - 9.0F * f3;
                    RenderUtil.Shapes.glow(
                        f22, f23, f20, f21 - 0.5F * f3, ColorUtil.getColor(0, 0.1F), 4.0F * f3, 7.0F * f3, 1.0F
                    );
                    RenderUtil.Blur.blur(f22, f23, f20, f21, 1.0F, 4.0F * f3, ColorUtil.replAlpha(ColorUtil.background(), 0.6F));
                    Fonts.sf_regular
                        .drawCentered(keyName, f8 + f4 / 2.0F, f9 - height / 2.0F - 9.0F * f3, f19, ThemeProvider.getTextColor());
                }
            }
        }
    }

    private int countItem(Item item) {
        if (mc.player == null) {
            return 0;
        } else {
            int i = 0;

            for (int j = 0; j < 36; j++) {
                ItemStack stack = mc.player.getInventory().getStack(j);
                if (stack.getItem() == item) {
                    i += stack.getCount();
                }
            }

            return i;
        }
    }

    private void tickChorus() {
        if (mc.player != null && mc.interactionManager != null && mc.currentScreen == null) {
            int chorusKey = this.chorusKey.get();
            if (chorusKey == -1) {
                if (this.chorusStage != 0) {
                    this.finishChorus();
                }

                this.chorusKeyWasDown = false;
            } else {
                boolean chorusKeyWasDown = isKeyDown(chorusKey);
                if (!this.chorusKeyWasDown && chorusKeyWasDown && this.itemStage == 0 && this.chorusStage == 0) {
                    int chorusSlot = -1;

                    for (int j = 0; j < 36; j++) {
                        if (mc.player.getInventory().getStack(j).getItem() == Items.CHORUS_FRUIT) {
                            chorusSlot = j;
                            break;
                        }
                    }

                    if (chorusSlot == -1) {
                        mc.player.sendMessage(Text.literal("Chorus not found!").formatted(Formatting.RED), true);
                    } else {
                        this.chorusSlot = chorusSlot;
                        this.selectedSlot3 = mc.player.getInventory().getSelectedSlot();
                        this.chorusStage = 1;
                        this.chorusTimer.reset();
                    }
                }

                this.chorusKeyWasDown = chorusKeyWasDown;
                if (this.chorusStage == 2 && !chorusKeyWasDown) {
                    this.chorusStage = 3;
                    this.chorusTimer.reset();
                }

                switch (this.chorusStage) {
                    case 1:
                        if (this.chorusSlot >= 9) {
                            this.setMovementKeys(false);
                        }

                        if (this.chorusTimer.hasTimePassed(50L)) {
                            if (this.chorusSlot < 9) {
                                mc.player.getInventory().setSelectedSlot(this.chorusSlot);
                                mc.interactionManager.syncSelectedSlot();
                            } else {
                                this.setMovementKeys(true);
                                mc.interactionManager
                                    .clickSlot(
                                        mc.player.playerScreenHandler.syncId,
                                        this.chorusSlot,
                                        this.selectedSlot3,
                                        SlotActionType.SWAP,
                                        mc.player
                                    );
                            }

                            this.chorusStage = 2;
                        }
                        break;
                    case 2:
                        mc.options.useKey.setPressed(true);
                        break;
                    case 3:
                        mc.options.useKey.setPressed(false);
                        if (this.chorusSlot >= 9) {
                            this.setMovementKeys(false);
                        }

                        if (this.chorusTimer.hasTimePassed(50L)) {
                            if (this.chorusSlot < 9) {
                                mc.player.getInventory().setSelectedSlot(this.selectedSlot3);
                                mc.interactionManager.syncSelectedSlot();
                            } else {
                                mc.interactionManager
                                    .clickSlot(
                                        mc.player.playerScreenHandler.syncId,
                                        this.chorusSlot,
                                        this.selectedSlot3,
                                        SlotActionType.SWAP,
                                        mc.player
                                    );
                                mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
                                mc.player.closeHandledScreen();
                                this.setMovementKeys(true);
                            }

                            this.chorusSlot = -1;
                            this.chorusStage = 0;
                        }
                }
            }
        }
    }

    private void finishChorus() {
        if (mc.player != null && this.chorusSlot != -1) {
            if (this.chorusSlot < 9) {
                mc.player.getInventory().setSelectedSlot(this.selectedSlot3);
                mc.interactionManager.syncSelectedSlot();
            } else {
                mc.interactionManager
                    .clickSlot(mc.player.playerScreenHandler.syncId, this.chorusSlot, this.selectedSlot3, SlotActionType.SWAP, mc.player);
                mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
                mc.player.closeHandledScreen();
            }

            this.setMovementKeys(true);
        }

        this.chorusSlot = -1;
        this.chorusStage = 0;
    }

    @EventHandler
    public void onUpdate2(EventUpdate event) {
        if (mc.player != null && mc.interactionManager != null) {
            this.tickChorus();
            this.tickExpThrow();
            if (this.itemStage != 0) {
                this.setMovementKeys(false);
                AttackAura.stoptick = 3;
                if (this.itemTimer.hasTimePassed(50L)) {
                    this.itemTimer.reset();
                    switch (this.itemStage) {
                        case 1:
                            RotationComponent.update(
                                new Rotation(mc.gameRenderer.getCamera().getYaw(), mc.gameRenderer.getCamera().getPitch()),
                                MathUtil.randomLerp(400.0F, 900.0F),
                                MathUtil.randomLerp(400.0F, 900.0F),
                                (int)MathUtil.randomLerp(4.0F, 7.0F),
                                100
                            );
                            if (this.itemSlot < 9) {
                                mc.player.getInventory().setSelectedSlot(this.itemSlot);
                                mc.interactionManager.syncSelectedSlot();
                            } else {
                                mc.interactionManager
                                    .clickSlot(
                                        mc.player.playerScreenHandler.syncId,
                                        this.itemSlot,
                                        this.selectedSlot2,
                                        SlotActionType.SWAP,
                                        mc.player
                                    );
                            }

                            this.itemStage = 2;
                            break;
                        case 2:
                            InvUtil.interactItem(Hand.MAIN_HAND);
                            this.itemStage = 3;
                            break;
                        case 3:
                            if (this.itemSlot < 9) {
                                mc.player.getInventory().setSelectedSlot(this.selectedSlot2);
                                mc.interactionManager.syncSelectedSlot();
                            } else {
                                mc.interactionManager
                                    .clickSlot(
                                        mc.player.playerScreenHandler.syncId,
                                        this.itemSlot,
                                        this.selectedSlot2,
                                        SlotActionType.SWAP,
                                        mc.player
                                    );
                            }

                            this.itemStage = 4;
                            break;
                        case 4:
                            if (this.itemSlot >= 9) {
                                mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
                                mc.player.closeHandledScreen();
                            }

                            this.setMovementKeys(true);
                            this.itemStage = 0;
                            this.item = null;
                            this.itemName = null;
                    }
                }
            }
        }
    }
}
