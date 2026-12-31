package zelesta.hud.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class FileChoiceSetting extends Setting<String> {
    private final Supplier<List<Path>> fileLister;

    public FileChoiceSetting(String text, Supplier<List<Path>> fileLister) {
        super(text, "");
        this.fileLister = fileLister;
    }

    public List<Path> logs() {
        return this.fileLister.get();
    }

    public Path isChecked() {
        List<Path> logs = this.logs();

        for (Path log : logs) {
            if (log.getFileName().toString().equals(this.get())) {
                return log;
            }
        }

        return logs.isEmpty() ? null : logs.getFirst();
    }

    protected String sanitize(String text) {
        return text == null ? "" : text;
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(this.get());
    }

    @Override
    public void fromJson(JsonElement jsonElement) {
        if (jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString()) {
            this.setter(jsonElement.getAsString());
        }
    }
}
