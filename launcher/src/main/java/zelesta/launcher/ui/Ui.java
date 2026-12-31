package zelesta.launcher.ui;

import com.sun.jna.Library;
import com.sun.jna.Native;
import java.io.File;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.CacheHint;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ScrollPane.ScrollBarPolicy;
import javafx.scene.control.Slider;
import javafx.scene.control.Tooltip;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.scene.text.TextBoundsType;
import javafx.stage.Screen;
import javafx.util.Duration;

public final class Ui {
    public static final String PLAY = "M240,128a15.74,15.74,0,0,1-7.6,13.51L88.32,229.65a16,16,0,0,1-16.2.3A15.86,15.86,0,0,1,64,216.13V39.87a15.86,15.86,0,0,1,8.12-13.82,16,16,0,0,1,16.2.3L232.4,114.49A15.74,15.74,0,0,1,240,128Z";
    public static final String TUNE = "M128,76a52,52,0,1,0,52,52A52.06,52.06,0,0,0,128,76Zm0,80a28,28,0,1,1,28-28A28,28,0,0,1,128,156Zm113.86-49.57A12,12,0,0,0,236,98.34L208.21,82.49l-.11-31.31a12,12,0,0,0-4.25-9.12,116,116,0,0,0-38-21.41,12,12,0,0,0-9.68.89L128,37.27,99.83,21.53a12,12,0,0,0-9.7-.9,116.06,116.06,0,0,0-38,21.47,12,12,0,0,0-4.24,9.1l-.14,31.34L20,98.35a12,12,0,0,0-5.85,8.11,110.7,110.7,0,0,0,0,43.11A12,12,0,0,0,20,157.66l27.82,15.85.11,31.31a12,12,0,0,0,4.25,9.12,116,116,0,0,0,38,21.41,12,12,0,0,0,9.68-.89L128,218.73l28.14,15.74a12,12,0,0,0,9.7.9,116.06,116.06,0,0,0,38-21.47,12,12,0,0,0,4.24-9.1l.14-31.34,27.81-15.81a12,12,0,0,0,5.85-8.11A110.7,110.7,0,0,0,241.86,106.43Zm-22.63,33.18-26.88,15.28a11.94,11.94,0,0,0-4.55,4.59c-.54,1-1.11,1.93-1.7,2.88a12,12,0,0,0-1.83,6.31L184.13,199a91.83,91.83,0,0,1-21.07,11.87l-27.15-15.19a12,12,0,0,0-5.86-1.53h-.29c-1.14,0-2.3,0-3.44,0a12.08,12.08,0,0,0-6.14,1.51L93,210.82A92.27,92.27,0,0,1,71.88,199l-.11-30.24a12,12,0,0,0-1.83-6.32c-.58-.94-1.16-1.91-1.7-2.88A11.92,11.92,0,0,0,63.7,155L36.8,139.63a86.53,86.53,0,0,1,0-23.24l26.88-15.28a12,12,0,0,0,4.55-4.58c.54-1,1.11-1.94,1.7-2.89a12,12,0,0,0,1.83-6.31L71.87,57A91.83,91.83,0,0,1,92.94,45.17l27.15,15.19a11.92,11.92,0,0,0,6.15,1.52c1.14,0,2.3,0,3.44,0a12.08,12.08,0,0,0,6.14-1.51L163,45.18A92.27,92.27,0,0,1,184.12,57l.11,30.24a12,12,0,0,0,1.83,6.32c.58.94,1.16,1.91,1.7,2.88A11.92,11.92,0,0,0,192.3,101l26.9,15.33A86.53,86.53,0,0,1,219.23,139.61Z";
    public static final String USER = "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z";
    public static final String LOGOUT = "M124,216a12,12,0,0,1-12,12H48a12,12,0,0,1-12-12V40A12,12,0,0,1,48,28h64a12,12,0,0,1,0,24H60V204h52A12,12,0,0,1,124,216Zm108.49-96.49-40-40a12,12,0,0,0-17,17L195,116H112a12,12,0,0,0,0,24h83l-19.52,19.51a12,12,0,0,0,17,17l40-40A12,12,0,0,0,232.49,119.51Z";
    public static final String LOCK = "M208,76H180V56A52,52,0,0,0,76,56V76H48A20,20,0,0,0,28,96V208a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V96A20,20,0,0,0,208,76ZM100,56a28,28,0,0,1,56,0V76H100ZM204,204H52V100H204Z";
    public static final String FOLDER = "M216,68H132L105.33,48a20.12,20.12,0,0,0-12-4H40A20,20,0,0,0,20,64V200a20,20,0,0,0,20,20H216.89A19.13,19.13,0,0,0,236,200.89V88A20,20,0,0,0,216,68Zm-4,128H44V68H92l28.8,21.6A12,12,0,0,0,128,92h84Z";
    public static final String CHECK = "M232.49,80.49l-128,128a12,12,0,0,1-17,0l-56-56a12,12,0,1,1,17-17L96,183,215.51,63.51a12,12,0,0,1,17,17Z";
    public static final String ALERT = "M240.26,186.1,152.81,34.23h0a28.74,28.74,0,0,0-49.62,0L15.74,186.1a27.45,27.45,0,0,0,0,27.71A28.31,28.31,0,0,0,40.55,228h174.9a28.31,28.31,0,0,0,24.79-14.19A27.45,27.45,0,0,0,240.26,186.1Zm-20.8,15.7a4.46,4.46,0,0,1-4,2.2H40.55a4.46,4.46,0,0,1-4-2.2,3.56,3.56,0,0,1,0-3.73L124,46.2a4.77,4.77,0,0,1,8,0l87.44,151.87A3.56,3.56,0,0,1,219.46,201.8ZM116,136V104a12,12,0,0,1,24,0v32a12,12,0,0,1-24,0Zm28,40a16,16,0,1,1-16-16A16,16,0,0,1,144,176Z";
    public static final String KEY = "M196,76a16,16,0,1,1-16-16A16,16,0,0,1,196,76Zm48,22.74A84.3,84.3,0,0,1,160.11,180H160a83.52,83.52,0,0,1-23.65-3.38l-7.86,7.87A12,12,0,0,1,120,188H108v12a12,12,0,0,1-12,12H84v12a12,12,0,0,1-12,12H40a20,20,0,0,1-20-20V187.31a19.86,19.86,0,0,1,5.86-14.14l53.52-53.52A84,84,0,1,1,244,98.74ZM202.43,53.57A59.48,59.48,0,0,0,158,36c-32,1-58,27.89-58,59.89a59.69,59.69,0,0,0,4.2,22.19,12,12,0,0,1-2.55,13.21L44,189v23H60V200a12,12,0,0,1,12-12H84V176a12,12,0,0,1,12-12h19l9.65-9.65a12,12,0,0,1,13.22-2.55A59.58,59.58,0,0,0,160,156h.08c32,0,58.87-26.07,59.890-58A59.550,59.550,0,0,0,202.43,53.57Z";
    public static final String PUZZLE = "M222.41,155.16a12,12,0,0,0-11.56-.69A16,16,0,0,1,188,139,16.2,16.2,0,0,1,202.8,124a15.830,15.830,0,0,1,8,1.5A12,12,0,0,0,228,114.7V72a20,20,0,0,0-20-20H176a40.15,40.15,0,0,0-12.62-29.16,39.67,39.67,0,0,0-29.94-10.76,40.08,40.08,0,0,0-37.34,37C96,50.07,96,51,96,52H64A20,20,0,0,0,44,72v28a40.15,40.15,0,0,0-29.16,12.62A40,40,0,0,0,41.1,179.9a28.3,28.3,0,0,0,2.9.1v28a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V165.31A12,12,0,0,0,222.41,155.16ZM204,204H68V165.31a12,12,0,0,0-17.15-10.84A15.9,15.9,0,0,1,42.8,156,16.2,16.2,0,0,1,28,141.06a16,16,0,0,1,22.82-15.52A12,12,0,0,0,68,114.7V76h42.7a12,12,0,0,0,10.83-17.15A15.9,15.9,0,0,1,120,50.8,16.19,16.19,0,0,1,134.94,36a16,16,0,0,1,15.53,22.81A12,12,0,0,0,161.31,76H204v24c-1,0-1.93,0-2.9.11A40,40,0,0,0,204,180h0Z";
    public static final String PLUS = "M228,128a12,12,0,0,1-12,12H140v76a12,12,0,0,1-24,0V140H40a12,12,0,0,1,0-24h76V40a12,12,0,0,1,24,0v76h76A12,12,0,0,1,228,128Z";
    public static final String TRASH = "M216,48H180V36A28,28,0,0,0,152,8H104A28,28,0,0,0,76,36V48H40a12,12,0,0,0,0,24h4V208a20,20,0,0,0,20,20H192a20,20,0,0,0,20-20V72h4a12,12,0,0,0,0-24ZM100,36a4,4,0,0,1,4-4h48a4,4,0,0,1,4,4V48H100Zm88,168H68V72H188ZM116,104v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Zm48,0v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Z";
    public static final String SEARCH = "M232.49,215.51,185,168a92.12,92.12,0,1,0-17,17l47.53,47.54a12,12,0,0,0,17-17ZM44,112a68,68,0,1,1,68,68A68.07,68.07,0,0,1,44,112Z";
    public static final String ROCKET = "M227.85,46.89a20,20,0,0,0-18.74-18.74c-13.13-.77-46.65.42-74.48,28.24L131,60H74.36a19.83,19.83,0,0,0-14.14,5.86L25.87,100.19a20,20,0,0,0,11.35,33.95l37.14,5.18,42.32,42.32,5.19,37.18A19.88,19.88,0,0,0,135.34,235a20.13,20.13,0,0,0,6.37,1,19.9,19.9,0,0,0,14.1-5.87l34.34-34.35A19.85,19.85,0,0,0,196,181.64V125l3.6-3.59C227.43,93.54,228.62,60,227.85,46.89ZM76,84h31L75.75,115.28l-27.23-3.8ZM151.6,73.37A72.27,72.27,0,0,1,204,52a72.17,72.17,0,0,1-21.38,52.41L128,159,97,128ZM172,180l-27.49,27.49-3.8-27.23L172,149Zm-72,22c-8.71,11.85-26.19,26-60,26a12,12,0,0,1-12-12c0-33.84,14.12-51.32,26-60A12,12,0,1,1,68.18,175.3C62.3,179.63,55.51,187.8,53,203c15.21-2.51,23.37-9.3,27.7-15.18A12,12,0,1,1,100,202Z";
    public static final String LIGHTNING = "M219.71,117.38a12,12,0,0,0-7.25-8.52L161.28,88.39l10.59-70.61a12,12,0,0,0-20.64-10l-112,120a12,12,0,0,0,4.31,19.33l51.18,20.47L84.13,238.22a12,12,0,0,0,20.64,10l112-120A12,12,0,0,0,219.71,117.38ZM113.6,203.55l6.27-41.77a12,12,0,0,0-7.41-12.92L68.74,131.37,142.4,52.45l-6.27,41.77a12,12,0,0,0,7.41,12.92l43.72,17.49Z";
    public static final String SHIELD = "M208,36H48A20,20,0,0,0,28,56v56c0,54.29,26.32,87.22,48.4,105.29,23.71,19.39,47.44,26,48.44,26.29a12.1,12.1,0,0,0,6.32,0c1-.28,24.73-6.9,48.44-26.29,22.08-18.07,48.4-51,48.4-105.29V56A20,20,0,0,0,208,36Zm-4,76c0,35.71-13.09,64.69-38.91,86.15A126.28,126.28,0,0,1,128,219.38a126.14,126.14,0,0,1-37.09-21.23C65.09,176.69,52,147.71,52,112V60H204ZM79.51,144.49a12,12,0,1,1,17-17L112,143l47.51-47.52a12,12,0,0,1,17,17l-56,56a12,12,0,0,1-17,0Z";
    public static final String MEMORY = "M232,52H24A20,20,0,0,0,4,72V200a12,12,0,0,0,24,0V188H48v12a12,12,0,0,0,24,0V188H92v12a12,12,0,0,0,24,0V188h24v12a12,12,0,0,0,24,0V188h20v12a12,12,0,0,0,24,0V188h20v12a12,12,0,0,0,24,0V72A20,20,0,0,0,232,52ZM28,76H228v88H28Zm92,64V100a12,12,0,0,0-12-12H56a12,12,0,0,0-12,12v40a12,12,0,0,0,12,12h52A12,12,0,0,0,120,140ZM96,128H68V112H96Zm52,24h52a12,12,0,0,0,12-12V100a12,12,0,0,0-12-12H148a12,12,0,0,0-12,12v40A12,12,0,0,0,148,152Zm12-40h28v16H160Z";
    public static final String REFRESH = "M244,56v48a12,12,0,0,1-12,12H184a12,12,0,1,1,0-24H201.1l-19-17.38c-.13-.12-.26-.24-.38-.37A76,76,0,1,0,127,204h1a75.53,75.53,0,0,0,52.15-20.72,12,12,0,0,1,16.49,17.45A99.45,99.45,0,0,1,128,228h-1.37A100,100,0,1,1,198.51,57.06L220,76.72V56a12,12,0,0,1,24,0Z";
    public static final String SPARKLE = "M199,125.31l-49.88-18.39L130.69,57a19.92,19.92,0,0,0-37.38,0L74.92,106.92,25,125.31a19.92,19.92,0,0,0,0,37.38l49.88,18.39L93.31,231a19.92,19.92,0,0,0,37.38,0l18.39-49.88L199,162.69a19.92,19.92,0,0,0,0-37.38Zm-63.38,35.16a12,12,0,0,0-7.11,7.11L112,212.28l-16.47-44.7a12,12,0,0,0-7.11-7.11L43.72,144l44.7-16.47a12,12,0,0,0,7.11-7.11L112,75.72l16.47,44.7a12,12,0,0,0,7.11,7.11L180.28,144ZM140,40a12,12,0,0,1,12-12h12V16a12,12,0,0,1,24,0V28h12a12,12,0,0,1,0,24H188V64a12,12,0,0,1-24,0V52H152A12,12,0,0,1,140,40ZM252,88a12,12,0,0,1-12,12h-4v4a12,12,0,0,1-24,0v-4h-4a12,12,0,0,1,0-24h4V72a12,12,0,0,1,24,0v4h4A12,12,0,0,1,252,88Z";
    public static final String CUBE = "M225.6,62.64l-88-48.17a19.91,19.91,0,0,0-19.2,0l-88,48.17A20,20,0,0,0,20,80.19v95.62a20,20,0,0,0,10.4,17.55l88,48.17a19.89,19.89,0,0,0,19.2,0l88-48.17A20,20,0,0,0,236,175.81V80.19A20,20,0,0,0,225.6,62.64ZM128,36.57,200,76,128,115.4,56,76ZM44,96.79l72,39.4v76.67L44,173.44Zm96,116.07V136.19l72-39.4v76.65Z";
    public static final String SPEAKER = "M157.27,21.22a12,12,0,0,0-12.64,1.31L75.88,76H32A20,20,0,0,0,12,96v64a20,20,0,0,0,20,20H75.88l68.75,53.47A12,12,0,0,0,164,224V32A12,12,0,0,0,157.27,21.22ZM36,100H68v56H36Zm104,99.46L92,162.13V93.87l48-37.33ZM212,128a44,44,0,0,1-11,29.11,12,12,0,1,1-18-15.88,20,20,0,0,0,0-26.43,12,12,0,0,1,18-15.86A43.94,43.94,0,0,1,212,128Zm40,0a83.87,83.87,0,0,1-21.39,56,12,12,0,0,1-17.89-16,60,60,0,0,0,0-80,12,12,0,1,1,17.88-16A83.87,83.87,0,0,1,252,128Z";
    public static final String SPEAKER_OFF = "M56.88,31.93A12,12,0,1,0,39.12,48.07L64.51,76H32A20,20,0,0,0,12,96v64a20,20,0,0,0,20,20H75.88l68.75,53.47A12,12,0,0,0,164,224V185.44l35.12,38.63a12,12,0,0,0,17.76-16.14ZM36,100H68v56H36Zm104,99.46L92,162.13V106.24L140,159Zm-31-134a12,12,0,0,1,2.11-16.84l33.51-26.07A12,12,0,0,1,164,32V94.94a12,12,0,0,1-24,0V56.54l-14.15,11A12,12,0,0,1,109,65.44Zm74,49.35a12,12,0,0,1,18-15.85,44,44,0,0,1,5.55,50.21,12,12,0,0,1-21-11.55A19.67,19.67,0,0,0,188,128,20,20,0,0,0,183,114.79ZM252,128a84.18,84.18,0,0,1-19.11,53.35,12,12,0,1,1-18.53-15.25A60,60,0,0,0,212.73,88a12,12,0,1,1,17.88-16A83.87,83.87,0,0,1,252,128Z";
    public static final String MUSIC = "M215.38,14.54a12,12,0,0,0-10.29-2.18l-128,32A12,12,0,0,0,68,56V159.35A40,40,0,1,0,92,196V113.37l104-26v40A40,40,0,1,0,220,164V24A12,12,0,0,0,215.38,14.54ZM52,212a16,16,0,1,1,16-16A16,16,0,0,1,52,212ZM92,88.63V65.37l104-26V62.63ZM180,180a16,16,0,1,1,16-16A16,16,0,0,1,180,180Z";
    public static final String CLOSE = "M208.49,191.51a12,12,0,0,1-17,17L128,145,64.49,208.49a12,12,0,0,1-17-17L111,128,47.51,64.49a12,12,0,0,1,17-17L128,111l63.51-63.52a12,12,0,0,1,17,17L145,128Z";
    public static final String MINUS = "M228,128a12,12,0,0,1-12,12H40a12,12,0,0,1,0-24H216A12,12,0,0,1,228,128Z";
    public static final String PLAY_OUTLINE = "M234.49,111.07,90.41,22.94A20,20,0,0,0,60,39.87V216.13a20,20,0,0,0,30.41,16.93l144.08-88.13a19.82,19.82,0,0,0,0-33.86ZM84,208.85V47.15L216.16,128Z";
    public static final String DISCORD = "M108,136a16,16,0,1,1-16-16A16,16,0,0,1,108,136Zm56-16a16,16,0,1,0,16,16A16,16,0,0,0,164,120Zm76.07,76.56-67,29.71A20.15,20.15,0,0,1,146,214.9l-8.54-23.13c-3.13.14-6.27.24-9.45.24s-6.32-.1-9.45-.24L110,214.9a20.19,20.19,0,0,1-27.08,11.37l-67-29.71A19.93,19.93,0,0,1,4.62,173.41L34.15,57A20,20,0,0,1,50.37,42.19l36.06-5.93A20.26,20.26,0,0,1,109.22,51.1l4.41,17.41c4.74-.33,9.52-.51,14.37-.51s9.63.18,14.37.51l4.41-17.41a20.25,20.25,0,0,1,22.79-14.84l36.06,5.93A20,20,0,0,1,221.85,57l29.53,116.38A19.93,19.93,0,0,1,240.07,196.56ZM227.28,176,199.23,65.46l-30.07-4.94-2.84,11.17c2.9.58,5.78,1.2,8.61,1.92a12,12,0,1,1-5.86,23.27A168.43,168.43,0,0,0,128,92a168.43,168.43,0,0,0-41.07,4.88,12,12,0,0,1-5.86-23.27c2.83-.72,5.71-1.34,8.61-1.92L86.85,60.52,56.77,65.46,28.72,176l60.22,26.7,5-13.57c-4.37-.76-8.67-1.65-12.88-2.71a12,12,0,0,1,5.86-23.28A168.43,168.43,0,0,0,128,168a168.43,168.43,0,0,0,41.07-4.88,12,12,0,0,1,5.86,23.28c-4.21,1.06-8.51,1.95-12.88,2.71l5,13.57Z";
    public static final String CHEVRON = "M184.49,136.49l-80,80a12,12,0,0,1-17-17L159,128,87.51,56.49a12,12,0,1,1,17-17l80,80A12,12,0,0,1,184.49,136.49Z";
    public static final String SPINNER = "M236,128a108,108,0,0,1-216,0c0-42.52,24.73-81.34,63-98.9A12,12,0,1,1,93,50.91C63.24,64.57,44,94.83,44,128a84,84,0,0,0,168,0c0-33.17-19.24-63.43-49-77.09A12,12,0,1,1,173,29.1C211.27,46.66,236,85.48,236,128Z";
    public static final String COPY = "M216,28H88A12,12,0,0,0,76,40V76H40A12,12,0,0,0,28,88V216a12,12,0,0,0,12,12H168a12,12,0,0,0,12-12V180h36a12,12,0,0,0,12-12V40A12,12,0,0,0,216,28ZM156,204H52V100H156Zm48-48H180V88a12,12,0,0,0-12-12H100V52H204Z";
    static final double PAGE_WIDTH = 720.0;
    private static final double TOAST_WIDTH = 400.0;
    private static final Map<String, Image> SOURCE_IMAGES = new HashMap<>();
    private static final Map<String, Image> SCALED_IMAGES = new HashMap<>();

    private Ui() {
    }

    public static Image image(String text) {
        return new Image(Objects.requireNonNull(Ui.class.getResourceAsStream("/zelesta/launcher/" + text)));
    }

    public static ImageView logo(double d) {
        double outputScaleX = Screen.getPrimary().getOutputScaleX();
        int i = (int)Math.round(d * Math.max(1.0, outputScaleX));
        ImageView imageView = new ImageView(logoImage(i));
        imageView.setFitWidth(d);
        imageView.setFitHeight(d);
        imageView.setSmooth(true);
        return imageView;
    }

    static Image logoImage(int i) {
        return scaledImage("logo.png", i);
    }

    public static ImageView appMark(double d) {
        double outputScaleX = Screen.getPrimary().getOutputScaleX();
        int i = (int)Math.round(d * Math.max(1.0, outputScaleX));
        ImageView imageView = new ImageView(appIcon(i));
        imageView.setFitWidth(d);
        imageView.setFitHeight(d);
        imageView.setSmooth(true);
        return imageView;
    }

    static Image appIcon(int i) {
        WritableImage writableImage = new WritableImage(i, i);
        writableImage.getPixelWriter().setPixels(0, 0, i, i, PixelFormat.getIntArgbInstance(), appIconPixels(i), 0, i);
        return writableImage;
    }

    static int[] appIconPixels(int i) {
        int i2 = Math.max(1, (int)Math.round(i * 0.88));
        Image image = resampled("mark.png", i2, true);
        int width = (int)image.getWidth();
        int[] ints = new int[width * width];
        image.getPixelReader().getPixels(0, 0, width, width, PixelFormat.getIntArgbInstance(), ints, 0, width);
        double d = (i - width) / 2.0;
        int i3 = (int)Math.round(d);
        int i4 = (int)Math.round(d);
        double d2 = Math.max(1.0, i / 48.0);
        int[] ints2 = new int[i * i];

        for (int j = 0; j < i; j++) {
            for (int k = 0; k < i; k++) {
                double d3 = 0.0;
                double d4 = 0.0;

                for (int l = 0; l < 4; l++) {
                    for (int m = 0; m < 4; m++) {
                        double d5 = (k + (m + 0.5) / 4.0) / i * 2.0 - 1.0;
                        double d6 = (j + (l + 0.5) / 4.0) / i * 2.0 - 1.0;
                        double d7 = 1.0 - d2 * 2.0 / i;
                        if (Math.pow(Math.abs(d5), 5.0) + Math.pow(Math.abs(d6), 5.0) <= 1.0) {
                            d3++;
                        }

                        if (Math.pow(Math.abs(d5 / d7), 5.0) + Math.pow(Math.abs(d6 / d7), 5.0) <= 1.0) {
                            d4++;
                        }
                    }
                }

                d3 /= 16.0;
                d4 /= 16.0;
                if (d3 != 0.0) {
                    double d8 = (double)j / (i - 1);
                    double d9 = 40.0 + -30.0 * d8;
                    double d10 = 46.0 + -33.0 * d8;
                    double d11 = 56.0 + -38.0 * d8;
                    double d12 = (d3 - d4) * (0.26 - 0.18 * d8);
                    d9 += (255.0 - d9) * d12;
                    d10 += (255.0 - d10) * d12;
                    d11 += (255.0 - d11) * d12;
                    int i5 = k - i3;
                    int i6 = j - i4;
                    if (i5 >= 0 && i6 >= 0 && i5 < width && i6 < width) {
                        double d13 = (ints[i6 * width + i5] >>> 24) / 255.0;
                        d9 += (255.0 - d9) * d13;
                        d10 += (255.0 - d10) * d13;
                        d11 += (255.0 - d11) * d13;
                    }

                    ints2[j * i + k] = (int)Math.round(d3 * 255.0) << 24
                        | (int)Math.round(d9) << 16
                        | (int)Math.round(d10) << 8
                        | (int)Math.round(d11);
                }
            }
        }

        return ints2;
    }

    private static Image scaledImage(String text, int i) {
        return resampled(text, i, false);
    }

    private static Image resampled(String text, int i, boolean flag) {
        String text3 = text + "@" + i + (flag ? "!boost" : "");
        return SCALED_IMAGES.computeIfAbsent(text3, text4 -> resample(SOURCE_IMAGES.computeIfAbsent(text, Ui::image), i, flag));
    }

    private static Image downscale(Image image, int i) {
        return resample(image, i, false);
    }

    private static Image resample(Image image, int i, boolean flag) {
        int width = (int)image.getWidth();
        int height = (int)image.getHeight();
        if (i >= width) {
            return image;
        } else {
            int[] ints = new int[width * height];
            image.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), ints, 0, width);
            double[] doubles = new double[width * height];
            double[] doubles2 = new double[width * height];
            double[] doubles3 = new double[width * height];
            double[] doubles4 = new double[width * height];

            for (int j = 0; j < ints.length; j++) {
                double d = (ints[j] >>> 24) / 255.0;
                doubles[j] = d;
                doubles2[j] = (ints[j] >> 16 & 0xFF) * d;
                doubles3[j] = (ints[j] >> 8 & 0xFF) * d;
                doubles4[j] = (ints[j] & 0xFF) * d;
            }

            double[][] doubles5 = new double[][]{
                new double[i * height], new double[i * height], new double[i * height], new double[i * height]
            };
            double[][] doubles6 = new double[][]{doubles, doubles2, doubles3, doubles4};
            double d2 = (double)width / i;

            for (int k = 0; k < i; k++) {
                double d3 = k * d2;
                double d4 = d3 + d2;

                for (int l = (int)d3; l < Math.min(width, (int)Math.ceil(d4)); l++) {
                    double d5 = (Math.min(d4, (double)(l + 1)) - Math.max(d3, (double)l)) / d2;

                    for (int m = 0; m < height; m++) {
                        for (int n = 0; n < 4; n++) {
                            doubles5[n][m * i + k] += doubles6[n][m * width + l] * d5;
                        }
                    }
                }
            }

            double[][] doubles7 = new double[][]{
                new double[i * i], new double[i * i], new double[i * i], new double[i * i]
            };
            double d6 = (double)height / i;

            for (int i2 = 0; i2 < i; i2++) {
                double d7 = i2 * d6;
                double d8 = d7 + d6;

                for (int j2 = (int)d7; j2 < Math.min(height, (int)Math.ceil(d8)); j2++) {
                    double d9 = (Math.min(d8, (double)(j2 + 1)) - Math.max(d7, (double)j2)) / d6;

                    for (int k2 = 0; k2 < i; k2++) {
                        for (int l2 = 0; l2 < 4; l2++) {
                            doubles7[l2][i2 * i + k2] += doubles5[l2][j2 * i + k2] * d9;
                        }
                    }
                }
            }

            int[] ints2 = new int[i * i];

            for (int i3 = 0; i3 < ints2.length; i3++) {
                double d10 = Math.clamp(doubles7[0][i3], 0.0, 1.0);
                if (d10 != 0.0) {
                    int i4 = (int)Math.round(Math.clamp(doubles7[1][i3] / d10, 0.0, 255.0));
                    int i5 = (int)Math.round(Math.clamp(doubles7[2][i3] / d10, 0.0, 255.0));
                    int i6 = (int)Math.round(Math.clamp(doubles7[3][i3] / d10, 0.0, 255.0));
                    double d11 = flag ? Math.pow(d10, 0.55) : d10;
                    int i7 = (int)Math.round(d11 * 255.0);
                    if (i7 != 0) {
                        ints2[i3] = i7 << 24 | i4 << 16 | i5 << 8 | i6;
                    }
                }
            }

            WritableImage writableImage = new WritableImage(i, i);
            writableImage.getPixelWriter().setPixels(0, 0, i, i, PixelFormat.getIntArgbInstance(), ints2, 0, i);
            return writableImage;
        }
    }

    static VBox problemCard(Problems.Problem problem) {
        StackPane stackPane = new StackPane(icon(problem.icon(), 15.0));
        stackPane.getStyleClass().add("problem-badge");
        stackPane.setMinSize(30.0, 30.0);
        stackPane.setMaxSize(30.0, 30.0);
        Label label2 = wrap(label(problem.title(), "problem-title"));
        VBox vBox = new VBox(3.0, label2);
        boolean flag = problem.body() != null && !problem.body().isBlank();
        if (flag) {
            vBox.getChildren().add(wrap(label(problem.body(), "problem-body")));
        }

        HBox.setHgrow(vBox, Priority.ALWAYS);
        HBox hBox = new HBox(12.0, stackPane, vBox);
        hBox.setAlignment(flag ? Pos.TOP_LEFT : Pos.CENTER_LEFT);
        VBox vBox2 = new VBox(12.0, hBox);
        if (!problem.actions().isEmpty()) {
            FlowPane flowPane = new FlowPane(8.0, 8.0);
            flowPane.setPadding(new Insets(0.0, 0.0, 0.0, 42.0));

            for (Problems.Action action : problem.actions()) {
                Button button2 = button(action.label(), "ghost-button", "tiny-btn");
                button2.setMinWidth(Double.NEGATIVE_INFINITY);
                if (action.icon() != null) {
                    button2.setGraphic(icon(action.icon(), 12.0));
                }

                button2.setOnAction(actionEvent -> action.run().run());
                flowPane.getChildren().add(button2);
            }

            vBox2.getChildren().add(flowPane);
        }

        vBox2.getStyleClass().addAll("problem-card", "problem-" + problem.tone().name().toLowerCase());
        vBox2.setMaxWidth(Double.MAX_VALUE);
        return vBox2;
    }

    public static StackPane icon(String content, double d) {
        SVGPath svgPath = new SVGPath();
        svgPath.setContent(content);
        svgPath.setFill(Color.WHITE);
        svgPath.getStyleClass().add("icon-svg");
        double d2 = d / 256.0;
        Group group = new Group(svgPath);
        group.setScaleX(d2);
        group.setScaleY(d2);
        if (ALERT
            .equals(content)) {
            group.setTranslateY(-d * 0.075);
        }

        StackPane stackPane = new StackPane(group);
        stackPane.setSnapToPixel(false);
        stackPane.setMinSize(d, d);
        stackPane.setPrefSize(d, d);
        stackPane.setMaxSize(d, d);
        stackPane.setAlignment(Pos.CENTER);
        stackPane.getStyleClass().add("icon-box");
        return stackPane;
    }

    public static Label label(String text, String... strings) {
        Label label = new Label(text);
        label.getStyleClass().addAll(strings);
        return label;
    }

    public static Label centered(Label label) {
        label.setAlignment(Pos.CENTER);
        label.setTextAlignment(TextAlignment.CENTER);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    public static Label wrap(Label label) {
        label.setWrapText(true);
        label.setMinHeight(Double.NEGATIVE_INFINITY);
        return label;
    }

    public static Button button(String text, String... strings) {
        Button button = new Button(text);
        button.getStyleClass().addAll(strings);
        pressEffect(button);
        return button;
    }

    static Spring spring(Node node, String text, DoubleProperty doubleProperty, double d, double d2) {
        if (node.getProperties().get("spring." + text) instanceof Spring spring) {
            return spring;
        } else {
            Spring spring2 = new Spring(doubleProperty, d, d2);
            node.getProperties().put("spring." + text, spring2);
            return spring2;
        }
    }

    static void scaleTo(Node node, double target) {
        Spring spring2 = spring(node, "sx", node.scaleXProperty(), 0.9, 0.28);
        Spring spring3 = spring(node, "sy", node.scaleYProperty(), 0.9, 0.28);
        if (target == 1.0 && !spring2.moving() && Math.abs(node.getScaleX() - 1.0) < 0.001) {
            node.setCache(false);
        } else {
            if (target != 1.0 || spring2.moving() || node.getScaleX() != 1.0) {
                node.setCache(true);
                node.setCacheHint(CacheHint.SCALE);
            }

            spring2.onRest(target == 1.0 ? () -> node.setCache(false) : null);
            spring2.to(target);
            spring3.to(target);
        }
    }

    public static void fluidButton(Node node, double d, double d2, boolean flag) {
        PseudoClass pseudoClass = PseudoClass.getPseudoClass("pressed");
        boolean[] flags = new boolean[1];
        boolean[] flags2 = new boolean[1];
        Runnable action = () -> scaleTo(node, flags2[0] ? d2 : (flags[0] ? d : 1.0));
        node.addEventHandler(MouseEvent.MOUSE_ENTERED, mouseEvent -> {
            flags[0] = true;
            action.run();
        });
        node.addEventHandler(MouseEvent.MOUSE_EXITED, mouseEvent2 -> {
            flags[0] = false;
            action.run();
        });
        node.addEventHandler(MouseEvent.MOUSE_PRESSED, mouseEvent3 -> {
            flags2[0] = true;
            if (flag) {
                Sounds.play(Sounds.Sound.TAP);
            }

            node.pseudoClassStateChanged(pseudoClass, true);
            action.run();
        });
        node.addEventHandler(MouseEvent.MOUSE_RELEASED, mouseEvent4 -> {
            flags2[0] = false;
            node.pseudoClassStateChanged(pseudoClass, false);
            action.run();
        });
    }

    public static void pressEffect(Node node) {
        pressEffect(node, true);
    }

    public static void pressEffect(Node node, boolean flag) {
        node.addEventHandler(MouseEvent.MOUSE_PRESSED, mouseEvent -> {
            if (!node.isDisabled()) {
                if (flag) {
                    Sounds.play(Sounds.Sound.TAP);
                }

                scaleTo(node, 0.97);
            }
        });
        node.addEventHandler(MouseEvent.MOUSE_RELEASED, mouseEvent2 -> scaleTo(node, 1.0));
    }

    public static void smoothScroll(ScrollPane scrollPane) {
        Spring spring = new Spring(scrollPane.vvalueProperty(), 1.0, 0.38);
        scrollPane.addEventFilter(ScrollEvent.SCROLL, scrollEvent -> {
            if (scrollEvent.getDeltaY() != 0.0 && scrollPane.getContent() != null) {
                double height = scrollPane.getContent().getBoundsInLocal().getHeight();
                double height2 = scrollPane.getViewportBounds().getHeight();
                if (!(height <= height2)) {
                    scrollEvent.consume();
                    double d = spring.moving() ? spring.target() : scrollPane.getVvalue();
                    double d2 = -scrollEvent.getDeltaY() * 2.4 / (height - height2);
                    spring.to(Math.clamp(d + d2, 0.0, 1.0));
                }
            }
        });
    }

    static HBox pageHeader(String text, String text2, Node... nodes) {
        VBox vBox = new VBox(4.0, label(text, "page-title"));
        if (text2 != null) {
            vBox.getChildren().add(wrap(label(text2, "page-subtitle")));
        }

        vBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(vBox, Priority.ALWAYS);
        HBox hBox = new HBox(8.0, vBox);

        for (Node node : nodes) {
            if (node instanceof Region region) {
                region.setMinWidth(Double.NEGATIVE_INFINITY);
            }

            hBox.getChildren().add(node);
        }

        if (nodes.length > 0) {
            HBox.setMargin(vBox, new Insets(0.0, 16.0, 0.0, 0.0));
        }

        hBox.setAlignment(Pos.CENTER_LEFT);
        hBox.getStyleClass().add("page-header");
        return hBox;
    }

    static VBox group(String text, Node... nodes) {
        VBox vBox = new VBox();
        vBox.getStyleClass().add("group-list");

        for (int i = 0; i < nodes.length; i++) {
            if (i > 0) {
                Region region = new Region();
                region.getStyleClass().add("group-divider");
                VBox.setMargin(region, new Insets(0.0, 16.0, 0.0, 16.0));
                vBox.getChildren().add(region);
            }

            vBox.getChildren().add(nodes[i]);
        }

        VBox vBox2 = new VBox(8.0);
        if (text != null) {
            vBox2.getChildren().add(label(text, "group-label"));
        }

        vBox2.getChildren().add(vBox);
        return vBox2;
    }

    static HBox row(String text, String text2, Node node) {
        VBox vBox = new VBox(2.0, label(text, "row-title"));
        if (text2 != null) {
            vBox.getChildren().add(wrap(label(text2, "row-detail")));
        }

        vBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(vBox, Priority.ALWAYS);
        vBox.setMaxWidth(Double.MAX_VALUE);
        HBox hBox = new HBox(16.0, vBox);
        if (node != null) {
            hBox.getChildren().add(node);
        }

        hBox.setAlignment(Pos.CENTER_LEFT);
        hBox.getStyleClass().add("group-row");
        return hBox;
    }

    static StackPane avatar(String text, double d) {
        return avatar(text, d, null);
    }

    static StackPane avatar(String text, double d, Image image) {
        StackPane stackPane = new StackPane();
        if (image != null && image.getWidth() > 0.0) {
            double outputScaleX = Screen.getPrimary().getOutputScaleX();
            ImageView imageView = new ImageView(downscale(image, (int)Math.round(d * Math.max(1.0, outputScaleX))));
            imageView.setFitWidth(d);
            imageView.setFitHeight(d);
            imageView.setSmooth(true);
            imageView.setClip(new Circle(d / 2.0, d / 2.0, d / 2.0));
            Region region = new Region();
            region.getStyleClass().add("avatar-rim");
            region.setStyle("-fx-border-radius: " + (d / 2.0) + ";");
            stackPane.getChildren().addAll(imageView, region);
            stackPane.getStyleClass().add("avatar-picture");
        } else {
            String text2 = text != null && !text.isBlank() ? text.substring(0, 1).toUpperCase() : "?";
            Label label2 = label(text2, "avatar-letter");
            label2.setStyle("-fx-font-size: " + Math.round(d * 0.42) + "px;");
            label2.setTranslateY(-d * 0.01);
            stackPane.getChildren().add(label2);
            stackPane.getStyleClass().add("avatar");
        }

        stackPane.setMinSize(d, d);
        stackPane.setPrefSize(d, d);
        stackPane.setMaxSize(d, d);
        stackPane.setStyle("-fx-background-radius: " + d / 2.0 + "; -fx-border-radius: " + d / 2.0 + ";");
        return stackPane;
    }

    static Button iconButton(String content, String text2) {
        Button button = new Button();
        button.setGraphic(icon(content, 15.0));
        button.getStyleClass().add("icon-btn");
        button.setTooltip(new Tooltip(text2));
        pressEffect(button);
        return button;
    }

    static Button action(String text, String content, String... strings) {
        Button button2 = button(text, strings);
        if (content != null) {
            button2.setGraphic(icon(content, 14.0));
        }

        return button2;
    }

    static ScrollPane scroll(Node node) {
        ScrollPane scrollPane = new ScrollPane(node);
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollBarPolicy.AS_NEEDED);
        scrollPane.setMinHeight(0.0);
        scrollPane.setPrefHeight(0.0);
        scrollPane.setMaxHeight(Double.MAX_VALUE);
        scrollPane.getStyleClass().add("page-scroll");
        smoothScroll(scrollPane);
        return scrollPane;
    }

    static void barInGutter(ScrollPane scrollPane) {
        scrollPane.viewportBoundsProperty().addListener((observableValue, bounds, bounds2) -> {
            double d = Math.max(0.0, scrollPane.getWidth() - scrollPane.snappedLeftInset() - scrollPane.snappedRightInset() - bounds2.getWidth());
            Insets insets = new Insets(0.0, -d, 0.0, 0.0);
            if (!insets.equals(StackPane.getMargin(scrollPane))) {
                StackPane.setMargin(scrollPane, insets);
            }

            if (!insets.equals(VBox.getMargin(scrollPane))) {
                VBox.setMargin(scrollPane, insets);
            }
        });
    }

    static void keepCentered(ScrollPane scrollPane, Region region) {
        Insets padding = region.getPadding();
        scrollPane.viewportBoundsProperty().addListener((observableValue, bounds, bounds2) -> {
            double d = Math.max(0.0, scrollPane.getWidth() - scrollPane.snappedLeftInset() - scrollPane.snappedRightInset() - bounds2.getWidth());
            Insets insets = new Insets(padding.getTop(), Math.max(0.0, padding.getRight() - d), padding.getBottom(), padding.getLeft());
            if (!insets.equals(region.getPadding())) {
                region.setPadding(insets);
            }
        });
    }

    static StackPane dropTarget(Node node, String text, Predicate<File> predicate, Consumer<List<File>> consumer) {
        Label label2 = label(text, "drop-text");
        StackPane stackPane = new StackPane(
            icon(
                PLUS,
                20.0
            )
        );
        stackPane.getStyleClass().add("drop-badge");
        stackPane.setMinSize(48.0, 48.0);
        stackPane.setMaxSize(48.0, 48.0);
        VBox vBox = new VBox(12.0, stackPane, label2);
        vBox.setAlignment(Pos.CENTER);
        StackPane stackPane2 = new StackPane(vBox);
        stackPane2.getStyleClass().add("drop-overlay");
        stackPane2.setMouseTransparent(true);
        stackPane2.setOpacity(0.0);
        stackPane2.setVisible(false);
        Spring spring2 = spring(stackPane2, "opacity", stackPane2.opacityProperty(), 1.0, 0.25);
        StackPane stackPane3 = new StackPane(node, stackPane2);
        Runnable action = () -> {
            spring2.onRest(() -> stackPane2.setVisible(false));
            spring2.to(0.0);
            scaleTo(stackPane, 1.0);
        };
        stackPane3.setOnDragOver(dragEvent -> {
            if (dragEvent.getDragboard().hasFiles() && dragEvent.getDragboard().getFiles().stream().anyMatch(predicate)) {
                dragEvent.acceptTransferModes(TransferMode.COPY);
                if (!stackPane2.isVisible() || spring2.target() < 1.0) {
                    stackPane2.setVisible(true);
                    spring2.onRest(null);
                    spring2.to(1.0);
                    scaleTo(stackPane, 1.08);
                }
            }

            dragEvent.consume();
        });
        stackPane3.setOnDragExited(dragEvent2 -> {
            action.run();
            dragEvent2.consume();
        });
        stackPane3.setOnDragDropped(dragEvent3 -> {
            List list = dragEvent3.getDragboard().hasFiles() ? dragEvent3.getDragboard().getFiles().stream().filter(predicate).toList() : List.of();
            if (!list.isEmpty()) {
                consumer.accept(list);
            }

            dragEvent3.setDropCompleted(!list.isEmpty());
            action.run();
            dragEvent3.consume();
        });
        return stackPane3;
    }

    static void fluidSlider(Slider slider, double d) {
        slider.getStyleClass().add("fluid-slider");
        long[] longs = new long[]{Math.round(slider.getValue() / d)};
        boolean[] flags = new boolean[1];
        Runnable action = () -> {
            Node node = slider.lookup(".track");
            if (node != null) {
                double d2 = 100.0 * (slider.getValue() - slider.getMin()) / (slider.getMax() - slider.getMin());
                String text = String.format(Locale.ROOT, "%.2f%%", Math.clamp(d2, 0.0, 100.0));
                node.setStyle(
                    "-fx-background-color: linear-gradient(to right, rgba(235, 235, 235, 0.85) 0%, rgba(235, 235, 235, 0.85) "
                        + text
                        + ", rgba(238, 238, 238, 0.1) "
                        + text
                        + ", rgba(238, 238, 238, 0.1) 100%);"
                );
            }
        };
        slider.valueProperty().addListener((observableValue, number, number2) -> {
            action.run();
            long l = Math.round(number2.doubleValue() / d);
            if (l != longs[0]) {
                longs[0] = l;
                flags[0] = true;
                Sounds.tick((number2.doubleValue() - slider.getMin()) / (slider.getMax() - slider.getMin()));
            }
        });
        boolean[] flags2 = new boolean[1];
        boolean[] flags3 = new boolean[1];
        Runnable action2 = () -> {
            Node lookup = slider.lookup(".thumb");
            if (lookup != null) {
                scaleTo(lookup, flags3[0] ? 1.28 : (flags2[0] ? 1.1 : 1.0));
            }
        };
        slider.addEventHandler(MouseEvent.MOUSE_ENTERED, mouseEvent -> {
            flags2[0] = true;
            action2.run();
        });
        slider.addEventHandler(MouseEvent.MOUSE_EXITED, mouseEvent2 -> {
            flags2[0] = false;
            action2.run();
        });
        slider.addEventHandler(MouseEvent.MOUSE_PRESSED, mouseEvent3 -> {
            flags3[0] = true;
            flags[0] = false;
            Sounds.play(Sounds.Sound.SLIDE_GRAB);
            action2.run();
        });
        slider.addEventHandler(MouseEvent.MOUSE_RELEASED, mouseEvent4 -> {
            flags3[0] = false;
            if (flags[0]) {
                Sounds.play(Sounds.Sound.SLIDE_DROP);
            }

            action2.run();
        });
        slider.skinProperty().addListener((observableValue2, skin, skin2) -> {
            if (skin2 != null) {
                Platform.runLater(action);
            }
        });
        slider.sceneProperty().addListener((observableValue3, scene, scene2) -> {
            if (scene2 != null) {
                Platform.runLater(action);
            }
        });
    }

    static boolean systemReducedMotion() {
        try {
            int[] ints = new int[1];
            boolean flag = User32.INSTANCE.SystemParametersInfoW(4162, 0, ints, 0);
            if (flag && ints[0] == 0) {
                return true;
            }
        } catch (Throwable throwable) {
            return false;
        }

        return false;
    }

    public static Region grow() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        VBox.setVgrow(region, Priority.ALWAYS);
        return region;
    }

    public static void enter(Node node, double translateY) {
        enter(node, 0.0, translateY);
    }

    public static void enter(Node node, double translateX, double translateY) {
        Spring spring2 = spring(node, "opacity", node.opacityProperty(), 1.0, 0.34);
        Spring spring3 = spring(node, "tx", node.translateXProperty(), 1.0, 0.42);
        Spring spring4 = spring(node, "ty", node.translateYProperty(), 1.0, 0.42);
        spring2.onRest(null);
        if (!spring2.moving()) {
            node.setOpacity(0.0);
        }

        if (translateX != 0.0) {
            node.setTranslateX(translateX);
        }

        if (translateY != 0.0) {
            node.setTranslateY(translateY);
        }

        node.setScaleX(0.985);
        node.setScaleY(0.985);
        spring2.to(1.0);
        spring3.to(0.0);
        spring4.to(0.0);
        scaleTo(node, 1.0);
    }

    public static void exit(Node node, double target, Runnable onRest) {
        Spring spring2 = spring(node, "opacity", node.opacityProperty(), 1.0, 0.34);
        spring2.onRest(onRest);
        spring2.to(0.0);
        spring(node, "tx", node.translateXProperty(), 1.0, 0.42).to(target);
        scaleTo(node, 0.985);
    }

    public static void pageIn(Node node, int i) {
        node.setCache(true);
        node.setCacheHint(CacheHint.SPEED);
        Spring spring2 = spring(node, "opacity", node.opacityProperty(), 1.0, 0.32);
        Spring spring3 = spring(node, "page-ty", node.translateYProperty(), 1.0, 0.46);
        spring2.onRest(() -> node.setCache(false));
        if (!spring2.moving() && node.getOpacity() > 0.99 || node.getOpacity() == 0.0) {
            node.setOpacity(0.0);
            node.setTranslateY(18 * i);
        }

        node.setTranslateX(0.0);
        spring2.to(1.0);
        spring3.to(0.0);
    }

    public static void pageOut(Node node, int i, Runnable action) {
        node.setCache(true);
        node.setCacheHint(CacheHint.SPEED);
        Spring spring2 = spring(node, "opacity", node.opacityProperty(), 1.0, 0.22);
        spring2.onRest(() -> {
            node.setCache(false);
            node.setTranslateY(0.0);
            action.run();
        });
        spring2.to(0.0);
        spring(node, "page-ty", node.translateYProperty(), 1.0, 0.46).to(-10 * i);
    }

    static void pop(Node node, double d) {
        node.setScaleX(d);
        node.setScaleY(d);
        Spring spring2 = spring(node, "pop-x", node.scaleXProperty(), 0.62, 0.32);
        Spring spring3 = spring(node, "pop-y", node.scaleYProperty(), 0.62, 0.32);
        spring2.to(1.0);
        spring3.to(1.0);
    }

    public static void stagger(List<? extends Node> bounds, double d) {
        for (int i = 0; i < bounds.size(); i++) {
            Node node = (Node)bounds.get(i);
            node.setOpacity(0.0);
            PauseTransition pauseTransition = new PauseTransition(Duration.millis(Math.min(i, 10) * 32));
            pauseTransition.setOnFinished(actionEvent -> enter(node, d));
            pauseTransition.play();
        }
    }

    public static Node toast(String text, String text2, boolean flag, Runnable onRest) {
        StackPane stackPane = new StackPane(
            icon(
                flag
                    ? ALERT
                    : CHECK,
                16.0
            )
        );
        stackPane.getStyleClass().add("toast-badge");
        stackPane.setMinSize(32.0, 32.0);
        stackPane.setMaxSize(32.0, 32.0);
        Label label2 = label(text, "toast-title");
        VBox vBox = new VBox(2.0, label2);
        if (text2 != null && !text2.isBlank()) {
            vBox.getChildren().add(wrap(label(text2, "toast-message")));
        }

        vBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(vBox, Priority.ALWAYS);
        HBox hBox = new HBox(12.0, stackPane, vBox);
        hBox.getStyleClass().addAll("toast", flag ? "toast-error" : "toast-ok");
        hBox.setAlignment(Pos.CENTER_LEFT);
        hBox.setMinWidth(400.0);
        hBox.setPrefWidth(400.0);
        hBox.setMaxWidth(400.0);
        hBox.setMaxHeight(Double.NEGATIVE_INFINITY);
        hBox.setOpacity(0.0);
        hBox.setTranslateY(-22.0);
        hBox.setScaleX(0.94);
        hBox.setScaleY(0.94);
        Spring spring2 = spring(hBox, "opacity", hBox.opacityProperty(), 1.0, 0.3);
        Spring spring3 = spring(hBox, "ty", hBox.translateYProperty(), 0.86, 0.4);
        spring2.to(1.0);
        spring3.to(0.0);
        scaleTo(hBox, 1.0);
        boolean[] flags = new boolean[1];
        PauseTransition pauseTransition = new PauseTransition(Duration.seconds(flag ? 6.5 : 3.2));
        Runnable action2 = () -> {
            if (!flags[0]) {
                flags[0] = true;
                pauseTransition.stop();
                spring2.onRest(onRest);
                spring2.to(0.0);
                spring3.to(-18.0);
                scaleTo(hBox, 0.96);
            }
        };
        pauseTransition.setOnFinished(actionEvent -> action2.run());
        pauseTransition.play();
        hBox.setOnMouseEntered(mouseEvent -> {
            if (!flags[0]) {
                pauseTransition.pause();
            }

            scaleTo(hBox, 1.03);
        });
        hBox.setOnMouseExited(mouseEvent2 -> {
            if (!flags[0]) {
                pauseTransition.play();
            }

            scaleTo(hBox, 1.0);
        });
        hBox.setOnMouseClicked(mouseEvent3 -> action2.run());
        return hBox;
    }

    public static VBox dialog(String content, String text2, String text3, Node... nodes) {
        StackPane stackPane = new StackPane(icon(content, 22.0));
        stackPane.getStyleClass().add("dialog-badge");
        stackPane.setMinSize(52.0, 52.0);
        stackPane.setMaxSize(52.0, 52.0);
        Label label2 = wrap(centered(label(text2, "dialog-title")));
        VBox vBox = new VBox(10.0, stackPane, label2);
        if (text3 != null && !text3.isEmpty()) {
            vBox.getChildren().add(wrap(centered(label(text3, "dialog-text"))));
        }

        HBox hBox = new HBox(10.0, nodes);
        hBox.setAlignment(Pos.CENTER);

        for (Node node : nodes) {
            HBox.setHgrow(node, Priority.ALWAYS);
            if (node instanceof Region region) {
                region.setMinWidth(Double.NEGATIVE_INFINITY);
                region.setMaxWidth(Double.MAX_VALUE);
            }
        }

        VBox.setMargin(hBox, new Insets(10.0, 0.0, 0.0, 0.0));
        vBox.getChildren().add(hBox);
        vBox.getStyleClass().add("dialog-card");
        vBox.setAlignment(Pos.TOP_CENTER);
        vBox.setPrefWidth(420.0);
        vBox.setMaxWidth(Double.NEGATIVE_INFINITY);
        vBox.setMaxHeight(Double.NEGATIVE_INFINITY);
        return vBox;
    }

    public static String remaining(Instant instant) {
        long l = Math.max(0L, java.time.Duration.between(Instant.now(), instant).getSeconds());
        long l2 = l / 86400L;
        return String.format("%dd %02dh %02dm %02ds", l2, l / 3600L % 24L, l / 60L % 60L, l % 60L);
    }

    static final class Figures extends Region {
        private String text = "";
        private Font font;
        private double digitWidth;

        Figures(double d) {
            this.getStyleClass().add("figures");
            this.setMinWidth(d);
            this.setPrefWidth(d);
            this.setMaxWidth(d);
        }

        void setText(String text2) {
            if (!text2.equals(this.text)) {
                this.text = text2;
                List<String> texts = new ArrayList<>();
                int i = 0;

                while (i < text2.length()) {
                    int i2 = i + 1;
                    if (!Character.isDigit(text2.charAt(i))) {
                        while (i2 < text2.length() && !Character.isDigit(text2.charAt(i2))) {
                            i2++;
                        }
                    }

                    texts.add(text2.substring(i, i2));
                    i = i2;
                }

                while (this.getChildren().size() < texts.size()) {
                    Text text3 = new Text();
                    text3.getStyleClass().add("figure");
                    text3.setTextOrigin(VPos.CENTER);
                    this.getChildren().add(text3);
                }

                this.getChildren().remove(texts.size(), this.getChildren().size());

                for (int j = 0; j < texts.size(); j++) {
                    ((Text)this.getChildren().get(j)).setText(texts.get(j));
                }

                this.requestLayout();
            }
        }

        @Override
        protected double computePrefHeight(double d) {
            return this.getChildren().isEmpty() ? 0.0 : this.getChildren().get(0).getLayoutBounds().getHeight();
        }

        @Override
        protected double computeMinHeight(double d) {
            return this.computePrefHeight(d);
        }

        @Override
        protected void layoutChildren() {
            if (!this.getChildren().isEmpty()) {
                Font font = ((Text)this.getChildren().get(0)).getFont();
                if (font != this.font) {
                    this.font = font;
                    Text text2 = new Text();
                    text2.setFont(font);
                    this.digitWidth = 0.0;

                    for (char c = '0'; c <= '9'; c++) {
                        text2.setText(String.valueOf(c));
                        this.digitWidth = Math.max(this.digitWidth, text2.getLayoutBounds().getWidth());
                    }
                }

                Text text3 = (Text)this.getChildren().get(this.getChildren().size() - 1);
                double d = 0.0;
                if (!Character.isDigit(text3.getText().charAt(text3.getText().length() - 1))) {
                    Text text4 = new Text(text3.getText());
                    text4.setFont(font);
                    text4.setBoundsType(TextBoundsType.VISUAL);
                    d = text3.getLayoutBounds().getWidth() - text4.getLayoutBounds().getMaxX();
                }

                double d2 = this.getWidth() + d;
                double layoutY = this.getHeight() / 2.0;

                for (int i = this.getChildren().size() - 1; i >= 0; i--) {
                    Text text5 = (Text)this.getChildren().get(i);
                    double width = text5.getLayoutBounds().getWidth();
                    boolean flag = text5.getText().length() == 1 && Character.isDigit(text5.getText().charAt(0));
                    double d4 = flag ? this.digitWidth : width;
                    d2 -= d4;
                    text5.setLayoutX(d2 + (d4 - width) / 2.0);
                    text5.setLayoutY(layoutY);
                }
            }
        }
    }

    public static final class ToggleSwitch extends HBox {
        private static final double TRACK_WIDTH = 46.0;
        private static final double TRACK_HEIGHT = 28.0;
        private static final double THUMB_SIZE = 22.0;
        private static final double THUMB_INSET = 3.0;
        private static final Color THUMB_OFF_COLOR = Color.WHITE;
        private static final Color THUMB_ON_COLOR = Color.rgb(12, 12, 14);
        private final BooleanProperty selectedProperty = new SimpleBooleanProperty(false);
        private final DoubleProperty progress = new SimpleDoubleProperty();
        private final DoubleProperty stretch = new SimpleDoubleProperty();
        private final Rectangle track = new Rectangle(46.0, 28.0);
        private final Rectangle thumb = new Rectangle(22.0, 22.0);
        private final Spring progressSpring = new Spring(this.progress, 0.86, 0.3);
        private final Spring stretchSpring = new Spring(this.stretch, 1.0, 0.22);

        public ToggleSwitch(boolean flag) {
            this.getStyleClass().add("toggle-switch");
            this.setAlignment(Pos.CENTER_LEFT);
            this.setCursor(Cursor.HAND);
            this.setFocusTraversable(true);
            Rectangle rectangle = new Rectangle(46.0, 28.0);
            rectangle.setArcWidth(28.0);
            rectangle.setArcHeight(28.0);
            rectangle.setFill(Color.rgb(255, 255, 255, 0.09));
            rectangle.setStroke(Color.rgb(255, 255, 255, 0.14));
            rectangle.setStrokeWidth(1.0);
            this.track.setArcWidth(28.0);
            this.track.setArcHeight(28.0);
            this.track.setFill(Color.grayRgb(242));
            this.thumb.setArcWidth(22.0);
            this.thumb.setArcHeight(22.0);
            this.thumb.setEffect(new DropShadow(6.0, 0.0, 1.5, Color.rgb(0, 0, 0, 0.45)));
            this.thumb.setManaged(false);
            this.thumb.setLayoutY(3.0);
            Pane pane = new Pane(rectangle, this.track, this.thumb);
            pane.setMinSize(46.0, 28.0);
            pane.setPrefSize(46.0, 28.0);
            pane.setMaxSize(46.0, 28.0);
            this.getChildren().add(pane);
            this.progress.addListener((observableValue, number, number2) -> this.layoutThumb());
            this.stretch.addListener((observableValue2, number3, number4) -> this.layoutThumb());
            this.selectedProperty.set(flag);
            this.progressSpring.snap(flag ? 1.0 : 0.0);
            this.layoutThumb();
            this.selectedProperty.addListener((observableValue3, flag2, flag3) -> this.progressSpring.to(flag3 ? 1.0 : 0.0));
            this.addEventHandler(MouseEvent.MOUSE_PRESSED, mouseEvent -> this.stretchSpring.to(6.0));
            this.addEventHandler(MouseEvent.MOUSE_RELEASED, mouseEvent2 -> this.stretchSpring.to(0.0));
            this.setOnMouseClicked(mouseEvent3 -> this.toggle());
            this.addEventHandler(KeyEvent.KEY_PRESSED, keyEvent -> {
                if (keyEvent.getCode() == KeyCode.SPACE || keyEvent.getCode() == KeyCode.ENTER) {
                    this.toggle();
                    keyEvent.consume();
                }
            });
        }

        private void toggle() {
            this.setSelected(!this.isSelected());
            Sounds.play(this.isSelected() ? Sounds.Sound.TOGGLE_ON : Sounds.Sound.TOGGLE_OFF);
        }

        private void layoutThumb() {
            double opacity = Math.clamp(this.progress.get(), 0.0, 1.0);
            double width = 22.0 + this.stretch.get();
            this.thumb.setWidth(width);
            this.thumb.setLayoutX(3.0 + this.progress.get() * (40.0 - width));
            this.thumb.setFill(THUMB_OFF_COLOR.interpolate(THUMB_ON_COLOR, opacity));
            this.track.setOpacity(opacity);
        }

        public boolean isSelected() {
            return this.selectedProperty.get();
        }

        public void setSelected(boolean selected) {
            this.selectedProperty.set(selected);
        }

        public BooleanProperty selectedProperty() {
            return this.selectedProperty;
        }
    }

    private interface User32 extends Library {
        User32 INSTANCE = Native.load("user32", User32.class);

        boolean SystemParametersInfoW(int i, int i2, int[] ints, int i3);
    }
}
