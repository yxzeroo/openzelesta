package zelesta.topka.features.command.impl;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.Identifier;
import org.joml.Vector2f;
import zelesta.engine.Client;
import zelesta.topka.features.command.Command;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class GpsCommand extends Command implements IMinecraft {
    private static final Identifier ARROW_TEXTURE = Identifier.of("client", "textures/arrow.png");
    private static final float ARROW_SIZE = 20.0F;
    private static final float ARROW_ORBIT_OFFSET = 30.0F;
    private Vector2f destination = null;

    public GpsCommand() {
        super("gps", ".gps <set|off> <x> <z>", "On-screen arrow pointing to coordinates");
        Client.eventHandler().subscribe(this);
    }

    @Override
    public void execute(String[] strings) {
        if (strings.length == 0) {
            this.printUsage();
        } else {
            switch (strings[0].toLowerCase()) {
                case "off" -> {
                    this.destination = null;
                    ChatUtil.addChatMessage("§7GPS reset");
                    return;
                }
                case "set" -> {
                    if (strings.length < 3) {
                        ChatUtil.addChatMessage("§7Usage: §f.gps set <x> <z>");
                        return;
                    }

                    try {
                        float floatValue = Float.parseFloat(strings[1]);
                        float floatValue2 = Float.parseFloat(strings[2]);
                        this.destination = new Vector2f(floatValue, floatValue2);
                        ChatUtil.addChatMessage("§aGPS §7→ §f" + (int)floatValue + "§7, §f" + (int)floatValue2);
                    } catch (NumberFormatException exception) {
                        ChatUtil.addChatMessage("§cError: invalid coordinates");
                    }

                    return;
                }
            }

            this.printUsage();
        }
    }

    @Override
    public List<String> getSuggestions(String text) {
        return List.of("set", "off").stream().filter(text2 -> text2.startsWith(text.toLowerCase())).toList();
    }

    @EventHandler(
        priority = -500
    )
    public void onDisplay(EventDisplay event) {
        if (mc.player != null && mc.world != null) {
            if (this.destination != null) {
                if (!mc.options.hudHidden) {
                    if (mc.options.getPerspective().equals(Perspective.FIRST_PERSON)) {
                        double d = this.destination.x + 0.5 - mc.player.getX();
                        double d2 = this.destination.y + 0.5 - mc.player.getZ();
                        int i = (int)Math.sqrt(d * d + d2 * d2);
                        float f = 2.0F;
                        float scaleFactor = mc.getWindow().getScaleFactor();
                        float f2 = f / scaleFactor;
                        int i2 = (int)(mc.getWindow().getScaledWidth() / f2);
                        int i3 = (int)(mc.getWindow().getScaledHeight() / f2);
                        float f3 = i2 / 2.0F;
                        float f4 = i3 / 2.0F - 90.0F;
                        float f5 = (float)(-(Math.atan2(d, d2) * (180.0 / Math.PI)));
                        float f6 = f5 - mc.gameRenderer.getCamera().getYaw();
                        float radians = (float)Math.toRadians(f6);
                        float f7 = f4 - ARROW_ORBIT_OFFSET;
                        float f8 = f7 + 10.0F - f4;
                        float f9 = f3 - f8 * (float)Math.sin(radians);
                        float f10 = f4 + f8 * (float)Math.cos(radians);
                        int i4 = ColorUtil.fade(1);
                        Client.get()
                            .render2D()
                            .getTexturePipeline()
                            .drawGlowTexture(
                                ARROW_TEXTURE,
                                f9 - 10.0F,
                                f10 - 10.0F,
                                20.0F,
                                20.0F,
                                0.0F,
                                0.0F,
                                1.0F,
                                1.0F,
                                new int[]{i4, i4, i4, i4},
                                new float[]{0.0F, 0.0F, 0.0F, 0.0F},
                                1.0F,
                                f6
                            );
                        Fonts.sf_regular.drawCentered(i + "m", f9, f10 + 10.0F + 4.0F, 6.0F, ColorUtil.getColor(255, 0.85F));
                    }
                }
            }
        }
    }

    private void printUsage() {
        ChatUtil.addChatMessage("§7.gps §fset §7<x> <z> §8| §7.gps §foff");
    }
}
