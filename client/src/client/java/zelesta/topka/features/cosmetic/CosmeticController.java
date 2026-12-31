package zelesta.topka.features.cosmetic;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import zelesta.topka.features.cosmetic.melee.MeleeHand;
import zelesta.topka.features.cosmetic.melee.MeleeRenderer;
import zelesta.topka.features.cosmetic.patpat.PatPatFeature;
import zelesta.topka.features.cosmetic.patpat.PatPatHandRenderer;
import zelesta.topka.features.cosmetic.watch.SkinWheel;
import zelesta.topka.features.module.impl.render.Capes;
import zelesta.topka.other.manager.event_impl.EventDisplayOverlay;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@Environment(EnvType.CLIENT)
public final class CosmeticController {
    private final PatPatHandRenderer patPatHandRenderer = new PatPatHandRenderer();

    @EventHandler
    public void onUpdate(EventUpdate event) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player != null) {
            if (CosmeticManager.equipped(CosmeticSlot.CAPES) != null) {
                CosmeticManager.capePhysics().tick(player, 1.0F);
            } else {
                Capes capes = Capes.get();
                if (capes != null && capes.animatedCape() != null) {
                    CosmeticManager.capePhysics().tick(player, capes.weight());
                }
            }
        }

        boolean flag = !MeleeRenderer.handlesFirstPerson() && !MeleeRenderer.handlesThirdPerson();
        if (!MeleeHand.MAIN.consumeRendered() && flag) {
            MeleeHand.MAIN.stop();
        }

        if (!MeleeHand.OFF_HAND.consumeRendered()) {
            MeleeHand.OFF_HAND.stop();
        }

        PatPatFeature.tick();
        SkinWheel.INSTANCE.update();
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (event.getKey() == CosmeticManager.inspectKey() && MeleeRenderer.handlesAnyHand()) {
            MeleeHand.MAIN.onInspect();
        }

        SkinWheel.INSTANCE.onKey(event.getKey());
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        this.patPatHandRenderer.render(event.getMatrixStack(), event.getTickDelta());
    }

    @EventHandler
    public void onDisplay(EventDisplayOverlay event) {
        SkinWheel.INSTANCE.renderLabel();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        MeleeHand.resetAll();
        CosmeticManager.capePhysics().reset();
        PatPatFeature.reset();
        SkinWheel.INSTANCE.reset();
    }
}
