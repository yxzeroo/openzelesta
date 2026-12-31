package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.RunArgs;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.engine.Client;
import zelesta.engine.link.LauncherLink;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.AttributeSwap;
import zelesta.topka.features.module.impl.combat.AutoGApple;
import zelesta.topka.features.module.impl.movement.SuperFirework;
import zelesta.topka.features.module.impl.player.AutoReconnect;
import zelesta.topka.features.module.impl.player.FastBreak;
import zelesta.topka.features.module.impl.player.MultiTask;
import zelesta.topka.features.module.impl.player.NoDelay;
import zelesta.topka.features.module.impl.player.NoInteract;
import zelesta.topka.features.module.impl.utils.Panic;
import zelesta.topka.other.boot.BootState;
import zelesta.topka.other.boot.FarewellOverlay;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.rotation.FreeLookUtil;
import zelesta.topka.other.screen.BackdropButtons;
import zelesta.topka.other.screen.MainMenuScreen;
import zelesta.topka.other.utils.math.DarkUtils;

@Environment(EnvType.CLIENT)
@Mixin({MinecraftClient.class})
public class ClientIntroMixin {
    @ModifyVariable(method = "setScreen(Lnet/minecraft/client/gui/screen/Screen;)V", at = @At("HEAD"), argsOnly = true, require = 1)
    private Screen zelesta$openServerGrid(Screen screen) {
        return screen != null
                && screen.getClass() == MultiplayerScreen.class
                && !MainMenuScreen.shouldAllowVanillaTitleScreen()
                && BackdropButtons.enabled()
            ? MainMenuScreen.multiplayer()
            : screen;
    }

    @Inject(method = "doAttack()Z", at = @At("HEAD"), require = 1)
    private void zelesta$swapBeforeStab(CallbackInfoReturnable<Boolean> cir) {
        AttributeSwap attributeSwap = AttributeSwap.get();
        if (attributeSwap != null) {
            attributeSwap.onSwing();
        }
    }

    @Inject(
        method = {"render(Z)V"},
        at = {@At("HEAD")}
    )
    private void zelesta$onRenderHeartbeat(boolean flag, CallbackInfo ci) {
        // Vendor LauncherLink heartbeat/stop polling disabled.
    }

    @Inject(
        method = {"render(Z)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$onRenderTailStop(boolean flag, CallbackInfo ci) {
        // Vendor LauncherLink stop polling disabled.
    }

    @ModifyExpressionValue(
        method = {"doAttack()Z", "handleBlockBreaking(Z)V"},
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/MinecraftClient;attackCooldown:I", opcode = 180),
        require = 2
    )
    private int zelesta$skipAttackDelay(int i) {
        NoDelay noDelay = NoDelay.get();
        return noDelay != null && noDelay.isEnabled() && noDelay.attack.getValue() ? 0 : i;
    }

    @WrapOperation(
        method = {"doAttack()Z"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;attackBlock(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;)Z"
        )}
    )
    private boolean zelesta$packetMineClick(ClientPlayerInteractionManager clientPlayerInteractionManager, BlockPos pos, Direction direction, Operation<Boolean> original) {
        FastBreak fastBreak = FastBreak.get();
        return fastBreak != null && fastBreak.mine(pos, direction, true) ? true : original.call(clientPlayerInteractionManager, pos, direction);
    }

    @WrapOperation(
        method = {"handleBlockBreaking(Z)V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;updateBlockBreakingProgress(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;)Z"
        )}
    )
    private boolean zelesta$packetMineHold(ClientPlayerInteractionManager clientPlayerInteractionManager, BlockPos pos, Direction direction, Operation<Boolean> original) {
        FastBreak fastBreak = FastBreak.get();
        return fastBreak != null && fastBreak.mine(pos, direction, false) ? false : original.call(clientPlayerInteractionManager, pos, direction);
    }

    @ModifyExpressionValue(
        method = {"handleInputEvents()V"},
        at = {@At(
            value = "FIELD",
            target = "Lnet/minecraft/client/MinecraftClient;itemUseCooldown:I"
        )},
        require = 1
    )
    private int zelesta$skipUseDelay(int i) {
        ClientPlayerEntity player = ((MinecraftClient)(Object)this).player;
        NoDelay noDelay = NoDelay.get();
        return player != null && noDelay != null && noDelay.skipsUseDelay(player) ? 0 : i;
    }

    @WrapOperation(
        method = {"handleInputEvents()V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/MinecraftClient;doItemUse()V"
        )}
    )
    private void zelesta$useAlongCamera(MinecraftClient client, Operation<Void> original) {
        ClientPlayerEntity player = client.player;
        if (player != null && FreeLookUtil.active && AttackAura.get().isEnabled()) {
            float yaw = player.getYaw();
            float pitch = player.getPitch();
            player.setYaw(FreeLookUtil.freeYaw);
            player.setPitch(FreeLookUtil.freePitch);
            client.gameRenderer.updateCrosshairTarget(1.0F);

            try {
                zelesta$preferLongRocket(client);
                original.call(client);
            } finally {
                player.setYaw(yaw);
                player.setPitch(pitch);
                client.gameRenderer.updateCrosshairTarget(1.0F);
            }
        } else {
            zelesta$preferLongRocket(client);
            original.call(client);
        }
    }

    @Unique
    private static void zelesta$preferLongRocket(MinecraftClient client) {
        if (client.player != null
            && client.world != null
            && client.interactionManager != null
            && !client.interactionManager.isBreakingBlock()
            && client.crosshairTarget != null
            && client.crosshairTarget.getType() == Type.MISS) {
            SuperFirework superFirework = SuperFirework.get();
            if (superFirework != null) {
                superFirework.selectLongerRocket();
            }
        }
    }

    @WrapOperation(
        method = {"handleInputEvents()V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;stopUsingItem(Lnet/minecraft/entity/player/PlayerEntity;)V"
        )}
    )
    private void zelesta$holdGappleUse(ClientPlayerInteractionManager clientPlayerInteractionManager, PlayerEntity player, Operation<Void> original) {
        if (!AutoGApple.get().isUsingGapple()) {
            original.call(clientPlayerInteractionManager, player);
        }
    }

    @ModifyExpressionValue(
        method = "handleInputEvents()V",
        require = 1,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;isUsingItem()Z", ordinal = 0)
    )
    private boolean zelesta$attackWhileUsing(boolean flag) {
        return flag && !MultiTask.keepsAttackInput();
    }

    @ModifyExpressionValue(
        method = {"handleBlockBreaking(Z)V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;isUsingItem()Z"
        )}
    )
    private boolean zelesta$breakWhileUsing(boolean flag) {
        return flag && !MultiTask.active();
    }

    @ModifyExpressionValue(
        method = {"doItemUse()V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;isBreakingBlock()Z"
        )}
    )
    private boolean zelesta$useWhileBreaking(boolean flag) {
        return flag && !MultiTask.active();
    }

    @WrapOperation(
        method = {"doItemUse()V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;interactBlock(Lnet/minecraft/client/network/ClientPlayerEntity;Lnet/minecraft/util/Hand;Lnet/minecraft/util/hit/BlockHitResult;)Lnet/minecraft/util/ActionResult;"
        )}
    )
    private ActionResult zelesta$skipBlockUse(
        ClientPlayerInteractionManager clientPlayerInteractionManager, ClientPlayerEntity player, Hand hand, BlockHitResult blockHitResult, Operation<ActionResult> original
    ) {
        NoInteract noInteract = NoInteract.get();
        return noInteract != null && noInteract.isEnabled()
            ? noInteract.interact(player, hand, blockHitResult, () -> original.call(clientPlayerInteractionManager, player, hand, blockHitResult))
            : original.call(clientPlayerInteractionManager, player, hand, blockHitResult);
    }

    @Inject(
        method = {"<init>(Lnet/minecraft/client/RunArgs;)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$onInitTail(RunArgs runArgs, CallbackInfo ci) {
        MinecraftClient thisValue = (MinecraftClient)(Object)this;
        if (thisValue.getWindow() != null) {
            long handle = thisValue.getWindow().getHandle();
            if (handle != 0L) {
                long glfwGetPrimaryMonitor = GLFW.glfwGetPrimaryMonitor();
                if (glfwGetPrimaryMonitor != 0L) {
                    GLFWVidMode glfwVidMode = GLFW.glfwGetVideoMode(glfwGetPrimaryMonitor);
                    if (glfwVidMode != null) {
                        int width = glfwVidMode.width();
                        int height = glfwVidMode.height();
                        int width2 = thisValue.getWindow().getWidth();
                        int height2 = thisValue.getWindow().getHeight();
                        int i = Math.max(0, (width - width2) / 2);
                        int i2 = Math.max(0, (height - height2) / 2);
                        GLFW.glfwSetWindowPos(handle, i, i2);
                    }
                }

                GLFW.glfwShowWindow(handle);
                GLFW.glfwFocusWindow(handle);
                DarkUtils.enableImmersiveDarkMode(handle);
            }
        }
    }

    @Inject(
        method = {"tick()V"},
        at = {@At("TAIL")}
    )
    private void publishClientTick(CallbackInfo ci) {
        MinecraftClient thisValue = (MinecraftClient)(Object)this;
        AutoReconnect.tickGlobal();
        if (!thisValue.isPaused()) {
            ClientPlayerEntity player = thisValue.player;
            ClientWorld world = thisValue.world;
            if (player != null && world != null) {
                Client.eventHandler().post(new EventTick());
            }
        }
    }

    @Inject(method = "getWindowTitle()Ljava/lang/String;", at = @At("RETURN"), cancellable = true)
    private void getWindowTitle(CallbackInfoReturnable<String> cir) {
        if (!Panic.isPanicActive()) {
            cir.setReturnValue("zelesta");
        }
    }
}
