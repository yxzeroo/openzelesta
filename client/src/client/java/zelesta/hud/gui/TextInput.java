package zelesta.hud.gui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class TextInput {
    private final int maxLength;
    private String text = "";
    private int cursor;

    TextInput(int maxLength) {
        this.maxLength = maxLength;
    }

    String text() {
        return this.text;
    }

    int getCursor() {
        return this.cursor;
    }

    boolean empty() {
        return this.text.isEmpty();
    }

    void setter(String text2) {
        this.text = text2.length() > this.maxLength ? text2.substring(0, this.maxLength) : text2;
        this.cursor = this.text.length();
    }

    void clear() {
        this.setter("");
    }

    boolean insert(String text2) {
        StringBuilder builder = new StringBuilder();

        for (int i = 0; i < text2.length(); i++) {
            char c = text2.charAt(i);
            if (c >= ' ' && c != 127 && c != 167) {
                builder.append(c);
            }
        }

        int i2 = this.maxLength - this.text.length();
        if (!builder.isEmpty() && i2 > 0) {
            if (builder.length() > i2) {
                builder.setLength(i2);
            }

            this.text = this.text.substring(0, this.cursor) + builder + this.text.substring(this.cursor);
            this.cursor = this.cursor + builder.length();
            return true;
        } else {
            return false;
        }
    }

    boolean backspace(boolean flag) {
        if (this.cursor == 0) {
            return false;
        } else {
            int cursor = flag ? this.previousWordStart(this.cursor) : this.cursor - 1;
            this.text = this.text.substring(0, cursor) + this.text.substring(this.cursor);
            this.cursor = cursor;
            return true;
        }
    }

    boolean delete(boolean flag) {
        if (this.cursor >= this.text.length()) {
            return false;
        } else {
            int i = flag ? this.nextWordEnd(this.cursor) : this.cursor + 1;
            this.text = this.text.substring(0, this.cursor) + this.text.substring(i);
            return true;
        }
    }

    void left(boolean flag) {
        this.cursor = flag ? this.previousWordStart(this.cursor) : Math.max(0, this.cursor - 1);
    }

    void right(boolean flag) {
        this.cursor = flag ? this.nextWordEnd(this.cursor) : Math.min(this.text.length(), this.cursor + 1);
    }

    void home() {
        this.cursor = 0;
    }

    void end() {
        this.cursor = this.text.length();
    }

    private int previousWordStart(int i) {
        int i2 = i;

        while (i2 > 0 && this.text.charAt(i2 - 1) == ' ') {
            i2--;
        }

        while (i2 > 0 && this.text.charAt(i2 - 1) != ' ') {
            i2--;
        }

        return i2;
    }

    private int nextWordEnd(int i) {
        int i2 = i;

        while (i2 < this.text.length() && this.text.charAt(i2) == ' ') {
            i2++;
        }

        while (i2 < this.text.length() && this.text.charAt(i2) != ' ') {
            i2++;
        }

        return i2;
    }
}
