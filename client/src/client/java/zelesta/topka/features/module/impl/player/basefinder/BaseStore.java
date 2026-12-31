package zelesta.topka.features.module.impl.player.basefinder;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;

@Environment(EnvType.CLIENT)
public final class BaseStore {
    private static final int MAX_ENTRIES = 4000;
    private final Path path;

    public BaseStore(Path path2) {
        this.path = path2;
    }

    public List<Vec3d> load(String text) {
        List<Vec3d> vecs = new ArrayList<>();
        if (!Files.isRegularFile(this.path)) {
            return vecs;
        } else {
            try {
                for (String readAllLine : Files.readAllLines(this.path)) {
                    String[] strings = readAllLine.split("\\|");
                    if (strings.length == 4 && strings[0].equals(text)) {
                        try {
                            vecs.add(new Vec3d(Double.parseDouble(strings[1]), Double.parseDouble(strings[2]), Double.parseDouble(strings[3])));
                        } catch (NumberFormatException exception) {
                            continue;
                        }

                        if (vecs.size() >= MAX_ENTRIES) {
                            break;
                        }
                    }
                }
            } catch (IOException exception2) {
                System.err.println("[zelesta] Could not read " + this.path.getFileName() + ": " + exception2.getMessage());
            }

            return vecs;
        }
    }

    public void add(String text, Vec3d vec) {
        try {
            Files.createDirectories(this.path.getParent());
            Files.writeString(
                this.path, text + "|" + Math.round(vec.x) + "|" + Math.round(vec.y) + "|" + Math.round(vec.z) + System.lineSeparator(), StandardOpenOption.CREATE, StandardOpenOption.APPEND
            );
        } catch (IOException exception) {
            System.err.println("[zelesta] Could not write " + this.path.getFileName() + ": " + exception.getMessage());
        }
    }

    public void clear() {
        try {
            Files.deleteIfExists(this.path);
        } catch (IOException exception) {
            System.err.println("[zelesta] Could not clear " + this.path.getFileName() + ": " + exception.getMessage());
        }
    }
}
