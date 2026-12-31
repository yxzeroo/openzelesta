package zelesta.hud.hud;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class HudLayouts {
    private HudLayouts() {
    }

    private static List<Layout> layoutsFor(Type type) {
        return switch (type) {
            case CLASSIC -> List.of(
                new Layout("watermark", Anchor.TOP_LEFT, 6.0F, 6.0F, 1.0F),
                new Layout("fps", Anchor.TOP_LEFT, 6.0F, 28.0F, 1.0F),
                new Layout("ping", Anchor.TOP_LEFT, 6.0F, 48.0F, 1.0F),
                new Layout("array_list", Anchor.TOP_RIGHT, -6.0F, 6.0F, 1.0F),
                new Layout("keybinds", Anchor.DIAGONAL, 6.0F, 10.0F, 1.0F),
                new Layout("target_hud", Anchor.CENTER, 0.0F, 52.0F, 1.0F),
                new Layout("warnings", Anchor.CENTER, 0.0F, -46.0F, 1.0F),
                new Layout("potions", Anchor.RIGHT, -6.0F, 0.0F, 1.0F),
                new Layout("armor", Anchor.BOTTOM, 118.0F, -4.0F, 1.0F),
                new Layout("coordinates", Anchor.TOP_LEFT, 6.0F, 110.0F, 1.0F),
                new Layout("compass", Anchor.TOP, 0.0F, 34.0F, 1.0F)
            );
            case MINIMAL -> List.of(
                new Layout("watermark", Anchor.TOP_LEFT, 6.0F, 6.0F, 0.9F),
                new Layout("target_hud", Anchor.CENTER, 0.0F, 48.0F, 0.9F),
                new Layout("coordinates", Anchor.TOP_LEFT, 6.0F, 28.0F, 0.9F)
            );
            case FOCUS -> List.of(
                new Layout("watermark", Anchor.TOP_LEFT, 6.0F, 6.0F, 1.0F),
                new Layout("target_hud", Anchor.CENTER, 70.0F, 0.0F, 1.0F),
                new Layout("potions", Anchor.CENTER, -70.0F, 0.0F, 0.9F),
                new Layout("armor", Anchor.CENTER, 0.0F, 34.0F, 0.9F),
                new Layout("array_list", Anchor.TOP_RIGHT, -6.0F, 6.0F, 0.9F),
                new Layout("keybinds", Anchor.DIAGONAL, 6.0F, 0.0F, 0.9F),
                new Layout("coordinates", Anchor.TOP_LEFT, 6.0F, 28.0F, 1.0F)
            );
        };
    }

    public static void apply(Type type) {
        List<Layout> layoutsFor2 = layoutsFor(type);

        for (HudElement element : HudManager.elements()) {
            Layout data = layoutsFor2.stream().filter(data2 -> data2.id().equals(element.id())).findFirst().orElse(null);
            if (data == null) {
                if (type.hidesUnlisted) {
                    element.setState(false);
                }
            } else {
                element.place(data.anchor(), data.x(), data.y());
                element.setScale(data.scaleFactor());
                element.setState(true);
            }
        }
    }

    public static void resetPlacements() {
        for (HudElement element : HudManager.elements()) {
            element.resetPlacement();
            element.setScale(1.0F);
        }
    }

    @Environment(EnvType.CLIENT)
    private record Layout(String id, Anchor anchor, float x, float y, float scaleFactor) {
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        CLASSIC(false),
        MINIMAL(true),
        FOCUS(false);

        private final boolean hidesUnlisted;

        private Type(boolean hidesUnlisted) {
            this.hidesUnlisted = hidesUnlisted;
        }
    }
}
