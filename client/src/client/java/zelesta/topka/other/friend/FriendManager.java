package zelesta.topka.other.friend;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.other.config.ZelestaPaths;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@Environment(EnvType.CLIENT)
public class FriendManager {
    private static final Path PATH = ZelestaPaths.ROOT.resolve("friends.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Set<String> friends = new HashSet<>();

    public void init() {
        this.load();
        Client.eventHandler().subscribe(this);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.load();
    }

    public boolean add(String text) {
        boolean flag = this.friends.add(text.toLowerCase());
        if (flag) {
            this.save();
        }

        return flag;
    }

    public boolean remove(String text) {
        boolean flag = this.friends.remove(text.toLowerCase());
        if (flag) {
            this.save();
        }

        return flag;
    }

    public boolean isFriend(String text) {
        return this.friends.contains(text.toLowerCase());
    }

    public Set<String> getFriends() {
        return Collections.unmodifiableSet(this.friends);
    }

    private void save() {
        JsonArray jsonArray = new JsonArray();
        this.friends.forEach(jsonArray::add);

        try {
            Files.createDirectories(PATH.getParent());

            try (OutputStreamWriter outputStreamWriter = new OutputStreamWriter(new FileOutputStream(PATH.toFile()), StandardCharsets.UTF_8)) {
                GSON.toJson((JsonElement)jsonArray, outputStreamWriter);
            }
        } catch (IOException exception) {
            exception.printStackTrace();
        }
    }

    private void load() {
        if (Files.exists(PATH)) {
            try (InputStreamReader inputStreamReader = new InputStreamReader(new FileInputStream(PATH.toFile()), StandardCharsets.UTF_8)) {
                JsonArray jsonArray = JsonParser.parseReader(inputStreamReader).getAsJsonArray();
                this.friends.clear();
                jsonArray.forEach(jsonElement -> this.friends.add(jsonElement.getAsString().toLowerCase()));
            } catch (IOException exception) {
                exception.printStackTrace();
            }
        }
    }
}
