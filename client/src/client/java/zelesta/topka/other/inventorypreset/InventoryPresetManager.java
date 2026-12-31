package zelesta.topka.other.inventorypreset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Random;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import zelesta.engine.Client;
import zelesta.topka.other.config.ZelestaPaths;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public final class InventoryPresetManager {
    private static final Path PRESETS_DIR = ZelestaPaths.ROOT.resolve("inventory-presets");
    private static final Path CURRENT_FILE = PRESETS_DIR.resolve("current.txt");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = new EquipmentSlot[]{
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final Pattern LEADING_TAG_PATTERN = Pattern.compile("^\\s*[\\[({<【〖].*?[\\])}>】〗]\\s*");
    private static final Pattern EDGE_SYMBOLS_PATTERN = Pattern.compile("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$");
    private final MinecraftClient minecraftClient = MinecraftClient.getInstance();
    private final Map<String, InventoryPreset> presetsByKey = new LinkedHashMap<>();
    private final ArrayDeque<ClickStep> clickQueue = new ArrayDeque<>();
    private final Random random = new Random();
    private String activeName;
    private boolean arranging;
    private int arrangeSyncId = -1;
    private int cursorOriginSlot = -1;
    private int missingScroll;
    private int stalledTicks;
    private long nextClickTime;

    public void init() {
        this.loadAll();
        Client.eventHandler().subscribe(this);
    }

    public List<InventoryPreset> presets() {
        return this.presetsByKey.values().stream().sorted(Comparator.comparingLong(InventoryPreset::createdAt).reversed()).toList();
    }

    public Optional<InventoryPreset> activePreset() {
        return Optional.ofNullable(this.activeName == null ? null : this.presetsByKey.get(toKey(this.activeName)));
    }

    public String activeName() {
        return this.activeName;
    }

    public boolean isArranging() {
        return this.arranging;
    }

    public int missingScroll(int i, int i2) {
        this.missingScroll = Math.max(0, Math.min(this.missingScroll, Math.max(0, i - i2)));
        return this.missingScroll;
    }

    public void scrollMissing(int i, int i2, int i3) {
        this.missingScroll = Math.max(0, Math.min(Math.max(0, i2 - i3), this.missingScroll + i));
    }

    public InventoryPreset saveCurrent(String text) {
        if (this.minecraftClient.player == null) {
            return null;
        } else {
            String string = sanitizeName(text);
            if (string.isBlank()) {
                return null;
            } else {
                List<InventoryPreset.Entry> entries = new ArrayList<>(41);

                for (int i = 0; i < 36; i++) {
                    entries.add(InventoryPreset.Entry.fromStack(this.minecraftClient.player.getInventory().getStack(i)));
                }

                for (EquipmentSlot slot : EQUIPMENT_SLOTS) {
                    entries.add(InventoryPreset.Entry.fromStack(this.minecraftClient.player.getEquippedStack(slot)));
                }

                entries.add(InventoryPreset.Entry.fromStack(this.minecraftClient.player.getOffHandStack()));
                InventoryPreset inventoryPreset = new InventoryPreset(string, System.currentTimeMillis(), entries);
                this.presetsByKey.put(toKey(string), inventoryPreset);
                this.savePreset(inventoryPreset);
                return inventoryPreset;
            }
        }
    }

    public void activate(InventoryPreset inventoryPreset) {
        if (inventoryPreset != null) {
            this.cancelArrange(false);
            this.activeName = inventoryPreset.name();
            this.missingScroll = 0;
            this.saveActiveName();
        }
    }

    public void deactivate() {
        this.cancelArrange(false);
        this.activeName = null;
        this.missingScroll = 0;
        this.saveActiveName();
    }

    public void delete(InventoryPreset inventoryPreset) {
        if (inventoryPreset != null) {
            this.presetsByKey.remove(toKey(inventoryPreset.name()));
            if (this.activeName != null && this.activeName.equalsIgnoreCase(inventoryPreset.name())) {
                this.deactivate();
            }

            try {
                Files.deleteIfExists(this.presetFile(inventoryPreset.name()));
            } catch (IOException exception) {
                exception.printStackTrace();
            }
        }
    }

    public ItemStack currentStack(int i) {
        if (this.minecraftClient.player == null) {
            return ItemStack.EMPTY;
        } else if (i >= 0 && i < 36) {
            return this.minecraftClient.player.getInventory().getStack(i);
        } else if (i >= 36 && i < 40) {
            return this.minecraftClient.player.getEquippedStack(EQUIPMENT_SLOTS[i - 36]);
        } else {
            return i == 40 ? this.minecraftClient.player.getOffHandStack() : ItemStack.EMPTY;
        }
    }

    public SlotState stateFor(int i) {
        InventoryPreset inventoryPreset = this.activePreset().orElse(null);
        if (inventoryPreset == null) {
            return SlotState.NONE;
        } else {
            InventoryPreset.Entry slot = inventoryPreset.slot(i);
            if (slot.isEmpty()) {
                return SlotState.CORRECT;
            } else if (slot.matches(this.currentStack(i))) {
                return SlotState.CORRECT;
            } else {
                return this.missingCounts(inventoryPreset).containsKey(slot.matchKey())
                    ? SlotState.MISSING
                    : SlotState.WRONG_SLOT;
            }
        }
    }

    public Map<String, MissingItem> missingItems() {
        InventoryPreset inventoryPreset = this.activePreset().orElse(null);
        if (inventoryPreset == null) {
            return Map.of();
        } else {
            Map<String, Integer> missingCounts = this.missingCounts(inventoryPreset);
            Map<String, MissingItem> map3 = new LinkedHashMap<>();

            for (Entry<String, Integer> entry : missingCounts.entrySet()) {
                InventoryPreset.Entry entry2 = inventoryPreset.slots()
                    .stream()
                    .filter(entry3 -> entry3.matchKey().equals(entry.getKey()))
                    .findFirst()
                    .orElse(InventoryPreset.Entry.EMPTY);
                map3.put(entry.getKey(), new MissingItem(entry2, entry.getValue()));
            }

            return map3;
        }
    }

    public boolean isComplete() {
        InventoryPreset inventoryPreset = this.activePreset().orElse(null);
        if (inventoryPreset != null && this.minecraftClient.player != null) {
            for (int i = 0; i < 41; i++) {
                InventoryPreset.Entry slot = inventoryPreset.slot(i);
                if (!slot.isEmpty() && !slot.matches(this.currentStack(i))) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    public boolean startArrange() {
        if (this.activePreset().isEmpty()
            || this.minecraftClient.player == null
            || !(this.minecraftClient.currentScreen instanceof InventoryScreen)) {
            return false;
        } else if (!this.minecraftClient.player.currentScreenHandler.getCursorStack().isEmpty()) {
            ChatUtil.addChatMessage("First place the item from the cursor into a slot");
            return false;
        } else {
            this.clickQueue.clear();
            this.arranging = true;
            this.arrangeSyncId = this.minecraftClient.player.currentScreenHandler.syncId;
            this.cursorOriginSlot = -1;
            this.stalledTicks = 0;
            this.nextClickTime = 0L;
            return true;
        }
    }

    public void cancelArrange(boolean flag) {
        if (this.arranging && flag) {
            ChatUtil.addChatMessage("Preset applying stopped");
        }

        this.returnCursorStack();
        this.arranging = false;
        this.clickQueue.clear();
        this.arrangeSyncId = -1;
        this.cursorOriginSlot = -1;
        this.stalledTicks = 0;
        this.nextClickTime = 0L;
    }

    public void searchAuction(MissingItem data) {
        if (this.minecraftClient.player != null && data != null) {
            String searchName = cleanSearchName(data.entry().displayName());
            if (searchName.isBlank()) {
                ItemStack stack = data.entry().toStack();
                searchName = stack.isEmpty() ? data.entry().itemId() : stack.getName().getString();
            }

            searchName = cleanSearchName(searchName);
            if (!searchName.isBlank()) {
                this.minecraftClient.player.networkHandler.sendChatCommand("ah search " + searchName);
            }
        }
    }

    public static String cleanSearchName(String string) {
        if (string == null) {
            return "";
        } else {
            String text = Formatting.strip(string);
            if (text == null) {
                return "";
            } else {
                text = LEADING_TAG_PATTERN.matcher(text).replaceFirst("");
                text = text.replaceAll("\\s+", " ").trim();
                String[] strings = text.split(" ");
                if (strings.length >= 3 && strings[0].equalsIgnoreCase(strings[strings.length - 1])) {
                    text = String.join(" ", Arrays.copyOfRange(strings, 1, strings.length - 1));
                }

                text = EDGE_SYMBOLS_PATTERN.matcher(text.trim()).replaceAll("").trim();
                return text.replaceAll("\\s+", " ");
            }
        }
    }

    public static int logicalToScreenSlot(int i) {
        if (i >= 0 && i < 9) {
            return 36 + i;
        } else if (i >= 9 && i < 36) {
            return i;
        } else if (i >= 36 && i < 40) {
            return 5 + (i - 36);
        } else {
            return i == 40 ? 45 : -1;
        }
    }

    public static int screenToLogicalSlot(int i) {
        if (i >= 36 && i <= 44) {
            return i - 36;
        } else if (i >= 9 && i <= 35) {
            return i;
        } else if (i >= 5 && i <= 8) {
            return 36 + (i - 5);
        } else {
            return i == 45 ? 40 : -1;
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (this.activePreset().isPresent()
            && !this.arranging
            && this.minecraftClient.player != null
            && this.minecraftClient.player.currentScreenHandler.getCursorStack().isEmpty()
            && this.isComplete()) {
            this.activeName = null;
            this.saveActiveName();
        }

        if (this.arranging) {
            if (this.minecraftClient.player != null
                && this.minecraftClient.interactionManager != null
                && this.minecraftClient.currentScreen instanceof InventoryScreen
                && this.minecraftClient.player.currentScreenHandler.syncId == this.arrangeSyncId) {
                if (System.currentTimeMillis() >= this.nextClickTime) {
                    if (this.clickQueue.isEmpty() && !this.minecraftClient.player.currentScreenHandler.getCursorStack().isEmpty()) {
                        if (!this.queueCursorReturn()) {
                            this.nextClickTime = System.currentTimeMillis() + 150L;
                        }
                    } else if (!this.clickQueue.isEmpty() || this.planNextMove()) {
                        ClickStep data = this.clickQueue.peekFirst();
                        if (data != null) {
                            if (data.slot() >= 0 && data.slot() < this.minecraftClient.player.currentScreenHandler.slots.size()) {
                                if (!data.matches(
                                    this.minecraftClient.player.currentScreenHandler.getCursorStack(),
                                    this.minecraftClient.player.currentScreenHandler.getSlot(data.slot()).getStack(),
                                    data.actionType() == SlotActionType.SWAP
                                        ? this.minecraftClient
                                            .player
                                            .currentScreenHandler
                                            .getSlot(logicalToScreenSlot(data.button()))
                                            .getStack()
                                        : ItemStack.EMPTY
                                )) {
                                    this.clickQueue.clear();
                                    if (!this.minecraftClient.player.currentScreenHandler.getCursorStack().isEmpty()) {
                                        this.queueCursorReturn();
                                    }

                                    this.nextClickTime = System.currentTimeMillis() + 150L;
                                } else {
                                    this.clickQueue.pollFirst();
                                    this.minecraftClient
                                        .interactionManager
                                        .clickSlot(
                                            this.minecraftClient.player.currentScreenHandler.syncId,
                                            data.slot(),
                                            data.button(),
                                            data.actionType(),
                                            this.minecraftClient.player
                                        );
                                    this.stalledTicks = 0;
                                    long l = data.actionType() != SlotActionType.SWAP && data.button() != 1 ? 65L : 35L;
                                    this.nextClickTime = System.currentTimeMillis() + l + this.random.nextInt(31);
                                    if (this.clickQueue.isEmpty()
                                        && this.minecraftClient.player.currentScreenHandler.getCursorStack().isEmpty()) {
                                        this.cursorOriginSlot = -1;
                                    }
                                }
                            } else {
                                this.clickQueue.clear();
                                this.nextClickTime = System.currentTimeMillis() + 150L;
                            }
                        }
                    } else if (this.isComplete()) {
                        this.arranging = false;
                        ChatUtil.addChatMessage("Preset fully applied");
                        this.deactivate();
                    } else {
                        if (++this.stalledTicks >= 20) {
                            this.arranging = false;
                            ChatUtil.addChatMessage("No safe movement: check item counts and a free slot");
                        } else {
                            this.nextClickTime = System.currentTimeMillis() + 100L;
                        }
                    }
                }
            } else {
                this.cancelArrange(true);
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.cancelArrange(false);
    }

    private boolean planNextMove() {
        InventoryPreset inventoryPreset = this.activePreset().orElse(null);
        if (inventoryPreset == null) {
            return false;
        } else {
            for (int i = 36; i < 40; i++) {
                if (this.planSlot(inventoryPreset, i)) {
                    return true;
                }
            }

            if (this.planSlot(inventoryPreset, 40)) {
                return true;
            } else {
                for (int j = 0; j < 9; j++) {
                    if (this.planSlot(inventoryPreset, j)) {
                        return true;
                    }
                }

                for (int k = 9; k < 36; k++) {
                    if (this.planSlot(inventoryPreset, k)) {
                        return true;
                    }
                }

                return false;
            }
        }
    }

    private boolean planSlot(InventoryPreset inventoryPreset, int i) {
        InventoryPreset.Entry slot = inventoryPreset.slot(i);
        ItemStack currentStack = this.currentStack(i);
        return !slot.isEmpty() && !slot.matches(currentStack) && this.planTransfer(inventoryPreset, slot, i, currentStack);
    }

    private boolean planTransfer(InventoryPreset inventoryPreset, InventoryPreset.Entry entry, int i, ItemStack otherStack) {
        int slot = logicalToScreenSlot(i);
        if (slot < 0) {
            return false;
        } else if (entry.sameItem(otherStack)) {
            int sourceSlot = this.findSourceSlot(inventoryPreset, entry, i, false);
            if (sourceSlot < 0) {
                return false;
            } else {
                ItemStack currentStack = this.currentStack(sourceSlot);
                int cursorOriginSlot = logicalToScreenSlot(sourceSlot);
                if (cursorOriginSlot < 0) {
                    return false;
                } else if (!ItemStack.areItemsAndComponentsEqual(currentStack, otherStack)) {
                    return this.planSwap(sourceSlot, i, currentStack, otherStack);
                } else {
                    int i5 = entry.count() - otherStack.getCount();
                    if (currentStack.getCount() > i5) {
                        return this.planSplit(cursorOriginSlot, slot, currentStack, otherStack, i5);
                    } else {
                        this.cursorOriginSlot = cursorOriginSlot;
                        StackSnapshot data = StackSnapshot.of(currentStack);
                        StackSnapshot expectedSlot = StackSnapshot.of(otherStack);
                        this.queueLeftClick(cursorOriginSlot, StackSnapshot.STACK_SNAPSHOT, data);
                        this.queueLeftClick(slot, data, expectedSlot);
                        int count = Math.max(0, currentStack.getCount() + otherStack.getCount() - otherStack.getMaxCount());
                        if (count > 0) {
                            this.queueLeftClick(cursorOriginSlot, data.withCount(count), StackSnapshot.STACK_SNAPSHOT);
                        }

                        return true;
                    }
                }
            }
        } else {
            int button = this.findSourceSlot(inventoryPreset, entry, i, true);
            if (button < 0) {
                button = this.findSourceSlot(inventoryPreset, entry, i, false);
            }

            if (button < 0) {
                return false;
            } else {
                int logicalToScreenSlot3 = logicalToScreenSlot(button);
                if (logicalToScreenSlot3 < 0) {
                    return false;
                } else {
                    ItemStack stack = this.currentStack(button);
                    return otherStack.isEmpty() && stack.getCount() > entry.count()
                        ? this.planSplit(logicalToScreenSlot3, slot, stack, otherStack, entry.count())
                        : this.planSwap(button, i, stack, otherStack);
                }
            }
        }
    }

    private boolean planSwap(int button, int button2, ItemStack stack, ItemStack stack2) {
        int slot = logicalToScreenSlot(button);
        int logicalToScreenSlot2 = logicalToScreenSlot(button2);
        if (slot >= 0 && logicalToScreenSlot2 >= 0) {
            this.cursorOriginSlot = -1;
            StackSnapshot expectedSlot = StackSnapshot.of(stack);
            StackSnapshot expectedHotbar = StackSnapshot.of(stack2);
            if (button2 >= 0 && button2 < 9) {
                this.queueSwap(slot, button2, expectedSlot, expectedHotbar);
                return true;
            } else if (button >= 0 && button < 9) {
                this.queueSwap(logicalToScreenSlot2, button, expectedHotbar, expectedSlot);
                return true;
            } else {
                int emptyHotbarSlot = this.findEmptyHotbarSlot();
                if (emptyHotbarSlot < 0) {
                    return false;
                } else {
                    int logicalToScreenSlot3 = logicalToScreenSlot(emptyHotbarSlot);
                    StackSnapshot data = StackSnapshot.of(this.currentStack(emptyHotbarSlot));
                    this.queueSwap(slot, emptyHotbarSlot, expectedSlot, data);
                    this.queueSwap(logicalToScreenSlot2, emptyHotbarSlot, expectedHotbar, expectedSlot);
                    this.queueSwap(slot, emptyHotbarSlot, data, expectedHotbar);
                    return true;
                }
            }
        } else {
            return false;
        }
    }

    private int findEmptyHotbarSlot() {
        for (int i = 0; i < 9; i++) {
            if (this.currentStack(i).isEmpty()) {
                return i;
            }
        }

        return 0;
    }

    private boolean planSplit(int cursorOriginSlot, int slot, ItemStack stack, ItemStack otherStack, int i3) {
        if (i3 > 0 && !stack.isEmpty() && stack.getCount() > i3) {
            if (!otherStack.isEmpty() && !ItemStack.areItemsAndComponentsEqual(stack, otherStack)) {
                return false;
            } else if (otherStack.getCount() + i3 > stack.getMaxCount()) {
                return false;
            } else {
                this.cursorOriginSlot = cursorOriginSlot;
                StackSnapshot data = StackSnapshot.of(stack);
                this.queueLeftClick(cursorOriginSlot, StackSnapshot.STACK_SNAPSHOT, data);

                for (int j = 0; j < i3; j++) {
                    StackSnapshot expectedCursor = data.withCount(stack.getCount() - j);
                    int count = otherStack.getCount() + j;
                    StackSnapshot expectedSlot = count == 0 ? StackSnapshot.STACK_SNAPSHOT : data.withCount(count);
                    this.queuePickup(slot, 1, expectedCursor, expectedSlot);
                }

                int count2 = stack.getCount() - i3;
                if (count2 > 0) {
                    this.queueLeftClick(cursorOriginSlot, data.withCount(count2), StackSnapshot.STACK_SNAPSHOT);
                }

                return true;
            }
        } else {
            return false;
        }
    }

    private int findSourceSlot(InventoryPreset inventoryPreset, InventoryPreset.Entry entry, int i, boolean flag) {
        for (int j = 0; j < 41; j++) {
            if (j != i) {
                ItemStack currentStack = this.currentStack(j);
                if (entry.sameItem(currentStack) && (!flag || currentStack.getCount() >= entry.count())) {
                    InventoryPreset.Entry slot = inventoryPreset.slot(j);
                    if (slot.isEmpty() || !slot.matches(currentStack)) {
                        return j;
                    }
                }
            }
        }

        return -1;
    }

    private void queueLeftClick(int slot, StackSnapshot expectedCursor, StackSnapshot expectedSlot) {
        this.queuePickup(slot, 0, expectedCursor, expectedSlot);
    }

    private void queuePickup(int slot, int button, StackSnapshot expectedCursor, StackSnapshot expectedSlot) {
        this.clickQueue
            .add(new ClickStep(slot, button, SlotActionType.PICKUP, expectedCursor, expectedSlot, StackSnapshot.STACK_SNAPSHOT));
    }

    private void queueSwap(int slot, int button, StackSnapshot expectedSlot, StackSnapshot expectedHotbar) {
        this.clickQueue
            .add(new ClickStep(slot, button, SlotActionType.SWAP, StackSnapshot.STACK_SNAPSHOT, expectedSlot, expectedHotbar));
    }

    private void returnCursorStack() {
        if (this.minecraftClient.player != null
            && this.minecraftClient.interactionManager != null
            && this.minecraftClient.currentScreen instanceof InventoryScreen
            && !this.minecraftClient.player.currentScreenHandler.getCursorStack().isEmpty()) {
            int slotId = this.findReturnSlot(this.minecraftClient.player.currentScreenHandler.getCursorStack());
            if (slotId >= 0) {
                this.minecraftClient
                    .interactionManager
                    .clickSlot(
                        this.minecraftClient.player.currentScreenHandler.syncId,
                        slotId,
                        0,
                        SlotActionType.PICKUP,
                        this.minecraftClient.player
                    );
            }
        }
    }

    private boolean queueCursorReturn() {
        if (this.minecraftClient.player != null && !this.minecraftClient.player.currentScreenHandler.getCursorStack().isEmpty()) {
            ItemStack cursorStack = this.minecraftClient.player.currentScreenHandler.getCursorStack();
            int slot = this.findReturnSlot(cursorStack);
            if (slot < 0) {
                return false;
            } else {
                this.clickQueue
                    .add(
                        new ClickStep(
                            slot,
                            0,
                            SlotActionType.PICKUP,
                            StackSnapshot.of(cursorStack),
                            StackSnapshot.of(
                                this.minecraftClient.player.currentScreenHandler.getSlot(slot).getStack()
                            ),
                            StackSnapshot.STACK_SNAPSHOT
                        )
                    );
                this.cursorOriginSlot = -1;
                return true;
            }
        } else {
            return true;
        }
    }

    private int findReturnSlot(ItemStack stack) {
        if (this.cursorOriginSlot >= 0
            && this.cursorOriginSlot < this.minecraftClient.player.currentScreenHandler.slots.size()
            && this.canPlaceIn(this.cursorOriginSlot, stack)) {
            return this.cursorOriginSlot;
        } else {
            for (int i = 0; i < 36; i++) {
                int index = logicalToScreenSlot(i);
                if (this.canPlaceIn(index, stack)) {
                    return index;
                }
            }

            int logicalToScreenSlot2 = logicalToScreenSlot(40);
            return this.canPlaceIn(logicalToScreenSlot2, stack) ? logicalToScreenSlot2 : -1;
        }
    }

    private boolean canPlaceIn(int index, ItemStack stack) {
        if (index >= 0 && index < this.minecraftClient.player.currentScreenHandler.slots.size()) {
            Slot slot = this.minecraftClient.player.currentScreenHandler.getSlot(index);
            if (!slot.canInsert(stack)) {
                return false;
            } else {
                ItemStack stack2 = slot.getStack();
                return stack2.isEmpty()
                    || ItemStack.areItemsAndComponentsEqual(stack2, stack) && stack2.getCount() + stack.getCount() <= stack2.getMaxCount();
            }
        } else {
            return false;
        }
    }

    private Map<String, Integer> missingCounts(InventoryPreset inventoryPreset) {
        Map<String, Integer> map2 = new LinkedHashMap<>();
        Map<String, Integer> map3 = new HashMap<>();
        List<InventoryPreset.Entry> entries = new ArrayList<>();

        for (InventoryPreset.Entry slot : inventoryPreset.slots()) {
            if (!slot.isEmpty()) {
                map2.merge(slot.matchKey(), slot.count(), Integer::sum);
                if (entries.stream().noneMatch(entry2 -> entry2.matchKey().equals(slot.matchKey()))) {
                    entries.add(slot);
                }
            }
        }

        for (int i = 0; i < 41; i++) {
            ItemStack currentStack = this.currentStack(i);
            if (!currentStack.isEmpty()) {
                entries.stream()
                    .filter(entry3 -> entry3.sameItem(currentStack))
                    .findFirst()
                    .ifPresent(entry4 -> map3.merge(entry4.matchKey(), currentStack.getCount(), Integer::sum));
            }
        }

        if (this.minecraftClient.player != null) {
            ItemStack cursorStack = this.minecraftClient.player.currentScreenHandler.getCursorStack();
            if (!cursorStack.isEmpty()) {
                entries.stream()
                    .filter(entry5 -> entry5.sameItem(cursorStack))
                    .findFirst()
                    .ifPresent(entry6 -> map3.merge(entry6.matchKey(), cursorStack.getCount(), Integer::sum));
            }
        }

        Map<String, Integer> map4 = new LinkedHashMap<>();

        for (Entry<String, Integer> entry7 : map2.entrySet()) {
            int i2 = entry7.getValue() - map3.getOrDefault(entry7.getKey(), 0);
            if (i2 > 0) {
                map4.put(entry7.getKey(), i2);
            }
        }

        return map4;
    }

    private void loadAll() {
        this.presetsByKey.clear();

        try {
            Files.createDirectories(PRESETS_DIR);

            try (Stream<Path> stream = Files.list(PRESETS_DIR)) {
                stream.filter(path -> path.getFileName().toString().endsWith(".json")).forEach(this::loadPreset);
            }

            if (Files.exists(CURRENT_FILE)) {
                String text = Files.readString(CURRENT_FILE, StandardCharsets.UTF_8).trim();
                if (this.presetsByKey.containsKey(toKey(text))) {
                    this.activeName = this.presetsByKey.get(toKey(text)).name();
                }
            }
        } catch (IOException exception) {
            exception.printStackTrace();
        }
    }

    private void loadPreset(Path path) {
        try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(bufferedReader).getAsJsonObject();
            String name = json.has("name") ? json.get("name").getAsString() : path.getFileName().toString();
            long createdAt = json.has("createdAt") ? json.get("createdAt").getAsLong() : 0L;
            List<InventoryPreset.Entry> entries = new ArrayList<>();
            JsonArray jsonArray = json.getAsJsonArray("slots");
            if (jsonArray != null) {
                for (JsonElement jsonElement : jsonArray) {
                    JsonObject json2 = jsonElement.getAsJsonObject();
                    String id = json2.has("item") ? json2.get("item").getAsString() : "";
                    int count = json2.has("count") ? json2.get("count").getAsInt() : 0;
                    String displayName = json2.has("displayName") ? json2.get("displayName").getAsString() : "";
                    String potionSignature = json2.has("potionSignature") ? json2.get("potionSignature").getAsString() : "";
                    if (potionSignature.isBlank() && InventoryPreset.Entry.canHavePotionContents(id) && !displayName.isBlank()) {
                        potionSignature = "legacy-name:" + displayName;
                    }

                    String potionData = json2.has("potionData") ? json2.get("potionData").toString() : "";
                    Identifier tryParse = Identifier.tryParse(id);
                    entries.add(
                        tryParse != null && Registries.ITEM.containsId(tryParse)
                            ? new InventoryPreset.Entry(id, count, displayName, potionSignature, potionData)
                            : InventoryPreset.Entry.EMPTY
                    );
                }
            }

            InventoryPreset inventoryPreset = new InventoryPreset(name, createdAt, entries);
            this.presetsByKey.put(toKey(name), inventoryPreset);
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    private void savePreset(InventoryPreset inventoryPreset) {
        JsonObject json = new JsonObject();
        json.addProperty("name", inventoryPreset.name());
        json.addProperty("createdAt", inventoryPreset.createdAt());
        JsonArray jsonArray = new JsonArray();

        for (InventoryPreset.Entry slot : inventoryPreset.slots()) {
            JsonObject json2 = new JsonObject();
            json2.addProperty("item", slot.itemId());
            json2.addProperty("count", slot.count());
            if (!slot.displayName().isBlank()) {
                json2.addProperty("displayName", slot.displayName());
            }

            if (!slot.potionSignature().isBlank()) {
                json2.addProperty("potionSignature", slot.potionSignature());
            }

            if (!slot.potionData().isBlank()) {
                json2.add("potionData", JsonParser.parseString(slot.potionData()));
            }

            jsonArray.add(json2);
        }

        json.add("slots", jsonArray);

        try {
            Files.createDirectories(PRESETS_DIR);

            try (BufferedWriter bufferedWriter = Files.newBufferedWriter(
                    this.presetFile(inventoryPreset.name()), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING
                )) {
                GSON.toJson((JsonElement)json, bufferedWriter);
            }
        } catch (IOException exception) {
            exception.printStackTrace();
        }
    }

    private void saveActiveName() {
        try {
            Files.createDirectories(PRESETS_DIR);
            Files.writeString(
                CURRENT_FILE,
                this.activeName == null ? "" : this.activeName,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING
            );
        } catch (IOException exception) {
            exception.printStackTrace();
        }
    }

    private Path presetFile(String text) {
        return PRESETS_DIR.resolve(sanitizeName(text).toLowerCase(Locale.ROOT).replace(' ', '_') + ".json");
    }

    private static String sanitizeName(String text) {
        if (text == null) {
            return "";
        } else {
            String text2 = text.replaceAll("[\\\\/:*?\"<>|]", "").replaceAll("\\s+", " ").trim();
            return text2.length() > 32 ? text2.substring(0, 32).trim() : text2;
        }
    }

    private static String toKey(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT);
    }

    @Environment(EnvType.CLIENT)
    private record ClickStep(
        int slot,
        int button,
        SlotActionType actionType,
        StackSnapshot expectedCursor,
        StackSnapshot expectedSlot,
        StackSnapshot expectedHotbar
    ) {
        private boolean matches(ItemStack stack, ItemStack stack2, ItemStack stack3) {
            return this.expectedCursor.matches(stack)
                && this.expectedSlot.matches(stack2)
                && (this.actionType != SlotActionType.SWAP || this.expectedHotbar.matches(stack3));
        }
    }

    @Environment(EnvType.CLIENT)
    public record MissingItem(InventoryPreset.Entry entry, int count) {
        public ItemStack stack() {
            return this.entry.toStack();
        }
    }

    @Environment(EnvType.CLIENT)
    private record StackSnapshot(String itemId, int count, String components, boolean empty) {
        private static final StackSnapshot STACK_SNAPSHOT = new StackSnapshot("", 0, "", true);

        private static StackSnapshot of(ItemStack stack) {
            return stack != null && !stack.isEmpty()
                ? new StackSnapshot(
                    Registries.ITEM.getId(stack.getItem()).toString(), stack.getCount(), stack.getComponents().toString(), false
                )
                : STACK_SNAPSHOT;
        }

        private StackSnapshot withCount(int count) {
            return !this.empty && count > 0 ? new StackSnapshot(this.itemId, count, this.components, false) : STACK_SNAPSHOT;
        }

        private boolean matches(ItemStack stack) {
            if (this.empty) {
                return stack == null || stack.isEmpty();
            } else {
                return stack != null && !stack.isEmpty() && stack.getCount() == this.count
                    ? this.itemId.equals(Registries.ITEM.getId(stack.getItem()).toString())
                        && this.components.equals(stack.getComponents().toString())
                    : false;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum SlotState {
        NONE,
        CORRECT,
        WRONG_SLOT,
        MISSING;
    }
}
