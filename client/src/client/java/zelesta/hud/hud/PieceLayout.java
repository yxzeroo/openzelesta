package zelesta.hud.hud;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.setting.ChoiceSetting;
import zelesta.hud.setting.Setting;
import zelesta.hud.setting.TextSetting;

@Environment(EnvType.CLIENT)
public final class PieceLayout {
    private static final float DRAG_DEAD_ZONE = 0.08F;
    ChoiceSetting<HeaderSide> headerSide;
    ChoiceSetting<Side> iconSide;
    BooleanSetting swapped;
    TextSetting colOrder;
    BooleanSetting merged;
    ChoiceSetting<HeaderJoin> headerJoin;
    BooleanSetting rowMerged;
    boolean rowLockedByMerge;
    TextSetting rowJoins;
    private int gapCount = 1;
    BooleanSetting textSeparated;
    ChoiceSetting<Separator> separator;
    ChoiceSetting<Missing> missing;
    ChoiceSetting<Orientation> orient;
    ChoiceSetting<Readout> readout;
    TextSetting order;
    TextSetting rowOrder;
    ChoiceSetting<Type> sort;
    private int items;
    int lastMergeState = -1;
    String liftedRow;
    private List<String> rows = List.of();
    private final List<Setting<?>> settings = new ArrayList<>();
    private final List<Area> pieces = new ArrayList<>();
    private final List<Area> pendingPieces = new ArrayList<>();

    void register(Setting<?> option) {
        this.settings.add(option);
    }

    public List<Setting<?>> settings() {
        return this.settings;
    }

    public HeaderSide headerSide() {
        if (this.headerSide == null) {
            return HeaderSide.TOP;
        } else {
            HeaderSide headerSide = this.headerSide.get();
            return headerSide == HeaderSide.BOTTOM && this.headerSide.getDefaultValue() != HeaderSide.BOTTOM
                ? HeaderSide.TOP
                : headerSide;
        }
    }

    public boolean headerBottom() {
        return this.headerSide() == HeaderSide.BOTTOM;
    }

    public boolean headerHidden() {
        return this.headerSide() == HeaderSide.HIDDEN;
    }

    public boolean iconRight() {
        return this.iconSide != null && this.iconSide.get() == Side.RIGHT;
    }

    public boolean vertical() {
        return this.orient != null && this.orient.get() == Orientation.VERTICAL;
    }

    public Readout readout(Readout readout) {
        return this.readout == null ? readout : this.readout.get();
    }

    public boolean swapped() {
        return this.swapped != null && this.swapped.isOn();
    }

    public int[] columns(int i) {
        String text = this.colOrder == null ? "" : this.colOrder.get();
        if (!text.isEmpty()) {
            return order(text, i);
        } else {
            int[] ints = new int[i];

            for (int j = 0; j < i; j++) {
                ints[j] = this.swapped() ? i - 1 - j : j;
            }

            return ints;
        }
    }

    public int slot(int i, int i2) {
        int[] columns = this.columns(i2);

        for (int j = 0; j < i2; j++) {
            if (columns[j] == i) {
                return j;
            }
        }

        return i;
    }

    public boolean joinedLeft(int i, int i2) {
        int i3 = this.slot(i, i2);
        return i3 > 0 && this.gapJoined(i3 - 1);
    }

    public boolean joinedRight(int i, int i2) {
        int i3 = this.slot(i, i2);
        return i3 < i2 - 1 && this.gapJoined(i3);
    }

    public boolean merged() {
        return this.merged != null && this.merged.isOn();
    }

    public boolean rowMerged() {
        if (this.rowLockedByMerge && this.merged()) {
            return true;
        } else {
            return this.rowMerged == null ? this.merged() : this.rowMerged.isOn();
        }
    }

    public boolean toggleRowMerged() {
        if (this.rowMerged == null) {
            return this.toggleMerged();
        } else {
            this.rowMerged.toggle();
            this.rowJoins.setter("");
            return true;
        }
    }

    public void gaps(int i) {
        this.gapCount = Math.max(1, i);
    }

    public boolean gapJoined(int i) {
        if (this.rowMerged()) {
            return true;
        } else {
            String text = this.rowJoins == null ? "" : this.rowJoins.get();
            return i >= 0 && i < text.length() && text.charAt(i) == '1';
        }
    }

    public boolean anyJoined() {
        return this.rowMerged() || this.rowJoins != null && this.rowJoins.get().indexOf(49) >= 0;
    }

    public boolean toggleGap(int i) {
        if (this.rowMerged != null && this.rowJoins != null) {
            int i2 = Math.max(this.gapCount, i + 1);
            StringBuilder builder = new StringBuilder();

            for (int j = 0; j < i2; j++) {
                builder.append((this.gapJoined(j) != (j == i) ? '1' : '0'));
            }

            boolean flag = builder.indexOf("0") < 0;
            this.rowJoins.setter(flag ? "" : builder.toString());
            this.rowMerged.setter(flag);
            return true;
        } else {
            return this.toggleRowMerged();
        }
    }

    public boolean splitAll() {
        if (this.headerFused()) {
            this.toggleHeaderFused();
        }

        if (this.rowMerged()) {
            this.toggleRowMerged();
        }

        return true;
    }

    public boolean textSeparated() {
        return this.textSeparated != null && this.textSeparated.isOn();
    }

    public boolean toggleTextSeparated() {
        if (this.textSeparated == null) {
            return false;
        } else {
            this.textSeparated.toggle();
            return true;
        }
    }

    public HeaderJoin headerJoin() {
        if (this.headerJoin == null) {
            return this.merged() ? HeaderJoin.FUSED : HeaderJoin.SEPARATE;
        } else {
            return this.headerJoin.get();
        }
    }

    public boolean headerMerged() {
        return this.headerJoin() != HeaderJoin.SEPARATE;
    }

    public boolean headerFused() {
        return this.headerJoin != null ? this.headerJoin.get() == HeaderJoin.FUSED : this.merged != null && this.merged.isOn();
    }

    public boolean toggleHeaderFused() {
        if (this.headerJoin == null) {
            return this.toggleMerged();
        } else {
            boolean flag = !this.headerFused();
            this.headerJoin.setter(flag ? HeaderJoin.FUSED : HeaderJoin.CHIP);
            if (this.merged != null) {
                this.merged.setter(flag);
            }

            return true;
        }
    }

    public boolean toggleHeaderMerged() {
        if (this.headerJoin == null) {
            return this.toggleMerged();
        } else {
            boolean headerMerged = this.headerMerged();
            this.headerJoin.setter(headerMerged ? HeaderJoin.SEPARATE : HeaderJoin.CHIP);
            if (headerMerged && this.merged != null) {
                this.merged.setter(false);
            }

            return true;
        }
    }

    public Separator separator() {
        return this.separator == null ? Separator.NONE : this.separator.get();
    }

    public Missing missing() {
        return this.missing == null ? Missing.BAR : this.missing.get();
    }

    public boolean hasMerge() {
        return this.merged != null;
    }

    public boolean hasHeaderMerge() {
        return this.headerJoin != null;
    }

    public void begin() {
        this.pendingPieces.clear();
    }

    public void commit() {
        this.pieces.clear();
        this.pieces.addAll(this.pendingPieces);
    }

    public void piece(HudContext hudContext, String key, float f, float f2, float f3, float f4) {
        if (hudContext != null && !(f3 <= 0.0F) && !(f4 <= 0.0F) && HudManager.editing()) {
            this.pendingPieces
                .add(new Area(key, hudContext.toScreenX(f), hudContext.toScreenY(f2), hudContext.toScreenW(f3), hudContext.toScreenH(f4)));
        }
    }

    public List<Area> pieces() {
        return this.pieces;
    }

    public Area rowAt(double d, double d2) {
        for (Area piece : this.pieces) {
            if (piece.key().startsWith("row") && piece.hit(d, d2)) {
                return piece;
            }
        }

        return null;
    }

    public Area nearestRow(double d) {
        Area area = null;
        double maxValue = Double.MAX_VALUE;

        for (Area piece : this.pieces) {
            if (piece.key().startsWith("row")) {
                double d2 = Math.abs(d - (piece.y() + piece.h() / 2.0F));
                if (d2 < maxValue) {
                    maxValue = d2;
                    area = piece;
                }
            }
        }

        return area;
    }

    public boolean reordersRows() {
        return this.rowOrder != null && (this.sort == null || this.sort.get() == Type.CUSTOM);
    }

    public Area pieceAt(double d, double d2, boolean flag) {
        Area area = null;

        for (Area piece : this.pieces) {
            if (piece.separator() == flag && piece.hit(d, d2) && (area == null || piece.w() * piece.h() < area.w() * area.h())) {
                area = piece;
            }
        }

        return area;
    }

    public boolean toggleMerged() {
        if (this.merged == null) {
            return false;
        } else {
            this.merged.toggle();
            if (this.headerJoin != null) {
                this.headerJoin.setter(this.merged.isOn() ? HeaderJoin.FUSED : HeaderJoin.CHIP);
            }

            return true;
        }
    }

    public void onSettingChanged(Setting<?> option) {
        if (option == this.rowMerged && this.rowJoins != null) {
            this.rowJoins.setter("");
        }

        if (option == this.swapped && this.colOrder != null) {
            this.colOrder.setter("");
        }

        if (option == this.merged && this.headerJoin != null) {
            this.headerJoin.setter(this.merged.isOn() ? HeaderJoin.FUSED : HeaderJoin.CHIP);
        } else if (option == this.headerJoin && this.merged != null) {
            this.merged.setter(this.headerFused());
        }
    }

    public void liftRow(String liftedRow) {
        this.liftedRow = liftedRow;
    }

    public void clearLift() {
        this.liftedRow = null;
    }

    public void items(int items) {
        this.items = items;
    }

    public static int[] order(String text, int i) {
        int[] ints = new int[i];
        boolean[] flags = new boolean[i];
        int i2 = 0;

        for (String text2 : text.split(",")) {
            String text3 = text2.trim();
            if (isIndex(text3)) {
                int intValue = Integer.parseInt(text3);
                if (intValue < i && !flags[intValue]) {
                    flags[intValue] = true;
                    ints[i2++] = intValue;
                }
            }
        }

        for (int j = 0; j < i; j++) {
            if (!flags[j]) {
                ints[i2++] = j;
            }
        }

        return ints;
    }

    public static int[] visible(int[] ints, boolean[] flags) {
        int i = 0;

        for (int i2 : ints) {
            if (flags[i2]) {
                i++;
            }
        }

        int[] ints2 = new int[i];
        int i3 = 0;

        for (int i4 : ints) {
            if (flags[i4]) {
                ints2[i3++] = i4;
            }
        }

        return ints2;
    }

    public int[] order(int i) {
        return order(this.order == null ? "" : this.order.get(), i);
    }

    private static boolean isIndex(String text) {
        if (!text.isEmpty() && text.length() <= 3) {
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) < '0' || text.charAt(i) > '9') {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    public static String moved(String text, int i, int i2, int i3) {
        if (i3 > 1 && i >= 0 && i < i3) {
            int[] ints = order(text, i3);
            int i4 = -1;

            for (int j = 0; j < i3; j++) {
                if (ints[j] == i) {
                    i4 = j;
                    break;
                }
            }

            int i5 = i4 + i2;
            if (i4 >= 0 && i5 >= 0 && i5 < i3) {
                ints[i4] = ints[i5];
                ints[i5] = i;
                StringBuilder builder = new StringBuilder();

                for (int k = 0; k < i3; k++) {
                    if (k > 0) {
                        builder.append(',');
                    }

                    builder.append(ints[k]);
                }

                return builder.toString();
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    public boolean move(int i, int i2, int i3) {
        if (this.order == null) {
            return false;
        } else {
            String text = moved(this.order.get(), i, i2, i3);
            if (text == null) {
                return false;
            } else {
                this.order.setter(text);
                return true;
            }
        }
    }

    public List<String> rowOrder(List<String> texts) {
        Type type = this.sort == null ? Type.CUSTOM : this.sort.get();
        if (type != Type.CUSTOM) {
            List<String> texts2 = new ArrayList<>(texts);
            texts2.sort(type == Type.A_Z ? String.CASE_INSENSITIVE_ORDER : String.CASE_INSENSITIVE_ORDER.reversed());
            return texts2;
        } else if (this.rowOrder != null && !this.rowOrder.get().isEmpty()) {
            List<String> texts3 = new ArrayList<>(texts.size());

            for (String text : this.rowOrder.get().split("\\|")) {
                if (texts.contains(text) && !texts3.contains(text)) {
                    texts3.add(text);
                }
            }

            for (String text2 : texts) {
                if (!texts3.contains(text2)) {
                    texts3.add(text2);
                }
            }

            return texts3;
        } else {
            return texts;
        }
    }

    public boolean draggable(String text) {
        if (text.startsWith("row")) {
            return this.rowOrder != null;
        } else if (text.startsWith("item")) {
            return this.order != null || this.headerSide != null;
        } else if ("header".equals(text)) {
            return this.headerSide != null;
        } else if (text.startsWith("col")) {
            return this.swapped != null;
        } else {
            return "icon".equals(text) ? this.iconSide != null : this.iconSide != null && isTitleOrBody(text);
        }
    }

    private static boolean isTitleOrBody(String text) {
        return "title".equals(text) || "body".equals(text);
    }

    public void rows(List<String> rows) {
        this.rows = rows;
    }

    public boolean place(String text, float f, float f2, float[] floats, Area area) {
        return this.place(text, f, f2, floats, area, null);
    }

    public boolean place(String text, float f, float f2, float[] floats, Area area, Boolean flag) {
        if (text.startsWith("row")) {
            return area != null && area.key().startsWith("row") && this.dragRow(text.substring(3), f2);
        } else if (("header".equals(text) || text.startsWith("item")) && this.dragHeader(f2, floats)) {
            return true;
        } else if (text.startsWith("item") && this.order != null) {
            return this.dragItem(Integer.parseInt(text.substring(4)), f, f2);
        } else if (text.startsWith("col") && this.swapped != null) {
            int intValue = Integer.parseInt(text.substring(3));
            if (this.colOrder != null && this.columnCountAt(f2) > 2) {
                return this.dragColumn(intValue, f, f2);
            } else {
                float f3 = floats[0] + floats[2] / 2.0F;
                if (Math.abs(f - f3) < floats[2] * 0.08F) {
                    return false;
                } else {
                    boolean flag2 = f > f3;
                    boolean flag3 = intValue == 0 ? flag2 : !flag2;
                    if (this.swapped.isOn() != flag3) {
                        this.swapped.setter(flag3);
                        return true;
                    } else {
                        return false;
                    }
                }
            }
        } else if ("icon".equals(text) && this.iconSide != null) {
            float f4 = this.vertical() ? f2 - (floats[1] + floats[3] / 2.0F) : f - (floats[0] + floats[2] / 2.0F);
            if (Math.abs(f4) < (this.vertical() ? floats[3] : floats[2]) * 0.08F) {
                return false;
            } else {
                Side side = this.vertical()
                    ? (f2 > floats[1] + floats[3] / 2.0F ? Side.RIGHT : Side.LEFT)
                    : (f > floats[0] + floats[2] / 2.0F ? Side.RIGHT : Side.LEFT);
                if (this.iconSide.get() != side) {
                    this.iconSide.setter(side);
                    return true;
                } else {
                    return false;
                }
            }
        } else if (isTitleOrBody(text) && this.iconSide != null && (Boolean.FALSE.equals(flag) || this.headerSide == null)) {
            if (flag == null) {
                return false;
            } else {
                float f5 = f - (floats[0] + floats[2] / 2.0F);
                if (Math.abs(f5) < floats[2] * 0.08F) {
                    return false;
                } else {
                    Side side2 = f5 > 0.0F ? Side.LEFT : Side.RIGHT;
                    if (this.iconSide.get() != side2) {
                        this.iconSide.setter(side2);
                        return true;
                    } else {
                        return false;
                    }
                }
            }
        } else {
            return false;
        }
    }

    private boolean dragHeader(float f, float[] floats) {
        if (this.headerSide != null && this.headerSide.get() != HeaderSide.HIDDEN) {
            float f2 = floats[1] + floats[3] / 2.0F;
            float f3 = floats[3] * 0.08F;
            HeaderSide headerSide;
            if (f < f2 - f3) {
                headerSide = HeaderSide.TOP;
            } else {
                if (!(f > f2 + f3)) {
                    return false;
                }

                headerSide = HeaderSide.BOTTOM;
            }

            if (headerSide == HeaderSide.BOTTOM && this.headerSide.getDefaultValue() != HeaderSide.BOTTOM) {
                return false;
            } else if (this.headerSide() == headerSide) {
                return false;
            } else {
                this.headerSide.setter(headerSide);
                return true;
            }
        } else {
            return false;
        }
    }

    private boolean dragRow(String text, float f) {
        if (this.rowOrder != null && (this.sort == null || this.sort.get() == Type.CUSTOM)) {
            List<String> rowOrder = this.rowOrder(this.rows);
            if (!rowOrder.contains(text)) {
                return false;
            } else {
                List<CharSequence> charSequences = new ArrayList<>(rowOrder.size());
                int i = 0;

                for (String text2 : rowOrder) {
                    if (!text2.equals(text)) {
                        charSequences.add(text2);
                        Area area = this.rowPiece(text2);
                        if (area != null && area.y() + area.h() / 2.0F < f) {
                            i = charSequences.size();
                        }
                    }
                }

                charSequences.add(Math.min(i, charSequences.size()), text);
                if (charSequences.equals(rowOrder)) {
                    return false;
                } else {
                    this.rowOrder.setter(String.join("|", charSequences));
                    return true;
                }
            }
        } else {
            return false;
        }
    }

    private List<Area> columnsAt(float f) {
        Area area = null;

        for (Area piece : this.pieces) {
            if (piece.key().startsWith("col")
                && (area == null || Math.abs(f - (piece.y() + piece.h() / 2.0F)) < Math.abs(f - (area.y() + area.h() / 2.0F)))) {
                area = piece;
            }
        }

        List<Area> areas = new ArrayList<>();
        if (area == null) {
            return areas;
        } else {
            for (Area piece2 : this.pieces) {
                if (piece2.key().startsWith("col") && Math.abs(piece2.y() - area.y()) < 0.5F) {
                    areas.add(piece2);
                }
            }

            return areas;
        }
    }

    private int columnCountAt(float f) {
        return this.columnsAt(f).size();
    }

    private boolean dragColumn(int i, float f, float f2) {
        List<Area> columnsAt = this.columnsAt(f2);
        int i2 = columnsAt.size();
        int[] columns = this.columns(i2);
        int i3 = 0;

        for (Area area : columnsAt) {
            if (!area.key().equals("col" + i) && area.x() + area.w() / 2.0F < f) {
                i3++;
            }
        }

        List<Integer> list3 = new ArrayList<>(i2);

        for (int column : columns) {
            if (column != i) {
                list3.add(column);
            }
        }

        list3.add(Math.min(i3, list3.size()), i);
        boolean flag = false;
        boolean flag2 = true;
        StringBuilder builder = new StringBuilder();

        for (int j = 0; j < i2; j++) {
            flag |= list3.get(j) != columns[j];
            flag2 &= list3.get(j) == i2 - 1 - j;
            if (j > 0) {
                builder.append(',');
            }

            builder.append(list3.get(j));
        }

        if (!flag) {
            return false;
        } else {
            this.colOrder.setter(builder.toString());
            this.swapped.setter(flag2);
            return true;
        }
    }

    private Area rowPiece(String text) {
        String text2 = "row" + text;

        for (Area piece : this.pieces) {
            if (piece.key().equals(text2)) {
                return piece;
            }
        }

        return null;
    }

    private Area itemPiece(int i) {
        String text = "item" + i;

        for (Area piece : this.pieces) {
            if (piece.key().equals(text)) {
                return piece;
            }
        }

        return null;
    }

    private boolean dragItem(int i, float f, float f2) {
        int[] order = this.order(this.items);
        List<Integer> list2 = new ArrayList<>();
        float maxValue = Float.MAX_VALUE;
        float f3 = -Float.MAX_VALUE;
        float maxValue2 = Float.MAX_VALUE;
        float f4 = -Float.MAX_VALUE;

        for (int i2 : order) {
            Area area = this.itemPiece(i2);
            if (area != null) {
                float f5 = area.x() + area.w() / 2.0F;
                float f6 = area.y() + area.h() / 2.0F;
                maxValue = Math.min(maxValue, f5);
                f3 = Math.max(f3, f5);
                maxValue2 = Math.min(maxValue2, f6);
                f4 = Math.max(f4, f6);
                if (i2 != i) {
                    list2.add(i2);
                }
            }
        }

        if (list2.isEmpty()) {
            return false;
        } else {
            boolean flag = f3 - maxValue >= f4 - maxValue2;
            int i3 = 0;

            for (int i4 : list2) {
                Area itemPiece = this.itemPiece(i4);
                float f7 = flag ? itemPiece.x() + itemPiece.w() / 2.0F : itemPiece.y() + itemPiece.h() / 2.0F;
                if (f7 < (flag ? f : f2)) {
                    i3++;
                }
            }

            List<Integer> list3 = new ArrayList<>(order.length);

            for (int i5 : order) {
                if (i5 != i) {
                    list3.add(i5);
                }
            }

            int i6 = i3 < list2.size() ? list3.indexOf(list2.get(i3)) : list3.indexOf(list2.get(list2.size() - 1)) + 1;
            list3.add(i6, i);
            boolean flag2 = false;
            StringBuilder builder = new StringBuilder();

            for (int j = 0; j < list3.size(); j++) {
                flag2 |= list3.get(j) != order[j];
                if (j > 0) {
                    builder.append(',');
                }

                builder.append(list3.get(j));
            }

            if (!flag2) {
                return false;
            } else {
                this.order.setter(builder.toString());
                return true;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public record Area(String key, float x, float y, float w, float h) {
        public boolean hit(double d, double d2) {
            return d >= this.x && d <= this.x + this.w && d2 >= this.y && d2 <= this.y + this.h;
        }

        public boolean separator() {
            return this.key.startsWith("sep");
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum HeaderJoin {
        SEPARATE,
        CHIP,
        FUSED;
    }

    @Environment(EnvType.CLIENT)
    public static enum HeaderSide {
        TOP,
        BOTTOM,
        HIDDEN;
    }

    @Environment(EnvType.CLIENT)
    public static final class Builder {
        private static final String ZELESTA_HUD_LAYOUT = "zelesta.hud.layout";
        private final HudElement hudElement;
        private final PieceLayout pieceLayout = new PieceLayout();

        Builder(HudElement hudElement) {
            this.hudElement = hudElement;
        }

        private <S extends Setting<?>> S addSetting(S option) {
            option.translatedAs(ZELESTA_HUD_LAYOUT);
            this.hudElement.addPiece(option);
            this.pieceLayout.register(option);
            return option;
        }

        public Builder header(HeaderSide headerSide) {
            this.pieceLayout.headerSide = this.addSetting(new ChoiceSetting<>("header_side", headerSide));
            return this;
        }

        public Builder icon(Side side) {
            this.pieceLayout.iconSide = this.addSetting(new ChoiceSetting<>("icon_side", side));
            return this;
        }

        public Builder swap() {
            this.pieceLayout.swapped = this.addSetting(new BooleanSetting("swapped", false));
            this.pieceLayout.colOrder = new TextSetting("col_order", "", 32);
            this.pieceLayout.colOrder.visibleWhen(() -> false);
            this.hudElement.addPiece(this.pieceLayout.colOrder);
            return this;
        }

        public Builder merge() {
            this.pieceLayout.merged = this.addSetting(new BooleanSetting("merged", false));
            return this;
        }

        public Builder merge(Separator separator) {
            this.merge();
            this.pieceLayout.separator = this.addSetting(new ChoiceSetting<>("separator", separator));
            this.pieceLayout.separator.visibleWhen(this.pieceLayout::anyJoined);
            return this;
        }

        public Builder mergeRow() {
            this.pieceLayout.rowMerged = this.addSetting(new BooleanSetting("row_merged", false));
            this.pieceLayout.rowJoins = new TextSetting("row_joins", "", 16);
            this.pieceLayout.rowJoins.visibleWhen(() -> false);
            this.hudElement.addPiece(this.pieceLayout.rowJoins);
            return this;
        }

        public Builder lockRowOnMerge() {
            this.pieceLayout.rowLockedByMerge = true;
            if (this.pieceLayout.rowMerged != null) {
                this.pieceLayout.rowMerged.visibleWhen(() -> !this.pieceLayout.merged());
            }

            return this;
        }

        public Builder mergeHeader() {
            this.pieceLayout.headerJoin = this.addSetting(new ChoiceSetting<>("header_join", HeaderJoin.CHIP));
            return this;
        }

        public Builder separateText() {
            this.pieceLayout.textSeparated = this.addSetting(new BooleanSetting("separate_text", false));
            return this;
        }

        public Builder reorderRows() {
            this.pieceLayout.rowOrder = new TextSetting("row_order", "", 512);
            this.pieceLayout.rowOrder.visibleWhen(() -> false);
            this.hudElement.addPiece(this.pieceLayout.rowOrder);
            this.pieceLayout.sort = this.addSetting(new ChoiceSetting<>("sort", Type.CUSTOM));
            return this;
        }

        public Builder missing() {
            this.pieceLayout.missing = this.addSetting(new ChoiceSetting<>("missing", Missing.BAR));
            return this;
        }

        public Builder readout(Readout readout) {
            this.pieceLayout.readout = this.addSetting(new ChoiceSetting<>("readout", readout));
            return this;
        }

        public Builder orient() {
            this.pieceLayout.orient = this.addSetting(new ChoiceSetting<>("orient", Orientation.HORIZONTAL));
            return this;
        }

        public Builder reorder() {
            this.pieceLayout.order = new TextSetting("order", "", 48);
            this.pieceLayout.order.visibleWhen(() -> false);
            this.hudElement.addPiece(this.pieceLayout.order);
            return this;
        }

        public PieceLayout build() {
            this.hudElement.finishPieces(this.pieceLayout);
            return this.pieceLayout;
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Missing {
        BAR,
        DASH,
        CROSS,
        DOT,
        NONE;
    }

    @Environment(EnvType.CLIENT)
    public static enum Separator {
        NONE,
        LINE,
        DOT,
        BULLET,
        PIPE,
        SLASH,
        DASH;
    }

    @Environment(EnvType.CLIENT)
    public static enum Side {
        LEFT,
        RIGHT;
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        CUSTOM,
        A_Z,
        Z_A;
    }

    @Environment(EnvType.CLIENT)
    public static enum Orientation {
        HORIZONTAL,
        VERTICAL;
    }

    @Environment(EnvType.CLIENT)
    public static enum Readout {
        RING,
        BAR,
        TIMER;
    }
}
