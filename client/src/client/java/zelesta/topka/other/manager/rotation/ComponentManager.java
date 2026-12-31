package zelesta.topka.other.manager.rotation;

import java.util.HashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroRecorder;
import zelesta.topka.other.decor.DecorationManager;

@Environment(EnvType.CLIENT)
public final class ComponentManager extends HashMap<Class<? extends Component>, Component> {
    public void init() {
        this.add(new RotationComponent(), new FreeLookUtil(), new DecorationManager(), new NeuroRecorder());
        this.values().forEach(component -> Client.eventHandler().subscribe(component));
    }

    public void add(Component... components) {
        for (Component component : components) {
            this.put((Class<? extends Component>)component.getClass(), component);
        }
    }

    public void unregister(Component... components) {
        for (Component component : components) {
            Client.eventHandler().unsubscribe(component);
            this.remove(component.getClass());
        }
    }

    public <T extends Component> T get(Class<T> classValue) {
        return this.values().stream().filter(component -> component.getClass() == classValue).map(classValue::cast).findFirst().orElse(null);
    }
}
