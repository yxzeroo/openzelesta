package zelesta.launcher.ui;

import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javax.net.ssl.SSLHandshakeException;
import zelesta.launcher.core.Api;
import zelesta.launcher.core.BuildInfo;
import zelesta.launcher.core.DeviceId;
import zelesta.launcher.core.Dirs;
import zelesta.launcher.core.JvmGuard;
import zelesta.launcher.core.MicrosoftAuth;

final class Problems {
    private static final Pattern MISSING_DEPENDENCY = Pattern.compile(
        "Mod '([^']+)' \\([^)]+\\) [^\\n]*?requires [^\\n]*?mod '([^']+)'[^\\n]*?which is missing"
    );
    private static final Pattern VERSION_DEPENDENCY = Pattern.compile(
        "Mixin apply for mod ([\\w.-]+) failed|from mod ([\\w.-]+) failed injection check"
    );
    private static final Pattern INCOMPATIBLE_MODS = Pattern.compile("Mod '([^']+)' \\([^)]+\\) [^\\n]*?is incompatible with[^\\n]*?mod '([^']+)'");

    private Problems() {
    }

    static Problem from(App app, Exception exception, Runnable run) {
        if (exception instanceof Api.ApiException exception2) {
            return fromApi(app, exception2, run);
        } else if (exception instanceof JvmGuard.BlockedOptionsException) {
            return new Problem(
                Tone.ERROR,
                "M208,36H48A20,20,0,0,0,28,56v56c0,54.29,26.32,87.22,48.4,105.29,23.71,19.39,47.44,26,48.44,26.29a12.1,12.1,0,0,0,6.32,0c1-.28,24.73-6.9,48.44-26.29,22.08-18.07,48.4-51,48.4-105.29V56A20,20,0,0,0,208,36Zm-4,76c0,35.71-13.09,64.69-38.91,86.15A126.28,126.28,0,0,1,128,219.38a126.14,126.14,0,0,1-37.09-21.23C65.09,176.69,52,147.71,52,112V60H204ZM79.51,144.49a12,12,0,1,1,17-17L112,143l47.51-47.52a12,12,0,0,1,17,17l-56,56a12,12,0,0,1-17,0Z",
                app.text("Launcher started with debug flags", "Launcher uruchomiony z flagami debugowania"),
                app.text(
                    "Zelesta was started with a Java agent or debugger attached. This was reported to your account as a warning. Close it and start ZelestaLauncher.exe normally.",
                    "Zelesta uruchomiono z agentem Javy lub debuggerem. Zgłoszono to na Twoim koncie jako ostrzeżenie. Zamknij go i uruchom ZelestaLauncher.exe normalnie."
                ),
                List.of(),
                Outcome.FATAL
            );
        } else if (exception instanceof MicrosoftAuth.LoginException exception3) {
            List<Action> actions = List.of(new Action(app.text("Open Accounts", "Otwórz Konta"), null, () -> {
                if (app.mainView != null) {
                    app.mainView.openAccounts();
                }
            }));
            String text = exception3.getMessage() == null ? "" : exception3.getMessage();
            return switch (text) {
                case "GAME_NOT_OWNED" -> new Problem(
                    Tone.WARNING,
                    "M240.26,186.1,152.81,34.23h0a28.74,28.74,0,0,0-49.62,0L15.74,186.1a27.45,27.45,0,0,0,0,27.71A28.31,28.31,0,0,0,40.55,228h174.9a28.31,28.31,0,0,0,24.79-14.19A27.45,27.45,0,0,0,240.26,186.1Zm-20.8,15.7a4.46,4.46,0,0,1-4,2.2H40.55a4.46,4.46,0,0,1-4-2.2,3.56,3.56,0,0,1,0-3.73L124,46.2a4.77,4.77,0,0,1,8,0l87.44,151.87A3.56,3.56,0,0,1,219.46,201.8ZM116,136V104a12,12,0,0,1,24,0v32a12,12,0,0,1-24,0Zm28,40a16,16,0,1,1-16-16A16,16,0,0,1,144,176Z",
                    app.text("This Microsoft account doesn't own Minecraft", "To konto Microsoft nie ma Minecrafta"),
                    app.text(
                        "Sign in with the Microsoft account that purchased the game, or play offline instead.",
                        "Zaloguj się na konto Microsoft, na które kupiono grę, albo graj offline."
                    ),
                    actions,
                    Outcome.STAY
                );
                case "CANCELLED" -> new Problem(
                    Tone.INFO,
                    "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
                    app.text("Microsoft sign-in cancelled", "Anulowano logowanie Microsoft"),
                    app.text("You can try again any time from Accounts.", "Możesz spróbować ponownie w każdej chwili w Kontach."),
                    List.of(),
                    Outcome.STAY
                );
                case "ADULT_VERIFICATION_REQUIRED" -> new Problem(
                    Tone.WARNING,
                    "M240.26,186.1,152.81,34.23h0a28.74,28.74,0,0,0-49.62,0L15.74,186.1a27.45,27.45,0,0,0,0,27.71A28.31,28.31,0,0,0,40.55,228h174.9a28.31,28.31,0,0,0,24.79-14.19A27.45,27.45,0,0,0,240.26,186.1Zm-20.8,15.7a4.46,4.46,0,0,1-4,2.2H40.55a4.46,4.46,0,0,1-4-2.2,3.56,3.56,0,0,1,0-3.73L124,46.2a4.77,4.77,0,0,1,8,0l87.44,151.87A3.56,3.56,0,0,1,219.46,201.8ZM116,136V104a12,12,0,0,1,24,0v32a12,12,0,0,1-24,0Zm28,40a16,16,0,1,1-16-16A16,16,0,0,1,144,176Z",
                    app.text("Account needs age verification", "Konto wymaga weryfikacji wieku"),
                    app.text(
                        "Microsoft requires age verification for this account before it can sign in to games. Check account.microsoft.com.",
                        "Microsoft wymaga weryfikacji wieku dla tego konta, zanim będzie mogło logować się do gier. Sprawdź account.microsoft.com."
                    ),
                    actions,
                    Outcome.STAY
                );
                case "access_denied" -> new Problem(
                    Tone.INFO,
                    "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
                    app.text("Microsoft sign-in declined", "Odrzucono logowanie Microsoft"),
                    app.text(
                        "Sign-in was declined in the browser. Try again if that was a mistake.",
                        "Logowanie odrzucono w przeglądarce. Spróbuj ponownie, jeśli to pomyłka."
                    ),
                    List.of(),
                    Outcome.STAY
                );
                case "MICROSOFT_REAUTH_REQUIRED" -> new Problem(
                    Tone.WARNING,
                    "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
                    app.text("Sign in to Microsoft again", "Zaloguj się ponownie przez Microsoft"),
                    app.text(
                        "This account's saved sign-in has expired. Add it again from Accounts.",
                        "Zapisane logowanie tego konta wygasło. Dodaj je ponownie w Kontach."
                    ),
                    actions,
                    Outcome.STAY
                );
                case "CHILD_ACCOUNT_NEEDS_FAMILY" -> new Problem(
                    Tone.WARNING,
                    "M240.26,186.1,152.81,34.23h0a28.74,28.74,0,0,0-49.62,0L15.74,186.1a27.45,27.45,0,0,0,0,27.71A28.31,28.31,0,0,0,40.55,228h174.9a28.31,28.31,0,0,0,24.79-14.19A27.45,27.45,0,0,0,240.26,186.1Zm-20.8,15.7a4.46,4.46,0,0,1-4,2.2H40.55a4.46,4.46,0,0,1-4-2.2,3.56,3.56,0,0,1,0-3.73L124,46.2a4.77,4.77,0,0,1,8,0l87.44,151.87A3.56,3.56,0,0,1,219.46,201.8ZM116,136V104a12,12,0,0,1,24,0v32a12,12,0,0,1-24,0Zm28,40a16,16,0,1,1-16-16A16,16,0,0,1,144,176Z",
                    app.text("This account needs a family group", "To konto wymaga grupy rodzinnej"),
                    app.text(
                        "A parent needs to add this Microsoft account to a family group at account.microsoft.com before it can sign in to games.",
                        "Rodzic musi dodać to konto Microsoft do grupy rodzinnej na account.microsoft.com, zanim będzie mogło logować się do gier."
                    ),
                    actions,
                    Outcome.STAY
                );
                case "expired_token" -> new Problem(
                    Tone.WARNING,
                    "M128,20A108,108,0,1,0,236,128,108.12,108.12,0,0,0,128,20Zm0,192a84,84,0,1,1,84-84A84.09,84.09,0,0,1,128,212Zm68-84a12,12,0,0,1-12,12H128a12,12,0,0,1-12-12V72a12,12,0,0,1,24,0v44h44A12,12,0,0,1,196,128Z",
                    app.text("Microsoft sign-in timed out", "Czas na logowanie Microsoft minął"),
                    app.text("Sign-in took too long. Try again.", "Logowanie trwało za długo. Spróbuj ponownie."),
                    actions,
                    Outcome.STAY
                );
                case "NO_XBOX_ACCOUNT" -> new Problem(
                    Tone.WARNING,
                    "M240.26,186.1,152.81,34.23h0a28.74,28.74,0,0,0-49.62,0L15.74,186.1a27.45,27.45,0,0,0,0,27.71A28.31,28.31,0,0,0,40.55,228h174.9a28.31,28.31,0,0,0,24.79-14.19A27.45,27.45,0,0,0,240.26,186.1Zm-20.8,15.7a4.46,4.46,0,0,1-4,2.2H40.55a4.46,4.46,0,0,1-4-2.2,3.56,3.56,0,0,1,0-3.73L124,46.2a4.77,4.77,0,0,1,8,0l87.44,151.87A3.56,3.56,0,0,1,219.46,201.8ZM116,136V104a12,12,0,0,1,24,0v32a12,12,0,0,1-24,0Zm28,40a16,16,0,1,1-16-16A16,16,0,0,1,144,176Z",
                    app.text("No Xbox profile on this account", "Brak profilu Xbox na tym koncie"),
                    app.text(
                        "Create an Xbox profile for this Microsoft account at xbox.com, then try again.",
                        "Utwórz profil Xbox dla tego konta Microsoft na xbox.com, a potem spróbuj ponownie."
                    ),
                    actions,
                    Outcome.STAY
                );
                default -> new Problem(
                    Tone.WARNING,
                    "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
                    app.text("Your Microsoft sign-in needs attention", "Logowanie Microsoft wymaga uwagi"),
                    app.text(
                        "Microsoft answered " + text + ". Try again, or switch to offline play.",
                        "Microsoft odpowiedział " + text + ". Spróbuj ponownie albo przełącz się na grę offline."
                    ),
                    actions,
                    Outcome.STAY
                );
            };
        } else if (exception instanceof SecurityException) {
            return new Problem(
                Tone.WARNING,
                "M208,36H48A20,20,0,0,0,28,56v56c0,54.29,26.32,87.22,48.4,105.29,23.71,19.39,47.44,26,48.44,26.29a12.1,12.1,0,0,0,6.32,0c1-.28,24.73-6.9,48.44-26.29,22.08-18.07,48.4-51,48.4-105.29V56A20,20,0,0,0,208,36Zm-4,76c0,35.71-13.09,64.69-38.91,86.15A126.28,126.28,0,0,1,128,219.38a126.14,126.14,0,0,1-37.09-21.23C65.09,176.69,52,147.71,52,112V60H204ZM79.51,144.49a12,12,0,1,1,17-17L112,143l47.51-47.52a12,12,0,0,1,17,17l-56,56a12,12,0,0,1-17,0Z",
                app.text("A download failed its safety check", "Pobrany plik nie przeszedł weryfikacji"),
                app.text(
                    "A file did not match its checksum, so it was thrown away. Try again. If it keeps happening, your antivirus or network may be changing downloads.",
                    "Plik nie zgadzał się z sumą kontrolną, więc został odrzucony. Spróbuj ponownie. Jeśli to się powtarza, antywirus albo sieć może zmieniać pobierane pliki."
                ),
                withRetry(app, run, support(app)),
                Outcome.STAY
            );
        } else if (isNetworkError(exception)) {
            return new Problem(
                Tone.WARNING,
                "M216.88,207.93a12,12,0,1,1-17.76,16.14L147.78,167.6a56.06,56.06,0,0,0-52.71,7.1,12,12,0,0,1-14.14-19.4,79.35,79.35,0,0,1,41.92-15.12L103.51,118.9a104.18,104.18,0,0,0-40.06,19.55,12,12,0,0,1-14.9-18.81A128.46,128.46,0,0,1,85.61,99.21l-17.31-19a151.14,151.14,0,0,0-36.68,22.28A12,12,0,1,1,16.39,83.91a175.52,175.52,0,0,1,35-22.38L39.12,48.07A12,12,0,1,1,56.88,31.93ZM128,188a16,16,0,1,0,16,16A16,16,0,0,0,128,188Zm64.55-49.55a12,12,0,0,0,14.9-18.81A127.27,127.27,0,0,0,170,99.05a12,12,0,0,0-7.87,22.67A103.62,103.62,0,0,1,192.55,138.45Zm47.06-54.54A176.33,176.33,0,0,0,128,44c-3.94,0-7.93.13-11.86.39a12,12,0,1,0,1.59,24c3.4-.23,6.86-.34,10.27-.34a152.24,152.24,0,0,1,96.38,34.46,12,12,0,1,0,15.23-18.55Z",
                app.text("Can't reach Zelesta", "Brak połączenia z Zelesta"),
                app.text(
                    "Check your internet connection. A firewall, antivirus or VPN can also block the launcher.",
                    "Sprawdź połączenie z internetem. Launcher może też blokować zapora, antywirus albo VPN."
                ),
                withRetry(app, run),
                Outcome.STAY
            );
        } else {
            String text2 = exception.getMessage() == null ? "" : exception.getMessage();
            if (text2.contains("Native")) {
                return new Problem(
                    Tone.WARNING,
                    "M208,36H48A20,20,0,0,0,28,56v56c0,54.29,26.32,87.22,48.4,105.29,23.71,19.39,47.44,26,48.44,26.29a12.1,12.1,0,0,0,6.32,0c1-.28,24.73-6.9,48.44-26.29,22.08-18.07,48.4-51,48.4-105.29V56A20,20,0,0,0,208,36Zm-4,76c0,35.71-13.09,64.69-38.91,86.15A126.28,126.28,0,0,1,128,219.38a126.14,126.14,0,0,1-37.09-21.23C65.09,176.69,52,147.71,52,112V60H204ZM79.51,144.49a12,12,0,1,1,17-17L112,143l47.51-47.52a12,12,0,0,1,17,17l-56,56a12,12,0,0,1-17,0Z",
                    app.text("Security module unavailable", "Moduł zabezpieczeń niedostępny"),
                    app.text(
                        "The protection module for this release is not ready on the server yet. Wait a few minutes and try again.",
                        "Moduł ochrony dla tego wydania nie jest jeszcze gotowy na serwerze. Odczekaj kilka minut i spróbuj ponownie."
                    ),
                    withRetry(app, run, support(app)),
                    Outcome.STAY
                );
            } else if (exception instanceof IOException) {
                return new Problem(
                    Tone.WARNING,
                    "M244,56v48a12,12,0,0,1-12,12H184a12,12,0,1,1,0-24H201.1l-19-17.38c-.13-.12-.26-.24-.38-.37A76,76,0,1,0,127,204h1a75.53,75.53,0,0,0,52.15-20.72,12,12,0,0,1,16.49,17.45A99.45,99.45,0,0,1,128,228h-1.37A100,100,0,1,1,198.51,57.06L220,76.72V56a12,12,0,0,1,24,0Z",
                    app.text("Game files could not be prepared", "Nie udało się przygotować plików gry"),
                    app.text(
                        "A download or file write failed: " + text2 + ". Free some disk space, check your connection and try again.",
                        "Pobieranie albo zapis pliku nie powiódł się: "
                            + text2
                            + ". Zwolnij miejsce na dysku, sprawdź połączenie i spróbuj ponownie."
                    ),
                    withRetry(app, run, openLogs(app)),
                    Outcome.STAY
                );
            } else {
                StackTraceElement[] stackTrace = exception.getStackTrace();
                String text3;
                if (stackTrace.length > 0) {
                    text3 = stackTrace[0].getClassName().substring(stackTrace[0].getClassName().lastIndexOf(46) + 1);
                    text3 = " (" + text3 + ":" + stackTrace[0].getLineNumber() + ")";
                } else {
                    text3 = "";
                }

                String text5 = text3;
                return new Problem(
                    Tone.ERROR,
                    "M240.26,186.1,152.81,34.23h0a28.74,28.74,0,0,0-49.62,0L15.74,186.1a27.45,27.45,0,0,0,0,27.71A28.31,28.31,0,0,0,40.55,228h174.9a28.31,28.31,0,0,0,24.79-14.19A27.45,27.45,0,0,0,240.26,186.1Zm-20.8,15.7a4.46,4.46,0,0,1-4,2.2H40.55a4.46,4.46,0,0,1-4-2.2,3.56,3.56,0,0,1,0-3.73L124,46.2a4.77,4.77,0,0,1,8,0l87.44,151.87A3.56,3.56,0,0,1,219.46,201.8ZM116,136V104a12,12,0,0,1,24,0v32a12,12,0,0,1-24,0Zm28,40a16,16,0,1,1-16-16A16,16,0,0,1,144,176Z",
                    app.text("Something went wrong", "Coś poszło nie tak"),
                    exception.getClass().getSimpleName() + text5 + (text2.isEmpty() ? "" : ": " + text2),
                    withRetry(app, run, support(app)),
                    Outcome.STAY
                );
            }
        }
    }

    private static Problem fromApi(App app, Api.ApiException exception, Runnable run) {
        String text = exception.code == null ? "" : exception.code;
        switch (text) {
            case "INVALID_CREDENTIALS" -> {
                return new Problem(
                    Tone.WARNING,
                    "M208,76H180V56A52,52,0,0,0,76,56V76H48A20,20,0,0,0,28,96V208a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V96A20,20,0,0,0,208,76ZM100,56a28,28,0,0,1,56,0V76H100ZM204,204H52V100H204Z",
                    app.text("Wrong username or password", "Zły login lub hasło"),
                    app.text(
                        "Check both and try again. Passwords are case sensitive.",
                        "Sprawdź oba pola i spróbuj ponownie. Wielkość liter w haśle ma znaczenie."
                    ),
                    List.of(new Action(app.text("Reset password", "Resetuj hasło"), null, () -> {
                        app.openUrl(BuildInfo.WEBSITE + "/forgot-password");
                    })),
                    Outcome.STAY
                );
            }
            case "INVALID_JSON", "VALIDATION_ERROR" -> {
                return new Problem(
                    Tone.WARNING,
                    "M240.26,186.1,152.81,34.23h0a28.74,28.74,0,0,0-49.62,0L15.74,186.1a27.45,27.45,0,0,0,0,27.71A28.31,28.31,0,0,0,40.55,228h174.9a28.31,28.31,0,0,0,24.79-14.19A27.45,27.45,0,0,0,240.26,186.1Zm-20.8,15.7a4.46,4.46,0,0,1-4,2.2H40.55a4.46,4.46,0,0,1-4-2.2,3.56,3.56,0,0,1,0-3.73L124,46.2a4.77,4.77,0,0,1,8,0l87.44,151.87A3.56,3.56,0,0,1,219.46,201.8ZM116,136V104a12,12,0,0,1,24,0v32a12,12,0,0,1-24,0Zm28,40a16,16,0,1,1-16-16A16,16,0,0,1,144,176Z",
                    app.text("Check your sign-in details", "Sprawdź dane logowania"),
                    app.text(
                        "The username or password has a format the server does not accept.",
                        "Login albo hasło ma format, którego serwer nie przyjmuje."
                    ),
                    List.of(),
                    Outcome.STAY
                );
            }
            case "RATE_LIMITED" -> {
                return new Problem(
                    Tone.WARNING,
                    "M128,20A108,108,0,1,0,236,128,108.12,108.12,0,0,0,128,20Zm0,192a84,84,0,1,1,84-84A84.09,84.09,0,0,1,128,212Zm68-84a12,12,0,0,1-12,12H128a12,12,0,0,1-12-12V72a12,12,0,0,1,24,0v44h44A12,12,0,0,1,196,128Z",
                    app.text("Too many attempts", "Za dużo prób"),
                    app.text(
                        "Sign-in is paused for 15 minutes to protect your account. Try again after that.",
                        "Logowanie jest wstrzymane na 15 minut, żeby chronić konto. Spróbuj ponownie później."
                    ),
                    List.of(),
                    Outcome.STAY
                );
            }
            case "ANONYMOUS_PROXY_DISALLOWED" -> {
                return new Problem(
                    Tone.WARNING,
                    "M208,36H48A20,20,0,0,0,28,56v56c0,54.29,26.32,87.22,48.4,105.29,23.71,19.39,47.44,26,48.44,26.29a12.1,12.1,0,0,0,6.32,0c1-.28,24.73-6.9,48.44-26.29,22.08-18.07,48.4-51,48.4-105.29V56A20,20,0,0,0,208,36Zm-4,76c0,35.71-13.09,64.69-38.91,86.15A126.28,126.28,0,0,1,128,219.38a126.14,126.14,0,0,1-37.09-21.23C65.09,176.69,52,147.71,52,112V60H204ZM79.51,144.49a12,12,0,1,1,17-17L112,143l47.51-47.52a12,12,0,0,1,17,17l-56,56a12,12,0,0,1-17,0Z",
                    app.text("Turn off your VPN or proxy", "Wyłącz VPN lub proxy"),
                    app.text(
                        "Signing in is blocked from VPNs, proxies and hosting networks. Disconnect it and try again.",
                        "Logowanie jest zablokowane z VPN, proxy i sieci hostingowych. Rozłącz je i spróbuj ponownie."
                    ),
                    withRetry(app, run),
                    Outcome.STAY
                );
            }
            case "DEVICE_MISMATCH" -> {
                String text2 = exception.text("warningCount");
                return new Problem(
                    Tone.ERROR,
                    "M208,36H48A28,28,0,0,0,20,64V172a28,28,0,0,0,28,28h68v12H96a12,12,0,0,0,0,24h64a12,12,0,0,0,0-24H140V200h68a28,28,0,0,0,28-28V64A28,28,0,0,0,208,36ZM48,60H208a4,4,0,0,1,4,4v72H44V64A4,4,0,0,1,48,60ZM208,176H48a4,4,0,0,1-4-4V160H212v12A4,4,0,0,1,208,176Z",
                    app.text(
                    "This account is linked to another computer", "To konto jest przypisane do innego komputera"
                ),
                    app.text(
                        "Each license works on one PC. Ask staff on Discord to reset your device, and send them the device ID below."
                    + (text2.isBlank()
                    ? ""
                    : " Warning " + text2 + " of 3: more sign-ins from new PCs suspend the account."),
                        "Każda licencja działa na jednym komputerze. Poproś administrację na Discordzie o reset urządzenia i wyślij im poniższe ID."
                            + (text2.isBlank()
                    ? ""
                    : " Ostrzeżenie " + text2 + " z 3: kolejne logowania z nowych komputerów zawieszą konto.")
                    ),
                    List.of(copyDeviceId(app), support(app)),
                    Outcome.STAY
                );
            }
            case "DEVICE_RESET" -> {
                return new Problem(
                    Tone.INFO,
                    "M208,36H48A28,28,0,0,0,20,64V172a28,28,0,0,0,28,28h68v12H96a12,12,0,0,0,0,24h64a12,12,0,0,0,0-24H140V200h68a28,28,0,0,0,28-28V64A28,28,0,0,0,208,36ZM48,60H208a4,4,0,0,1,4,4v72H44V64A4,4,0,0,1,48,60ZM208,176H48a4,4,0,0,1-4-4V160H212v12A4,4,0,0,1,208,176Z",
                    app.text("Your device was reset", "Urządzenie zostało zresetowane"),
                    app.text(
                        "Staff reset the computer linked to your license. Sign in again to link this one.",
                        "Administracja zresetowała komputer przypisany do licencji. Zaloguj się ponownie, aby przypisać ten."
                    ),
                    List.of(),
                    Outcome.SIGN_OUT
                );
            }
            case "INSTALLER_MISMATCH" -> {
                return new Problem(
                    Tone.ERROR,
                    "M196,76a16,16,0,1,1-16-16A16,16,0,0,1,196,76Zm48,22.74A84.3,84.3,0,0,1,160.11,180H160a83.52,83.52,0,0,1-23.65-3.38l-7.86,7.87A12,12,0,0,1,120,188H108v12a12,12,0,0,1-12,12H84v12a12,12,0,0,1-12,12H40a20,20,0,0,1-20-20V187.31a19.86,19.86,0,0,1,5.86-14.14l53.52-53.52A84,84,0,1,1,244,98.74ZM202.43,53.57A59.48,59.48,0,0,0,158,36c-32,1-58,27.89-58,59.89a59.69,59.69,0,0,0,4.2,22.19,12,12,0,0,1-2.55,13.21L44,189v23H60V200a12,12,0,0,1,12-12H84V176a12,12,0,0,1,12-12h19l9.65-9.65a12,12,0,0,1,13.22-2.55A59.58,59.58,0,0,0,160,156h.08c32,0,58.87-26.07,59.890-58A59.550,59.550,0,0,0,202.43,53.57Z",
                    app.text("This launcher belongs to another account", "Ten launcher należy do innego konta"),
                    app.text(
                        "Every Launcher.exe is made for one account. Download your own copy from your dashboard.",
                        "Każdy Launcher.exe jest tworzony dla jednego konta. Pobierz własną kopię z panelu konta."
                    ),
                    List.of(dashboard(app, app.text("Open dashboard", "Otwórz panel"))),
                    Outcome.FATAL
                );
            }
            case "ACCOUNT_SUSPENDED" -> {
                String text6 = exception.text("reason");
                String text7 = exception.text("warningCount");
                String text8 = !text6.isBlank()
                    ? app.text("Reason: " + text6 + ". ", "Powód: " + text6 + ". ")
                    : (
                        !text7.isBlank()
                            ? app.text(
                                "Your account reached " + text7 + " security warnings. ",
                                "Konto osiągnęło " + text7 + " ostrzeżenia bezpieczeństwa. "
                            )
                            : ""
                    );
                return new Problem(
                    Tone.ERROR,
                    "M128,20A108,108,0,1,0,236,128,108.12,108.12,0,0,0,128,20Zm84,108a83.6,83.6,0,0,1-16.75,50.28L77.72,60.75A84,84,0,0,1,212,128ZM44,128A83.6,83.6,0,0,1,60.75,77.72L178.28,195.25A84,84,0,0,1,44,128Z",
                    app.text("Account suspended", "Konto zawieszone"),
                    text8
                        + app.text(
                            "You can't play while it is suspended. If you think this is a mistake, open a ticket on Discord.",
                            "Nie możesz grać, dopóki jest zawieszone. Jeśli to pomyłka, otwórz zgłoszenie na Discordzie."
                        ),
                    List.of(support(app)),
                    Outcome.SIGN_OUT
                );
            }
            case "SUBSCRIPTION_EXPIRED", "EXPIRED" -> {
                return planEnded(app, Outcome.SIGN_OUT);
            }
            case "PREORDER_WAIT" -> {
                return new Problem(
                    Tone.INFO,
                    "M128,20A108,108,0,1,0,236,128,108.12,108.12,0,0,0,128,20Zm0,192a84,84,0,1,1,84-84A84.09,84.09,0,0,1,128,212Zm68-84a12,12,0,0,1-12,12H128a12,12,0,0,1-12-12V72a12,12,0,0,1,24,0v44h44A12,12,0,0,1,196,128Z",
                    app.text("Zelesta isn't out yet", "Zelesta jeszcze nie wyszła"),
                    app.text(
                        "Your plan is ready. The launcher unlocks on release day, and your plan time starts counting then.",
                        "Twój plan jest gotowy. Launcher odblokuje się w dniu premiery i wtedy zacznie się odliczanie planu."
                    ),
                    List.of(
                        new Action(
                            app.text("Release news on Discord", "Ogłoszenia na Discordzie"),
                            null,
                            () -> app.openUrl("https://discord.gg/SBhNesHcrM")
                        )
                    ),
                    Outcome.SIGN_OUT
                );
            }
            case "BETA_ACCESS_REQUIRED" -> {
                return new Problem(
                    Tone.INFO,
                    "M208,76H180V56A52,52,0,0,0,76,56V76H48A20,20,0,0,0,28,96V208a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V96A20,20,0,0,0,208,76ZM100,56a28,28,0,0,1,56,0V76H100ZM204,204H52V100H204Z",
                    app.text("Beta is for testers", "Beta jest dla testerów"),
                    app.text(
                        "The beta channel needs a Beta or Admin role. Your launcher will use the stable release.",
                        "Kanał beta wymaga roli Beta lub Admin. Launcher użyje stabilnego wydania."
                    ),
                    withRetry(app, run),
                    Outcome.STAY
                );
            }
            case "UNAUTHORIZED", "SESSION_REVOKED" -> {
                return new Problem(
                    Tone.INFO,
                    "M208,76H180V56A52,52,0,0,0,76,56V76H48A20,20,0,0,0,28,96V208a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V96A20,20,0,0,0,208,76ZM100,56a28,28,0,0,1,56,0V76H100ZM204,204H52V100H204Z",
                    app.text("You were signed out", "Wylogowano Cię"),
                    app.text(
                        "Your session ended. This happens after a password change or when you sign in somewhere else. Sign in again.",
                        "Sesja wygasła. Dzieje się tak po zmianie hasła albo zalogowaniu w innym miejscu. Zaloguj się ponownie."
                    ),
                    List.of(),
                    Outcome.SIGN_OUT
                );
            }
            case "MAINTENANCE", "SYSTEM_LOCKDOWN_ACTIVE" -> {
                String text9 = exception.text("message");
                return new Problem(
                    Tone.INFO,
                    "M230.47,67.5a12,12,0,0,0-19.26-4.32L172.43,99l-12.68-2.72L157,83.57l35.79-38.78a12,12,0,0,0-4.32-19.26A76.07,76.07,0,0,0,88.41,121.64L30.92,174.18a4.68,4.68,0,0,0-.39.38,36,36,0,0,0,50.91,50.91l.38-.39,52.54-57.49A76.05,76.05,0,0,0,230.47,67.5ZM160,148a51.5,51.5,0,0,1-23.35-5.52,12,12,0,0,0-14.26,2.62L64.31,208.66a12,12,0,0,1-17-17l63.55-58.07a12,12,0,0,0,2.62-14.26A51.5,51.5,0,0,1,108,96a52.06,52.06,0,0,1,52-52h.89L135.17,71.87a12,12,0,0,0-2.91,10.65l5.66,26.35a12,12,0,0,0,9.21,9.21l26.35,5.66a12,12,0,0,0,10.65-2.91L212,95.12c0,.3,0,.59,0,.89A52.06,52.06,0,0,1,160,148Z",
                    app.text("Zelesta is under maintenance", "Przerwa techniczna"),
                    (text9.isBlank() ? "" : text9 + " ")
                        + app.text(
                            "Playing is paused while we update things. Check Discord for when it is back.",
                            "Granie jest wstrzymane na czas aktualizacji. Sprawdź Discorda, kiedy wróci."
                        ),
                    List.of(
                        new Action(
                            app.text("Status on Discord", "Status na Discordzie"), null, () -> app.openUrl("https://discord.gg/SBhNesHcrM")
                        )
                    ),
                    Outcome.SIGN_OUT
                );
            }
            case "RELEASE_OUTDATED_FORCE_UPDATE", "RELEASE_EPOCH_REQUIRED", "RELEASE_EPOCH_INVALID" -> {
                return new Problem(
                    Tone.WARNING,
                    "M244,56v48a12,12,0,0,1-12,12H184a12,12,0,1,1,0-24H201.1l-19-17.38c-.13-.12-.26-.24-.38-.37A76,76,0,1,0,127,204h1a75.53,75.53,0,0,0,52.15-20.72,12,12,0,0,1,16.49,17.45A99.45,99.45,0,0,1,128,228h-1.37A100,100,0,1,1,198.51,57.06L220,76.72V56a12,12,0,0,1,24,0Z",
                    app.text("Update required", "Wymagana aktualizacja"),
                    app.text(
                        "This launcher is too old to start the game. Download the new version from your dashboard.",
                        "Ten launcher jest za stary, żeby uruchomić grę. Pobierz nową wersję z panelu konta."
                    ),
                    List.of(dashboard(app, app.text("Download update", "Pobierz aktualizację"))),
                    Outcome.FATAL
                );
            }
            case "LAUNCH_RETRY_LIMIT" -> {
                return new Problem(
                    Tone.WARNING,
                    "M128,20A108,108,0,1,0,236,128,108.12,108.12,0,0,0,128,20Zm0,192a84,84,0,1,1,84-84A84.09,84.09,0,0,1,128,212Zm68-84a12,12,0,0,1-12,12H128a12,12,0,0,1-12-12V72a12,12,0,0,1,24,0v44h44A12,12,0,0,1,196,128Z",
                    app.text("Too many launches", "Za dużo uruchomień"),
                    app.text(
                        "The game was started many times without loading. Try again within an hour, and tell us on Discord if it keeps crashing.",
                        "Gra była uruchamiana wiele razy bez wczytania. Spróbuj ponownie w ciągu godziny, a jeśli dalej się wysypuje, napisz na Discordzie."
                    ),
                    List.of(support(app)),
                    Outcome.STAY
                );
            }
            case "HEALTH_PROOF_REQUIRED" -> {
                return new Problem(
                    Tone.ERROR,
                    "M208,36H48A20,20,0,0,0,28,56v56c0,54.29,26.32,87.22,48.4,105.29,23.71,19.39,47.44,26,48.44,26.29a12.1,12.1,0,0,0,6.32,0c1-.28,24.73-6.9,48.44-26.29,22.08-18.07,48.4-51,48.4-105.29V56A20,20,0,0,0,208,36Zm-4,76c0,35.71-13.09,64.69-38.91,86.15A126.28,126.28,0,0,1,128,219.38a126.14,126.14,0,0,1-37.09-21.23C65.09,176.69,52,147.71,52,112V60H204ZM79.51,144.49a12,12,0,1,1,17-17L112,143l47.51-47.52a12,12,0,0,1,17,17l-56,56a12,12,0,0,1-17,0Z",
                    app.text("Security check failed", "Kontrola bezpieczeństwa nieudana"),
                    app.text(
                        "The game did not answer the launcher's security check. Close the game, restart the launcher and launch again.",
                        "Gra nie odpowiedziała na kontrolę bezpieczeństwa launchera. Zamknij grę, uruchom launcher ponownie i odpal grę."
                    ),
                    List.of(support(app)),
                    Outcome.STAY
                );
            }
            default -> {
            }
        }

        if (exception.status == 401) {
            return new Problem(
                Tone.INFO,
                "M208,76H180V56A52,52,0,0,0,76,56V76H48A20,20,0,0,0,28,96V208a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V96A20,20,0,0,0,208,76ZM100,56a28,28,0,0,1,56,0V76H100ZM204,204H52V100H204Z",
                app.text("You were signed out", "Wylogowano Cię"),
                app.text("Your session ended. Sign in again.", "Sesja wygasła. Zaloguj się ponownie."),
                List.of(),
                Outcome.SIGN_OUT
            );
        }

        if (exception.status >= 500) {
            return new Problem(
                Tone.WARNING,
                "M240.26,186.1,152.81,34.23h0a28.74,28.74,0,0,0-49.62,0L15.74,186.1a27.45,27.45,0,0,0,0,27.71A28.31,28.31,0,0,0,40.55,228h174.9a28.31,28.31,0,0,0,24.79-14.19A27.45,27.45,0,0,0,240.26,186.1Zm-20.8,15.7a4.46,4.46,0,0,1-4,2.2H40.55a4.46,4.46,0,0,1-4-2.2,3.56,3.56,0,0,1,0-3.73L124,46.2a4.77,4.77,0,0,1,8,0l87.44,151.87A3.56,3.56,0,0,1,219.46,201.8ZM116,136V104a12,12,0,0,1,24,0v32a12,12,0,0,1-24,0Zm28,40a16,16,0,1,1-16-16A16,16,0,0,1,144,176Z",
                app.text("Zelesta servers are having trouble", "Serwery Zelesta mają problem"),
                app.text(
                    "This is on our side. Try again in a few minutes.",
                    "To problem po naszej stronie. Spróbuj ponownie za kilka minut."
                ),
                withRetry(app, run, support(app)),
                Outcome.STAY
            );
        }

        return new Problem(
            Tone.ERROR,
            "M240.26,186.1,152.81,34.23h0a28.74,28.74,0,0,0-49.62,0L15.74,186.1a27.45,27.45,0,0,0,0,27.71A28.31,28.31,0,0,0,40.55,228h174.9a28.31,28.31,0,0,0,24.79-14.19A27.45,27.45,0,0,0,240.26,186.1Zm-20.8,15.7a4.46,4.46,0,0,1-4,2.2H40.55a4.46,4.46,0,0,1-4-2.2,3.56,3.56,0,0,1,0-3.73L124,46.2a4.77,4.77,0,0,1,8,0l87.44,151.87A3.56,3.56,0,0,1,219.46,201.8ZM116,136V104a12,12,0,0,1,24,0v32a12,12,0,0,1-24,0Zm28,40a16,16,0,1,1-16-16A16,16,0,0,1,144,176Z",
            app.text("Request refused", "Żądanie odrzucone"),
            app.text("The server answered " + exception.status + " " + text + ". If this keeps happening, send this code to support.", "Serwer odpowiedział " + exception.status + " " + text + ". Jeśli to się powtarza, wyślij ten kod do pomocy."),
            withRetry(app, run, support(app)),
            Outcome.STAY
        );
    }

    static Problem planEnded(App app, Outcome outcome) {
        return new Problem(
            Tone.WARNING,
            "M128,20A108,108,0,1,0,236,128,108.12,108.12,0,0,0,128,20Zm0,192a84,84,0,1,1,84-84A84.09,84.09,0,0,1,128,212Zm68-84a12,12,0,0,1-12,12H128a12,12,0,0,1-12-12V72a12,12,0,0,1,24,0v44h44A12,12,0,0,1,196,128Z",
            app.text("Your plan has ended", "Twój plan wygasł"),
            app.text(
                "Renew it on the website with a new key, then sign in again.", "Odnów go na stronie nowym kluczem i zaloguj się ponownie."
            ),
            List.of(dashboard(app, app.text("Renew plan", "Odnów plan"))),
            outcome
        );
    }

    static Problem installerBlocked(App app) {
        return new Problem(
            Tone.ERROR,
            "M196,76a16,16,0,1,1-16-16A16,16,0,0,1,196,76Zm48,22.74A84.3,84.3,0,0,1,160.11,180H160a83.52,83.52,0,0,1-23.65-3.38l-7.86,7.87A12,12,0,0,1,120,188H108v12a12,12,0,0,1-12,12H84v12a12,12,0,0,1-12,12H40a20,20,0,0,1-20-20V187.31a19.86,19.86,0,0,1,5.86-14.14l53.52-53.52A84,84,0,1,1,244,98.74ZM202.43,53.57A59.48,59.48,0,0,0,158,36c-32,1-58,27.89-58,59.89a59.69,59.69,0,0,0,4.2,22.19,12,12,0,0,1-2.55,13.21L44,189v23H60V200a12,12,0,0,1,12-12H84V176a12,12,0,0,1,12-12h19l9.65-9.65a12,12,0,0,1,13.22-2.55A59.58,59.58,0,0,0,160,156h.08c32,0,58.87-26.07,59.890-58A59.550,59.550,0,0,0,202.43,53.57Z",
            app.text("This launcher was blocked on this computer", "Ten launcher został zablokowany na tym komputerze"),
            app.text(
                "This copy of Launcher.exe belongs to another account. Download your own from your dashboard.",
                "Ta kopia Launcher.exe należy do innego konta. Pobierz własną z panelu konta."
            ),
            List.of(dashboard(app, app.text("Open dashboard", "Otwórz panel"))),
            Outcome.FATAL
        );
    }

    static Problem crash(App app, int i, String text, Runnable run, Runnable run2) {
        String text2 = text.toLowerCase(Locale.ROOT);
        List<Action> actions = new ArrayList<>();
        String title;
        String body;
        if (!text2.contains("outofmemoryerror") && !text2.contains("java heap space")) {
            Matcher matcher;
            if ((matcher = MISSING_DEPENDENCY.matcher(text)).find()) {
                title = app.text("A mod is missing something it needs", "Modowi brakuje zależności");
                String text3 = matcher.group(1);
                String text4 = matcher.group(2);
                text3 = "'" + text3 + "' needs '" + text4 + "'. Install it from Mods, or turn " + matcher.group(1) + " off.";
                text4 = matcher.group(1);
                body = app.text(text3, "'" + text4 + "' wymaga '" + matcher.group(2) + "'. Zainstaluj go w Modach albo wyłącz " + matcher.group(1) + ".");
                actions.add(new Action(app.text("Open mods", "Otwórz mody"), null, run2));
            } else if ((matcher = INCOMPATIBLE_MODS.matcher(text)).find()) {
                title = app.text("Two mods don't work together", "Dwa mody się wykluczają");
                String text12 = matcher.group(1);
                text12 = "'" + text12 + "' is incompatible with '" + matcher.group(2) + "'. Turn one of them off in Mods.";
                body = app.text(text12, "'" + matcher.group(1) + "' nie działa z '" + matcher.group(2) + "'. Wyłącz jeden z nich w Modach.");
                actions.add(new Action(app.text("Open mods", "Otwórz mody"), null, run2));
            } else if (!(matcher = VERSION_DEPENDENCY.matcher(text)).find()
                && !text2.contains("mixinapplyerror")
                && !text2.contains("incompatible mods found")) {
                if (!text2.contains("pixel format not accelerated")
                    && !text2.contains("glfw error 65542")
                    && !text2.contains("glfw error 65543")
                    && !text2.contains("does not appear to support opengl")
                    && (
                        !text2.contains("exception_access_violation")
                            || !text2.contains("ig9icd")
                                && !text2.contains("atio6axx")
                                && !text2.contains("nvoglv")
                                && !text2.contains("igxelpicd")
                    )) {
                    if (!text2.contains("classnotfoundexception: net.fabricmc") && !text2.contains("could not find or load main class")) {
                        title = app.text("Minecraft closed unexpectedly", "Minecraft zamknął się niespodziewanie");
                        body = app.text(
                            "It stopped with exit code " + i + ". The game log usually says why. Send it to support if you need help.",
                            "Zatrzymał się z kodem "
                                + i
                                + ". Log gry zwykle mówi dlaczego. Wyślij go do pomocy, jeśli potrzebujesz wsparcia."
                        );
                    } else {
                        title = app.text("Game files are incomplete", "Pliki gry są niekompletne");
                        body = app.text(
                            "Some Fabric files are missing. Launch again and the launcher will repair them.",
                            "Brakuje części plików Fabric. Uruchom ponownie, a launcher je naprawi."
                        );
                    }
                } else {
                    title = app.text("Graphics driver problem", "Problem ze sterownikiem grafiki");
                    body = app.text(
                        "Minecraft could not start OpenGL. Update your graphics driver from NVIDIA, AMD or Intel, then launch again.",
                        "Minecraft nie mógł uruchomić OpenGL. Zaktualizuj sterownik karty graficznej (NVIDIA, AMD lub Intel) i uruchom ponownie."
                    );
                }
            } else {
                String text18 = matcher.find(0) && matcher.groupCount() > 0 ? (matcher.group(1) != null ? matcher.group(1) : matcher.group(2)) : null;
                title = app.text("A mod failed to load", "Mod nie wczytał się");
                body = text18 != null
                    ? app.text(
                        "'" + text18 + "' crashed while loading. Update it or turn it off in Mods.",
                        "'" + text18 + "' wysypał się przy wczytywaniu. Zaktualizuj go albo wyłącz w Modach."
                    )
                    : app.text(
                        "One of your mods crashed while loading. Turn off recently added mods in Mods and try again.",
                        "Jeden z modów wysypał się przy wczytywaniu. Wyłącz ostatnio dodane mody i spróbuj ponownie."
                    );
                actions.add(new Action(app.text("Open mods", "Otwórz mody"), null, run2));
            }
        } else {
            title = app.text("Minecraft ran out of memory", "Minecraftowi zabrakło pamięci");
            body = app.text(
                "Give it more RAM in Settings. 6 GB works for most PCs with shaders or big modpacks.",
                "Daj mu więcej RAM w Ustawieniach. 6 GB wystarcza większości komputerów z shaderami lub dużymi paczkami."
            );
            actions.add(new Action(app.text("Open settings", "Otwórz ustawienia"), null, run));
        }

        actions.add(
            new Action(
                app.text("Copy log", "Kopiuj log"),
                null,
                () -> copyToClipboard(app, lastLines(text, 300), app.text("Game log copied.", "Skopiowano log gry."))
            )
        );
        actions.add(openLogs(app));
        return new Problem(
            Tone.ERROR,
            "M116,132V80a12,12,0,0,1,24,0v52a12,12,0,0,1-24,0ZM236,91.55v72.9a19.86,19.86,0,0,1-5.86,14.14l-51.55,51.55A19.85,19.85,0,0,1,164.45,236H91.55a19.85,19.85,0,0,1-14.14-5.86L25.86,178.59A19.86,19.86,0,0,1,20,164.45V91.55a19.86,19.86,0,0,1,5.86-14.14L77.41,25.86A19.85,19.85,0,0,1,91.55,20h72.9a19.85,19.85,0,0,1,14.14,5.86l51.55,51.55A19.86,19.86,0,0,1,236,91.55Zm-24,1.66L162.79,44H93.21L44,93.21v69.58L93.21,212h69.58L212,162.79ZM128,156a16,16,0,1,0,16,16A16,16,0,0,0,128,156Z",
            title,
            body,
            actions,
            Outcome.STAY
        );
    }

    private static String lastLines(String text, int i) {
        int i2 = text.length();

        for (int j = 0; j < i && i2 > 0; j++) {
            i2 = text.lastIndexOf(10, i2 - 1);
        }

        return text.substring(Math.max(0, i2));
    }

    private static boolean isNetworkError(Throwable throwable) {
        for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConnectException
                || cause instanceof UnknownHostException
                || cause instanceof HttpTimeoutException
                || cause instanceof NoRouteToHostException
                || cause instanceof SSLHandshakeException) {
                return true;
            }
        }

        return false;
    }

    private static List<Action> withRetry(App app, Runnable run, Action... actions) {
        List<Action> actions2 = new ArrayList<>();
        if (run != null) {
            actions2.add(
                new Action(
                    app.text("Try again", "Spróbuj ponownie"),
                    "M244,56v48a12,12,0,0,1-12,12H184a12,12,0,1,1,0-24H201.1l-19-17.38c-.13-.12-.26-.24-.38-.37A76,76,0,1,0,127,204h1a75.53,75.53,0,0,0,52.15-20.72,12,12,0,0,1,16.49,17.45A99.45,99.45,0,0,1,128,228h-1.37A100,100,0,1,1,198.51,57.06L220,76.72V56a12,12,0,0,1,24,0Z",
                    run
                )
            );
        }

        actions2.addAll(List.of(actions));
        return actions2;
    }

    private static Action support(App app) {
        return new Action(
            app.text("Get help on Discord", "Pomoc na Discordzie"), null, () -> app.openUrl("https://discord.gg/SBhNesHcrM")
        );
    }

    private static Action dashboard(App app, String label) {
        return new Action(label, null, () -> {
            app.openUrl(BuildInfo.WEBSITE + "/dashboard");
        });
    }

    private static Action openLogs(App app) {
        return new Action(app.text("Open logs folder", "Otwórz folder logów"), null, () -> app.openFolder(Dirs.LOGS));
    }

    private static Action copyDeviceId(App app) {
        return new Action(app.text("Copy device ID", "Kopiuj ID urządzenia"), null, () -> {
            String deviceId;
            try {
                deviceId = DeviceId.deviceId();
            } catch (Exception exception) {
                app.toast(app.text("Error", "Błąd"), exception.getMessage(), true);
                return;
            }

            copyToClipboard(app, deviceId, app.text("Device ID copied.", "Skopiowano ID urządzenia."));
        });
    }

    private static void copyToClipboard(App app, String text, String text2) {
        String text3 = text == null ? "" : text;
        if (text3.isEmpty()) {
            app.toast(app.text("Nothing to copy", "Nie ma czego skopiować"), app.text("The log is empty.", "Log jest pusty."), true);
        } else {
            RuntimeException exception = null;

            for (int i = 0; i < 5; i++) {
                try {
                    ClipboardContent clipboardContent = new ClipboardContent();
                    clipboardContent.putString(text3);
                    Clipboard.getSystemClipboard().setContent(clipboardContent);
                    app.toast(app.text("Copied", "Skopiowano"), text2, false);
                    return;
                } catch (RuntimeException exception2) {
                    exception = exception2;

                    try {
                        Thread.sleep(60L);
                    } catch (InterruptedException exception3) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }

            app.toast(app.text("Copy failed", "Nie udało się skopiować"), exception == null ? "" : String.valueOf(exception.getMessage()), true);
            return;
        }
    }

    record Action(String label, String icon, Runnable run) {
    }

    static enum Outcome {
        STAY,
        SIGN_OUT,
        FATAL;
    }

    record Problem(Tone tone, String icon, String title, String body, List<Action> actions, Outcome outcome) {
    }

    static enum Tone {
        ERROR,
        WARNING,
        INFO;
    }
}
