package zelesta.topka.other.decor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.AllArgsConstructor;
import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.features.module.api.settings.impl.DraggableSetting;
import zelesta.topka.other.manager.event_impl.MouseKeyEvent;
import zelesta.topka.other.manager.event_impl.MouseReleaseEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Component;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.font.Fonts;
import zelesta.topka.other.utils.taskript.Script;

@Environment(EnvType.CLIENT)
@Getter
public class DecorationManager extends Component implements IMinecraft {
    private DraggableSetting selected;
    private final Vector2f offset = new Vector2f();
    private final List<Module> modules = new CopyOnWriteArrayList<>();
    private final List<Module> draggable = new ArrayList<>();
    private int scannedModules = -1;
    public static List<SnapLine> lines = new CopyOnWriteArrayList<>();
    private final Script script = new Script();
    private static final float GRID_STEP = 8.0F;
    private static final float SNAP_DISTANCE = 5.0F;
    private final List<Float> guidesV = new CopyOnWriteArrayList<>();
    private final List<Float> guidesH = new CopyOnWriteArrayList<>();
    private final Animation gridAnim = new Animation();
    private final Animation guideVAlpha = new Animation();
    private final Animation guideHAlpha = new Animation();
    private final Animation guideVPos = new Animation();
    private final Animation guideHPos = new Animation();

    public void post(Matrix3x2f matrix3x2f) {
        this.script.update();
        Window window = mc.getWindow();
        float f = 2.0F;
        float scaleFactor = mc.getWindow().getScaleFactor();
        float f2 = f / scaleFactor;
        int i = (int)(mc.getWindow().getScaledWidth() / f2);
        int i2 = (int)(mc.getWindow().getScaledHeight() / f2);
        boolean flag = mc.currentScreen instanceof ChatScreen;
        if (!flag) {
            this.selected = null;
        }

        this.initModules();
        this.handleAnimation();
        boolean flag2 = flag && this.selected != null && this.selected.active;
        this.gridAnim.update();
        this.gridAnim.animate(flag2 ? 1.0 : 0.0, 0.25, Easings.IOS, true);
        if (this.gridAnim.get() > 0.01F) {
            this.drawGrid(i, i2, this.gridAnim.get());
        }

        this.guidesV.clear();
        this.guidesH.clear();
        boolean flag3 = InputUtil.isKeyPressed(mc.getWindow(), 342) || InputUtil.isKeyPressed(mc.getWindow(), 346);
        if (this.selected != null && this.selected.active) {
            float f3 = (float)(mc.mouse.getX() / 2.0);
            float f4 = (float)(mc.mouse.getY() / 2.0);
            float x = f3 + this.offset.x;
            float y = f4 + this.offset.y;
            if (!this.selected.lockX) {
                this.selected.targetPosition.x = x;
            }

            this.selected.targetPosition.y = y;
            lines.clear();
            if (!flag3) {
                this.snapSelected();
            }

            this.clampToScreen(i, i2);
        }

        if (this.gridAnim.get() > 0.01F) {
            String text = "ALT: free movement";
            Fonts.sf_bold
                .draw(
                    text,
                    i / 2.0F - Fonts.sf_bold.getWidth(text, 15.0F) / 2.0F,
                    i2 / 2.0F + 120.0F,
                    15.0F,
                    ColorUtil.getColor(255, 0.3F * this.gridAnim.get())
                );
        }

        this.updateGuideAnimations();
        this.drawGuides(i, i2, this.gridAnim.get());
    }

    private void updateGuideAnimations() {
        boolean flag = !this.guidesV.isEmpty();
        boolean flag2 = !this.guidesH.isEmpty();
        this.guideVAlpha.update();
        this.guideHAlpha.update();
        this.guideVPos.update();
        this.guideHPos.update();
        if (flag) {
            float toValue = this.guidesV.get(0);
            if (this.guideVAlpha.get() <= 0.01F) {
                this.guideVPos.set(toValue);
            } else {
                this.guideVPos.animate(toValue, 0.15, Easings.IOS, true);
            }
        }

        if (flag2) {
            float toValue2 = this.guidesH.get(0);
            if (this.guideHAlpha.get() <= 0.01F) {
                this.guideHPos.set(toValue2);
            } else {
                this.guideHPos.animate(toValue2, 0.15, Easings.IOS, true);
            }
        }

        this.guideVAlpha.animate(flag ? 1.0 : 0.0, 0.2, Easings.IOS, true);
        this.guideHAlpha.animate(flag2 ? 1.0 : 0.0, 0.2, Easings.IOS, true);
    }

    private void drawGrid(int i, int i2, float f) {
        int color = ColorUtil.getColor(255, 255, 255, (int)(16.0F * f));
        int color2 = ColorUtil.getColor(255, 255, 255, (int)(34.0F * f));
        int i3 = 0;

        for (float f2 = 0.0F; f2 <= i; i3++) {
            RenderUtil.Shapes.rect(f2, 0.0F, 0.5F, i2, i3 % 5 == 0 ? color2 : color);
            f2 += 8.0F;
        }

        i3 = 0;

        for (float f3 = 0.0F; f3 <= i2; i3++) {
            RenderUtil.Shapes.rect(0.0F, f3, i, 0.5F, i3 % 5 == 0 ? color2 : color);
            f3 += 8.0F;
        }

        int color3 = ColorUtil.getColor(255, 120, 170, (int)(70.0F * f));
        RenderUtil.Shapes.rect(i / 2.0F, 0.0F, 0.6F, i2, color3);
        RenderUtil.Shapes.rect(0.0F, i2 / 2.0F, i, 0.6F, color3);
    }

    private void drawGuides(int i, int i2, float f) {
        if (!(f <= 0.01F)) {
            float f2 = this.guideVAlpha.get() * f;
            float f3 = this.guideHAlpha.get() * f;
            if (f2 > 0.01F) {
                int color = ColorUtil.getColor(255, 120, 200, (int)(200.0F * f2));
                RenderUtil.Shapes.rect(this.guideVPos.get() - 0.3F, 0.0F, 0.6F, i2, color);
            }

            if (f3 > 0.01F) {
                int color2 = ColorUtil.getColor(255, 120, 200, (int)(200.0F * f3));
                RenderUtil.Shapes.rect(0.0F, this.guideHPos.get() - 0.3F, i, 0.6F, color2);
            }
        }
    }

    private void snapSelected() {
        float x = this.selected.targetPosition.x;
        float y = this.selected.targetPosition.y;
        float x2 = this.selected.size.x;
        float y2 = this.selected.size.y;
        float[] floats = new float[]{x, x + x2 / 2.0F, x + x2};
        float[] floats2 = new float[]{y, y + y2 / 2.0F, y + y2};
        Float x3 = null;
        float f = 5.0F;
        float f2 = 0.0F;
        Float y3 = null;
        float f3 = 5.0F;
        float f4 = 0.0F;

        for (Module module : this.modules) {
            for (Setting setting : module.getSettings()) {
                if (setting instanceof DraggableSetting draggableSetting && draggableSetting != this.selected && draggableSetting.active) {
                    float[] floats3 = new float[]{draggableSetting.position.x, draggableSetting.position.x + draggableSetting.size.x / 2.0F, draggableSetting.position.x + draggableSetting.size.x};
                    float[] floats4 = new float[]{draggableSetting.position.y, draggableSetting.position.y + draggableSetting.size.y / 2.0F, draggableSetting.position.y + draggableSetting.size.y};

                    for (float f5 : floats3) {
                        for (float f6 : floats) {
                            float f7 = Math.abs(f6 - f5);
                            if (f7 < f) {
                                f = f7;
                                x3 = x + (f5 - f6);
                                f2 = f5;
                            }
                        }
                    }

                    for (float f8 : floats4) {
                        for (float f9 : floats2) {
                            float f10 = Math.abs(f9 - f8);
                            if (f10 < f3) {
                                f3 = f10;
                                y3 = y + (f8 - f9);
                                f4 = f8;
                            }
                        }
                    }
                }
            }
        }

        if (!this.selected.lockX) {
            if (x3 != null) {
                this.selected.targetPosition.x = x3;
                this.guidesV.add(f2);
            } else {
                this.selected.targetPosition.x = Math.round(x / 8.0F) * 8.0F;
            }
        }

        if (y3 != null) {
            this.selected.targetPosition.y = y3;
            this.guidesH.add(f4);
        } else {
            this.selected.targetPosition.y = Math.round(y / 8.0F) * 8.0F;
        }
    }

    private void clampToScreen(int i, int i2) {
        for (Module module : this.modules) {
            for (Setting setting : module.getSettings()) {
                if (setting instanceof DraggableSetting draggableSetting && draggableSetting.active) {
                    draggableSetting.position.x = (float)draggableSetting.animationX.getValue();
                    draggableSetting.position.y = (float)draggableSetting.animationY.getValue();
                    draggableSetting.position.x = Math.max(0.0F, Math.min(i - draggableSetting.size.x, draggableSetting.position.x));
                    draggableSetting.position.y = Math.max(0.0F, Math.min(i2 - draggableSetting.size.y, draggableSetting.position.y));
                    draggableSetting.targetPosition.x = Math.max(0.0F, Math.min(i - draggableSetting.size.x, draggableSetting.targetPosition.x));
                    draggableSetting.targetPosition.y = Math.max(0.0F, Math.min(i2 - draggableSetting.size.y, draggableSetting.targetPosition.y));
                }
            }
        }
    }

    private void handleAnimation() {
        this.modules.forEach(module -> module.getSettings().forEach(setting -> {
            if (setting instanceof DraggableSetting draggableSetting) {
                draggableSetting.animationX.update();
                draggableSetting.animationY.update();
                if (this.script.isFinished()) {
                    draggableSetting.animationX.animate(draggableSetting.targetPosition.x, 0.16, Easings.IOS, true);
                    draggableSetting.animationY.animate(draggableSetting.targetPosition.y, 0.16, Easings.IOS, true);
                }
            }
        }));
    }

    private void initModules() {
        int scannedModules = Client.get().moduleManager().size();
        if (scannedModules != this.scannedModules) {
            this.scannedModules = scannedModules;
            this.draggable.clear();

            for (Module module : Client.get().moduleManager().values()) {
                if (module.getSettings().stream().anyMatch(setting -> setting instanceof DraggableSetting)) {
                    this.draggable.add(module);
                }
            }
        }

        for (Module module2 : this.draggable) {
            if (!module2.isEnabled()) {
                this.modules.remove(module2);
            } else if (!this.modules.contains(module2)) {
                this.modules.add(module2);
            }
        }
    }

    @EventHandler
    public void onEvent(MouseKeyEvent event) {
        if (event.getKey() == 0) {
            if (event.getScreen() instanceof ChatScreen) {
                for (Module module : this.modules) {
                    for (Setting setting : module.getSettings()) {
                        if (setting instanceof DraggableSetting selected && selected.active) {
                            Vector2f position = selected.position;
                            Vector2f size = selected.size;
                            Vector2f mouse = this.getMouse((float)event.getMouseX(), (float)event.getMouseY());
                            double x = mouse.x;
                            double y = mouse.y;
                            if (!selected.active) {
                                return;
                            }

                            if (!selected.structure && isHover(x, y, position.x, position.y, size.x, size.y)) {
                                this.selected = selected;
                                this.offset.set(position.x - x, position.y - y);
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onEvent(MouseReleaseEvent event) {
        if (this.selected != null) {
            DraggableSetting selected = this.selected;
            this.script.cleanup().addTickStep(0, () -> {
                selected.targetPosition.set(selected.position);
                if (this.selected == selected) {
                    this.selected = null;
                }
            }, () -> selected.animationX.isFinished() && selected.animationY.isFinished());
        }
    }

    public static boolean isHover(double d, double d2, double d3, double d4, double d5, double d6) {
        return d >= d3 && d <= d3 + d5 && d2 >= d4 && d2 <= d4 + d6;
    }

    public Vector2f getMouse(double d, double d2) {
        return new Vector2f((float)(d * mc.getWindow().getScaleFactor() / 2.0), (float)(d2 * mc.getWindow().getScaleFactor() / 2.0));
    }

    @Environment(EnvType.CLIENT)
    @AllArgsConstructor
    public static class SnapLine {
        public float position;
        public float distance;
        public Type direction;
        public boolean center;
        public boolean right;
        public boolean left;
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        VERTICAL,
        HORIZONTAL;
    }
}
