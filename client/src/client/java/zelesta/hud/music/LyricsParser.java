package zelesta.hud.music;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class LyricsParser {
    private static final long DEFAULT_LINE_MILLIS = 4500L;

    private LyricsParser() {
    }

    static List<NowPlaying.LyricLine> parse(String text) {
        if (text != null && !text.isBlank()) {
            List<ParsedLine> helpers = new ArrayList<>();
            ParsedLine helper = null;
            ParsedWord helper2 = null;
            boolean flag = false;
            boolean flag2 = false;
            int i = -1;
            int i2 = -1;
            int i3 = -1;

            for (String text2 : text.split("\n")) {
                String text3 = text2.stripTrailing();
                if (!text3.isBlank() && !text3.stripLeading().startsWith("#")) {
                    int i4 = text3.length() - text3.stripLeading().length();
                    if (i3 >= 0) {
                        if (i4 > i3) {
                            continue;
                        }

                        i3 = -1;
                    }

                    String text4 = text3.substring(i4);
                    if (i4 == 0 && !text4.startsWith("- ")) {
                        flag = text4.equals("lines:");
                        flag2 = false;
                        if (opensBlockScalar(text4)) {
                            i3 = 0;
                        }
                    } else if (flag) {
                        boolean flag3 = text4.startsWith("- ");
                        if (!flag3 || i >= 0 && i4 != i) {
                            if (flag3 && flag2 && helper != null && (i2 < 0 || i4 == i2)) {
                                i2 = i4;
                                helper2 = new ParsedWord();
                                helper.words.add(helper2);
                                text4 = text4.substring(2);
                                i4 += 2;
                            }
                        } else {
                            i = i4;
                            helper = new ParsedLine();
                            helpers.add(helper);
                            helper2 = null;
                            flag2 = false;
                            text4 = text4.substring(2);
                            i4 += 2;
                        }

                        if (helper != null) {
                            int i5 = text4.indexOf(58);
                            if (i5 > 0) {
                                String text5 = text4.substring(0, i5).trim();
                                String text6 = text4.substring(i5 + 1).trim();
                                if (opensBlockScalar(text4)) {
                                    i3 = i4;
                                } else {
                                    boolean flag4 = flag2 && helper2 != null && i4 >= i2 + 2;
                                    if (text5.equals("words")) {
                                        flag2 = true;
                                        helper2 = null;
                                    } else if (flag4) {
                                        setWordField(helper2, text5, text6);
                                    } else {
                                        setLineField(helper, text5, text6);
                                    }
                                }
                            }
                        }
                    }
                }
            }

            return toLyricLines(helpers);
        } else {
            return List.of();
        }
    }

    private static boolean opensBlockScalar(String text) {
        int i = text.indexOf(58);
        if (i <= 0) {
            return false;
        } else {
            String text2 = text.substring(i + 1).trim();
            return text2.startsWith("|") || text2.startsWith(">");
        }
    }

    private static void setLineField(ParsedLine helper, String text, String text2) {
        switch (text) {
            case "end_ms" -> helper.endMs = parseLong(text2);
            case "text" -> helper.text = unquote(text2);
            case "start_ms" -> helper.startMs = parseLong(text2);
        }
    }

    private static void setWordField(ParsedWord helper, String text, String text2) {
        switch (text) {
            case "end_ms" -> helper.endMs = parseLong(text2);
            case "text" -> helper.text = unquote(text2);
            case "start_ms" -> helper.startMs = parseLong(text2);
        }
    }

    private static long parseLong(String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException exception) {
            return -1L;
        }
    }

    private static String unquote(String text) {
        if (text.length() >= 2 && text.startsWith("'") && text.endsWith("'")) {
            return text.substring(1, text.length() - 1).replace("''", "'");
        } else {
            return text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")
                ? unescape(text.substring(1, text.length() - 1))
                : text;
        }
    }

    private static String unescape(String text) {
        StringBuilder builder = new StringBuilder(text.length());

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length()) {
                char c2 = text.charAt(++i);
                switch (c2) {
                    case 'n':
                        builder.append('\n');
                        break;
                    case 't':
                        builder.append('\t');
                        break;
                    case 'u':
                        if (i + 4 < text.length()) {
                            builder.append((char)Integer.parseInt(text.substring(i + 1, i + 5), 16));
                            i += 4;
                        }
                        break;
                    default:
                        builder.append(c2);
                }
            } else {
                builder.append(c);
            }
        }

        return builder.toString();
    }

    private static List<NowPlaying.LyricLine> toLyricLines(List<ParsedLine> helpers) {
        List<NowPlaying.LyricLine> line2s = new ArrayList<>(helpers.size());

        for (int i = 0; i < helpers.size(); i++) {
            ParsedLine helper = helpers.get(i);
            if (helper.startMs >= 0L) {
                long l = i + 1 < helpers.size() ? helpers.get(i + 1).startMs : -1L;
                long endMs = helper.endMs > helper.startMs ? helper.endMs : (l > helper.startMs ? l : helper.startMs + DEFAULT_LINE_MILLIS);
                String sanitizeLyricText = NowPlaying.sanitizeLyricText(helper.text);
                if (sanitizeLyricText.isEmpty()) {
                    line2s.add(new NowPlaying.LyricLine(helper.startMs, endMs, NowPlaying.cueLabel(helper.text), new String[0], true));
                } else {
                    line2s.add(toTimedLine(helper, endMs, sanitizeLyricText));
                }
            }
        }

        return line2s;
    }

    private static NowPlaying.LyricLine toTimedLine(ParsedLine helper, long endMs, String text) {
        List<ParsedWord> helper2s = new ArrayList<>(helper.words.size());

        for (ParsedWord word : helper.words) {
            if (word.startMs >= 0L && word.text != null && !word.text.isBlank()) {
                helper2s.add(word);
            }
        }

        if (helper2s.isEmpty()) {
            return new NowPlaying.LyricLine(helper.startMs, endMs, text, text.split("\\s+"), false);
        } else {
            int i = helper2s.size();
            String[] words = new String[i];
            long[] wordStartMs = new long[i];
            long[] wordEndMs = new long[i];

            for (int j = 0; j < i; j++) {
                ParsedWord helper2 = helper2s.get(j);
                long l = j + 1 < i ? helper2s.get(j + 1).startMs : endMs;
                words[j] = helper2.text.trim();
                wordStartMs[j] = helper2.startMs;
                wordEndMs[j] = helper2.endMs > helper2.startMs ? helper2.endMs : Math.max(helper2.startMs + 1L, l);
            }

            return new NowPlaying.LyricLine(helper.startMs, endMs, text, words, false, wordStartMs, wordEndMs);
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class ParsedLine {
        String text = "";
        long startMs = -1L;
        long endMs = -1L;
        final List<ParsedWord> words = new ArrayList<>();
    }

    @Environment(EnvType.CLIENT)
    private static final class ParsedWord {
        String text;
        long startMs = -1L;
        long endMs = -1L;
    }
}
