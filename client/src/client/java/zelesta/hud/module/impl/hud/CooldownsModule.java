package zelesta.hud.module.impl.hud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;

@Environment(EnvType.CLIENT)
public final class CooldownsModule extends HudElement {
    private static final float MIN_WIDTH = 90.0F;
    private static final Map<Item, Float> KNOWN_COOLDOWN_SECONDS = Map.ofEntries(
        Map.entry(Items.SHIELD, 5.0F),
        Map.entry(Items.CHORUS_FRUIT, 1.0F),
        Map.entry(Items.ENDER_PEARL, 1.0F),
        Map.entry(Items.WIND_CHARGE, 0.5F),
        Map.entry(Items.GOAT_HORN, 7.0F),
        Map.entry(Items.GOLDEN_APPLE, 2.5F),
        Map.entry(Items.ENCHANTED_GOLDEN_APPLE, 2.5F),
        Map.entry(Items.MACE, 2.5F),
        Map.entry(Items.TRIDENT, 1.0F),
        Map.entry(Items.TOTEM_OF_UNDYING, 2.5F),
        Map.entry(Items.FIREWORK_ROCKET, 1.0F),
        Map.entry(Items.CROSSBOW, 1.0F),
        Map.entry(Items.BOW, 1.0F),
        Map.entry(Items.SNOWBALL, 0.5F),
        Map.entry(Items.EGG, 0.5F),
        Map.entry(Items.EXPERIENCE_BOTTLE, 0.5F),
        Map.entry(Items.ENDER_EYE, 1.0F),
        Map.entry(Items.SPLASH_POTION, 1.0F)
    );
    private final PieceLayout pieceLayout;
    private final Map<Item, Integer> maxCooldownTicks = new HashMap<>();
    private static final Map<Item, String> SHORT_NAMES = Map.ofEntries(
        Map.entry(Items.ENDER_PEARL, "Pearl"),
        Map.entry(Items.GOLDEN_APPLE, "Gapple"),
        Map.entry(Items.ENCHANTED_GOLDEN_APPLE, "God Apple"),
        Map.entry(Items.CHORUS_FRUIT, "Chorus"),
        Map.entry(Items.WIND_CHARGE, "Wind"),
        Map.entry(Items.GOAT_HORN, "Horn"),
        Map.entry(Items.TOTEM_OF_UNDYING, "Totem"),
        Map.entry(Items.FIREWORK_ROCKET, "Rocket"),
        Map.entry(Items.EXPERIENCE_BOTTLE, "XP"),
        Map.entry(Items.ENDER_EYE, "Eye"),
        Map.entry(Items.SPLASH_POTION, "Potion")
    );
    private List<Entry> cachedEntries = List.of();
    private long lastScanMillis = 0L;
    private final Map<String, Float> displayedProgress = new HashMap<>();
    private long lastFrameNanos = System.nanoTime();

    public CooldownsModule() {
        super("cooldowns", false, Anchor.TOP_RIGHT, -8.0F, 174.0F);
        this.pieceLayout = this.pieces()
            .header(PieceLayout.HeaderSide.TOP)
            .icon(PieceLayout.Side.LEFT)
            .swap()
            .merge(PieceLayout.Separator.NONE)
            .mergeRow()
            .mergeHeader()
            .readout(PieceLayout.Readout.RING)
            .reorderRows()
            .build();
    }

    @Override
    public int icon() {
        return 58006;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    private static Entry createEntry(Item item, ItemStack icon, float remainingSeconds, float progress) {
        String string = item.getName().getString();
        return new Entry(item, icon, ZelestaHud.clipRowName(string), SHORT_NAMES.getOrDefault(item, string), remainingSeconds, progress);
    }

    private static ItemStack matchingStack(ClientPlayerEntity player, ItemCooldownManager itemCooldownManager, Item item, Object object) {
        ItemStack offHandStack = player.getOffHandStack();
        if (!offHandStack.isOf(item) || object instanceof Identifier identifier && !identifier.equals(itemCooldownManager.getGroup(offHandStack))) {
            for (int i = 0; i < player.getInventory().size(); i++) {
                ItemStack stack = player.getInventory().getStack(i);
                if (stack.isOf(item) && (!(object instanceof Identifier identifier2) || identifier2.equals(itemCooldownManager.getGroup(stack)))) {
                    return stack;
                }
            }

            return new ItemStack(item);
        } else {
            return offHandStack;
        }
    }

    private List<Entry> getCooldowns(HudContext hudContext) {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - this.lastScanMillis < 100L) {
            return this.cachedEntries;
        } else {
            this.lastScanMillis = currentTimeMillis;
            MinecraftClient client = MinecraftClient.getInstance();
            List<Entry> entries = new ArrayList<>();
            if (client.player != null) {
                ItemCooldownManager itemCooldownManager = client.player.getItemCooldownManager();
                if (itemCooldownManager != null && itemCooldownManager.entries != null) {
                    int tick = itemCooldownManager.tick;

                    for (Map.Entry<Identifier, ItemCooldownManager.Entry> entry : itemCooldownManager.entries.entrySet()) {
                        Object object = entry.getKey();
                        Item item = null;
                        if (object instanceof Item item2) {
                            item = item2;
                        } else if (object instanceof Identifier identifier) {
                            item = Registries.ITEM.get(identifier);
                        }

                        if ((item == null || item == Items.AIR) && object instanceof Identifier identifier2) {
                            String text = identifier2.getPath().toLowerCase(Locale.ROOT);
                            if (text.contains("shield")) {
                                item = Items.SHIELD;
                            } else if (text.contains("chorus")) {
                                item = Items.CHORUS_FRUIT;
                            } else if (text.contains("pearl")) {
                                item = Items.ENDER_PEARL;
                            } else if (text.contains("wind")) {
                                item = Items.WIND_CHARGE;
                            } else if (text.contains("horn")) {
                                item = Items.GOAT_HORN;
                            } else if (text.contains("apple") || text.contains("koks") || text.contains("gapple")) {
                                item = Items.GOLDEN_APPLE;
                            } else if (text.contains("totem")) {
                                item = Items.TOTEM_OF_UNDYING;
                            } else if (text.contains("mace")) {
                                item = Items.MACE;
                            } else if (text.contains("trident")) {
                                item = Items.TRIDENT;
                            } else if (text.contains("firework") || text.contains("rocket")) {
                                item = Items.FIREWORK_ROCKET;
                            } else if (text.contains("snowball")) {
                                item = Items.SNOWBALL;
                            } else if (text.contains("egg")) {
                                item = Items.EGG;
                            } else if (text.contains("experience") || text.contains("xp")) {
                                item = Items.EXPERIENCE_BOTTLE;
                            } else if (text.contains("ender_eye")) {
                                item = Items.ENDER_EYE;
                            } else if (text.contains("potion")) {
                                item = Items.SPLASH_POTION;
                            } else if (text.contains("crossbow")) {
                                item = Items.CROSSBOW;
                            } else if (text.contains("bow")) {
                                item = Items.BOW;
                            }
                        }

                        if (item != null && item != Items.AIR && entry.getValue() instanceof ItemCooldownManager.Entry entry2) {
                            int i = entry2.endTick - tick;
                            if (i > 0) {
                                int i2 = this.maxCooldownTicks.getOrDefault(item, 0);
                                if (i > i2) {
                                    i2 = i;
                                    this.maxCooldownTicks.put(item, i);
                                }

                                float progress = i2 > 0 ? Math.clamp((float)i / i2, 0.0F, 1.0F) : 0.0F;
                                float remainingSeconds = i / 20.0F;
                                entries.add(createEntry(item, matchingStack(client.player, itemCooldownManager, item, object), remainingSeconds, progress));
                            }
                        }
                    }
                }

                for (Map.Entry<Item, Float> entry3 : KNOWN_COOLDOWN_SECONDS.entrySet()) {
                    Item item3 = entry3.getKey();
                    boolean flag = false;

                    for (Entry entry4 : entries) {
                        if (entry4.item() == item3) {
                            flag = true;
                            break;
                        }
                    }

                    if (!flag) {
                        ItemStack stack = new ItemStack(item3);
                        if (itemCooldownManager.isCoolingDown(stack)) {
                            float cooldownProgress = itemCooldownManager.getCooldownProgress(stack, 0.0F);
                            if (cooldownProgress > 0.001F) {
                                float remainingSeconds2 = cooldownProgress * entry3.getValue();
                                entries.add(
                                    createEntry(item3, matchingStack(client.player, itemCooldownManager, item3, itemCooldownManager.getGroup(stack)), remainingSeconds2, cooldownProgress)
                                );
                            }
                        }
                    }
                }

                this.maxCooldownTicks.keySet().removeIf(item4 -> {
                    for (Entry entry5 : entries) {
                        if (entry5.item() == item4) {
                            return false;
                        }
                    }

                    return true;
                });
            }

            if (entries.isEmpty() && hudContext != null && hudContext.preview) {
                entries.add(createEntry(Items.SHIELD, new ItemStack(Items.SHIELD), 3.5F, 0.7F));
                entries.add(createEntry(Items.ENDER_PEARL, new ItemStack(Items.ENDER_PEARL), 11.2F, 0.75F));
            }

            this.cachedEntries = entries;
            return entries;
        }
    }

    private List<List<ZelestaHud.Cell>> buildRows(List<Entry> entries) {
        long nanoTime = System.nanoTime();
        float f = Math.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.001F, 0.1F);
        this.lastFrameNanos = nanoTime;
        long currentTimeMillis = System.currentTimeMillis();
        List<List<ZelestaHud.Cell>> helper5s = new ArrayList<>();
        int chipFill = ZelestaHud.chipFill();

        for (Entry entry : this.sortByRowOrder(entries)) {
            float progress = entry.progress();
            float progress2 = this.displayedProgress.getOrDefault(entry.rowId(), progress);
            progress2 += (progress - progress2) * Math.min(1.0F, f * 10.0F);
            this.displayedProgress.put(entry.rowId(), progress2);
            ZelestaHud.Cell helper = new ZelestaHud.Cell();
            helper.fill = chipFill;
            helper.text = entry.name();
            helper.secondaryText = " " + String.format(Locale.ROOT, "%.1fs", entry.remainingSeconds());
            helper.fontSize = 15.0F;
            helper.secondarySize = 12.0F;
            helper.fit = true;
            if (this.pieceLayout.joinedLeft(1, 3)) {
                helper.padL = 1.0F;
            }

            if (this.pieceLayout.joinedRight(1, 3)) {
                helper.padR = 1.0F;
            }

            ZelestaHud.Cell helper52 = new ZelestaHud.Cell();
            helper52.fill = chipFill;
            helper52.align = 2;
            helper52.pinRight = true;
            switch (this.pieceLayout.readout(PieceLayout.Readout.RING)) {
                case TIMER:
                    helper52.text = String.format(Locale.ROOT, "%.1fs", entry.remainingSeconds());
                    helper52.fontSize = 11.0F;
                    helper52.pad = 5.0F;
                    helper52.color = ZelestaHud.A();
                    helper52.minW = 20.0F;
                    helper.secondaryText = null;
                    break;
                case BAR:
                    helper52.width = 40.0F;
                    helper52.pad = 4.0F;
                    helper52.progress = progress2;
                    helper52.progressColor = ZelestaHud.A();
                    break;
                default:
                    helper52.width = 20.0F;
                    helper52.pad = 0.0F;
                    helper52.icon = ZelestaHud.Icon.ring(progress2, ZelestaHud.A());
                    helper52.iconWidth = 12.0F;
            }

            ZelestaHud.Cell iconCell = ZelestaHud.iconCell(ZelestaHud.Icon.item(entry.icon()));
            if (entry.icon().isOf(Items.ENDER_PEARL)) {
                float f2 = iconCell.iconWidth / 32.0F;
                iconCell.icon.xOff = -f2;
                iconCell.icon.yOff = -f2;
            }

            helper5s.add(List.of(iconCell, helper, helper52));
        }

        return helper5s;
    }

    private List<Entry> sortByRowOrder(List<Entry> entries) {
        List<String> texts = new ArrayList<>(entries.size());

        for (Entry entry : entries) {
            texts.add(entry.rowId());
        }

        List<Entry> entries2 = new ArrayList<>(entries.size());

        for (String text : this.pieceLayout.rowOrder(texts)) {
            for (Entry entry2 : entries) {
                if (entry2.rowId().equals(text)) {
                    entries2.add(entry2);
                    break;
                }
            }
        }

        return entries2;
    }

    private List<String> orderedRowIds(List<Entry> entries) {
        List<String> texts = new ArrayList<>(entries.size());

        for (Entry entry : this.sortByRowOrder(entries)) {
            texts.add(entry.rowId());
        }

        return texts;
    }

    @Override
    protected boolean hasEnoughInfo(HudContext hudContext) {
        return hudContext != null && hudContext.preview || !this.getCooldowns(hudContext).isEmpty();
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        List<Entry> cooldowns = this.getCooldowns(hudContext);
        return !cooldowns.isEmpty() || hudContext != null && hudContext.preview
            ? ZelestaHud.panel(
                null, hudContext, 0.0F, 0.0F, "Cooldowns", 58006, this.buildRows(cooldowns), this.orderedRowIds(cooldowns), 90.0F, this.pieceLayout
            )
            : new PieceSize(0.0F, 0.0F);
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        List<Entry> cooldowns = this.getCooldowns(hudContext);
        if (!cooldowns.isEmpty() || hudContext != null && hudContext.preview) {
            ZelestaHud.panel(
                hudContext.penalizedPathLength,
                hudContext,
                0.0F,
                0.0F,
                "Cooldowns",
                58006,
                this.buildRows(cooldowns),
                this.orderedRowIds(cooldowns),
                90.0F,
                this.pieceLayout
            );
        }
    }

    @Environment(EnvType.CLIENT)
    private record Entry(Item item, ItemStack icon, String name, String rowId, float remainingSeconds, float progress) {
    }
}
