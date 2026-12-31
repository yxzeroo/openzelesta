package zelesta.topka.other.manager.event_impl;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.manager.events.Event;

@Environment(EnvType.CLIENT)
@Getter
@Setter
@AllArgsConstructor
public class TextReplaceEvent extends Event {
    private String text;

    public void replaceText(String text2, String text3) {
        if (this.text != null && !this.text.isEmpty() && text2 != null && !text2.isEmpty()) {
            if (this.text.toLowerCase().contains(text2.toLowerCase())) {
                this.text = this.text.replaceAll("(?ui)" + Pattern.quote(text2), Matcher.quoteReplacement(text3));
            }
        }
    }

    public void replaceName(String text2, String text3) {
        if (this.text != null && !this.text.isEmpty() && text2 != null && !text2.isEmpty() && text3 != null) {
            if (this.text.toLowerCase().contains(text2.toLowerCase())) {
                this.text = Pattern.compile("(?ui)(?:(?<=§[0-9a-fk-orx])|(?<![A-Za-z0-9_]))" + Pattern.quote(text2) + "(?![A-Za-z0-9_])")
                    .matcher(this.text)
                    .replaceAll(Matcher.quoteReplacement(text3));
            }
        }
    }

    public void replaceRegex(String text2, String text3) {
        if (this.text != null && !this.text.isEmpty()) {
            this.text = this.text.replaceAll(text2, text3);
        }
    }
}
