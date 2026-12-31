package zelesta.topka.features.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Vector2f;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.other.utils.animation.Animation;

@Environment(EnvType.CLIENT)
public class DraggableSetting extends Setting<Vector2f> {
    public final Vector2f targetPosition = new Vector2f();
    public final Vector2f position = new Vector2f();
    public final Vector2f size = new Vector2f();
    public boolean active = true;
    public boolean structure = false;
    public boolean lockX = false;
    public Animation animationX = new Animation();
    public Animation animationY = new Animation();

    public DraggableSetting(Module module, String name) {
        super(module, name, new Vector2f());
    }

    public DraggableSetting(Module module, String name, Vector2f vector2f) {
        super(module, name, vector2f);
        this.position.set(vector2f);
        this.targetPosition.set(vector2f);
    }

    public DraggableSetting(Module module, String name, Vector2f vector2f, boolean active) {
        super(module, name, vector2f);
        this.position.set(vector2f);
        this.targetPosition.set(vector2f);
        this.active = active;
    }

    public DraggableSetting(Module module, String name, Vector2f vector2f, boolean flag, boolean structure) {
        super(module, name, vector2f);
        this.position.set(vector2f);
        this.targetPosition.set(vector2f);
        this.active = flag && !structure;
        this.structure = structure;
    }

    public Setting<?> set(Vector2f vector2f) {
        this.position.set(vector2f);
        this.targetPosition.set(vector2f);
        return super.set(vector2f);
    }

    public Vector2f getValue() {
        return this.position;
    }

    public DraggableSetting setVisible(Supplier<Boolean> visible) {
        return (DraggableSetting)super.setVisible(visible);
    }

    public DraggableSetting onAction(Runnable onAction) {
        return (DraggableSetting)super.onAction(onAction);
    }

    public DraggableSetting onSetVisible(Runnable onSetVisible) {
        return (DraggableSetting)super.onSetVisible(onSetVisible);
    }
}
