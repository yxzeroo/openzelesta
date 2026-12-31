package zelesta.hud.music;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import com.sun.jna.ptr.PointerByReference;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
final class WindowsMedia {
    static final int PLAY = 10;
    static final int PAUSE = 11;
    static final int NEXT = 16;
    static final int PREVIOUS = 17;
    private static final Logger LOGGER = LoggerFactory.getLogger("client/WindowsMedia");
    private static final String SESSION_MANAGER_CLASS = "Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager";
    private static final UUID SESSION_MANAGER_STATICS_IID = java.util.UUID.fromString("2050c4ee-11a0-57de-aed7-c97c70338245");
    private static final UUID ASYNC_INFO_IID = java.util.UUID.fromString("00000036-0000-0000-c000-000000000046");
    private static final UUID STREAM_IID = java.util.UUID.fromString("0000000c-0000-0000-c000-000000000046");
    private static final int STATUS_PLAYING = 4;
    private static final long TICKS_PER_SECOND = 10000000L;
    private static final long ASYNC_TIMEOUT_MILLIS = 1500L;
    private static final int MAX_THUMBNAIL_BYTES = 5242880;

    private WindowsMedia() {
    }

    static List<Line> sessions() {
        List<Line> lines = new ArrayList<>();
        forEachSession(
            (pointer, owner) -> {
                Pointer pointer2 = awaitResult(getObject(pointer, 7));

                try {
                    String title = getString(pointer2, 6);
                    if (title.isEmpty()) {
                        return false;
                    }

                    Pointer playback = getObject(pointer, 9);
                    boolean playing;

                    try {
                        IntByReference status = new IntByReference();
                        callMethod(playback, 7, status);
                        playing = status.getValue() == STATUS_PLAYING;
                    } finally {
                        release(playback);
                    }

                    Pointer timeline = getObject(pointer, 8);

                    try {
                        long start = getLong(timeline, 6);
                        lines.add(
                            new Line(
                                owner,
                                title,
                                getString(pointer2, 9),
                                playing,
                                (getLong(timeline, PLAY) - start) / 10000000L,
                                (getLong(timeline, 7) - start) / 10000000L
                            )
                        );
                    } finally {
                        release(timeline);
                    }
                } finally {
                    release(pointer2);
                }

                return false;
            }
        );
        return lines;
    }

    static byte[] artwork(String text) {
        byte[][] bytes = new byte[1][];
        forEachSession((pointer, text2) -> {
            if (!text2.equals(text)) {
                return false;
            }

            Pointer pointer2 = awaitResult(getObject(pointer, 7));

            try {
                PointerByReference pointerByReference = new PointerByReference();
                callMethod(pointer2, 15, pointerByReference);
                if (pointerByReference.getValue() != null) {
                    try {
                        bytes[0] = readThumbnail(pointerByReference.getValue());
                    } finally {
                        release(pointerByReference.getValue());
                    }
                }
            } finally {
                release(pointer2);
            }

            return true;
        });
        return bytes[0];
    }

    static boolean command(String text, int i) {
        boolean[] flags = new boolean[1];
        forEachSession((pointer, text2) -> {
            if (!text2.equals(text)) {
                return false;
            }

            release(getObject(pointer, i));
            flags[0] = true;
            return true;
        });
        return flags[0];
    }

    private static void forEachSession(VisitFunction visitFunction) {
        combaseFunction("RoInitialize").invokeInt(new Object[]{1});
        Pointer pointer = createHString(SESSION_MANAGER_CLASS);
        PointerByReference pointerByReference = new PointerByReference();

        try {
            checkResult(combaseFunction("RoGetActivationFactory").invokeInt(new Object[]{pointer, toGuid(SESSION_MANAGER_STATICS_IID), pointerByReference}));
        } finally {
            combaseFunction("WindowsDeleteString").invokeInt(new Object[]{pointer});
        }

        Pointer pointer2;
        try {
            pointer2 = awaitResult(getObject(pointerByReference.getValue(), 6));
        } finally {
            release(pointerByReference.getValue());
        }

        try {
            Pointer pointer3 = getObject(pointer2, 7);

            try {
                IntByReference intByReference = new IntByReference();
                callMethod(pointer3, 7, intByReference);

                for (int i = 0; i < intByReference.getValue(); i++) {
                    try {
                        PointerByReference pointerByReference2 = new PointerByReference();
                        callMethod(pointer3, 6, i, pointerByReference2);

                        try {
                            if (visitFunction.visit(pointerByReference2.getValue(), getString(pointerByReference2.getValue(), 6))) {
                                return;
                            }
                        } finally {
                            release(pointerByReference2.getValue());
                        }
                    } catch (IllegalStateException exception) {
                        LOGGER.debug("Media session closed while being read", exception);
                    }
                }
            } finally {
                release(pointer3);
            }
        } finally {
            release(pointer2);
        }
    }

    private static byte[] readThumbnail(Pointer pointer) {
        Pointer pointer2 = awaitResult(getObject(pointer, 6));

        byte[] png;
        try {
            PointerByReference pointerByReference = new PointerByReference();
            checkResult(
                NativeLibrary.getInstance("shcore")
                    .getFunction("CreateStreamOverRandomAccessStream")
                    .invokeInt(new Object[]{pointer2, toGuid(STREAM_IID), pointerByReference})
            );

            try {
                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

                try (Memory memory = new Memory(65536L)) {
                    IntByReference intByReference = new IntByReference();

                    do {
                        checkResult(
                            vtableFunction(pointerByReference.getValue(), 3).invokeInt(new Object[]{pointerByReference.getValue(), memory, (int)memory.size(), intByReference})
                        );
                        byteArrayOutputStream.write(memory.getByteArray(0L, intByReference.getValue()), 0, intByReference.getValue());
                    } while (intByReference.getValue() > 0 && byteArrayOutputStream.size() <= MAX_THUMBNAIL_BYTES);
                }

                png = toPng(byteArrayOutputStream.toByteArray());
            } finally {
                release(pointerByReference.getValue());
            }
        } finally {
            release(pointer2);
        }

        return png;
    }

    private static byte[] toPng(byte[] bytes) {
        try {
            BufferedImage bufferedImage = ImageIO.read(new ByteArrayInputStream(bytes));
            if (bufferedImage == null) {
                return null;
            }

            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            ImageIO.write(bufferedImage, "png", byteArrayOutputStream);
            return byteArrayOutputStream.toByteArray();
        } catch (IOException exception) {
            return null;
        }
    }

    private static Pointer awaitResult(Pointer pointer) {
        try {
            PointerByReference info = new PointerByReference();
            callMethod(pointer, 0, toGuid(ASYNC_INFO_IID), info);

            try {
                IntByReference status = new IntByReference();
                long deadline = System.nanoTime() + 1500000000L;

                while (true) {
                    callMethod(info.getValue(), 7, status);
                    if (status.getValue() != 0) {
                        if (status.getValue() != 1) {
                            throw new IllegalStateException("Windows media request failed with status " + status.getValue());
                        }

                        break;
                    }

                    if (System.nanoTime() > deadline) {
                        throw new IllegalStateException("Windows media request timed out");
                    }

                    try {
                        Thread.sleep(2L);
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(exception);
                    }
                }
            } finally {
                release(info.getValue());
            }

            return getObject(pointer, 8);
        } finally {
            release(pointer);
        }
    }

    private static Pointer getObject(Pointer pointer, int i) {
        PointerByReference pointerByReference = new PointerByReference();
        callMethod(pointer, i, pointerByReference);
        if (pointerByReference.getValue() == null) {
            throw new IllegalStateException("Windows media returned nothing");
        } else {
            return pointerByReference.getValue();
        }
    }

    private static long getLong(Pointer pointer, int i) {
        LongByReference longByReference = new LongByReference();
        callMethod(pointer, i, longByReference);
        return longByReference.getValue();
    }

    private static String getString(Pointer pointer, int i) {
        PointerByReference pointerByReference = new PointerByReference();
        callMethod(pointer, i, pointerByReference);
        if (pointerByReference.getValue() == null) {
            return "";
        }

        try {
            IntByReference intByReference = new IntByReference();
            Pointer pointer2 = combaseFunction("WindowsGetStringRawBuffer").invokePointer(new Object[]{pointerByReference.getValue(), intByReference});
            return new String(pointer2.getCharArray(0L, intByReference.getValue()));
        } finally {
            combaseFunction("WindowsDeleteString").invokeInt(new Object[]{pointerByReference.getValue()});
        }
    }

    private static Pointer createHString(String text) {
        PointerByReference pointerByReference = new PointerByReference();
        checkResult(combaseFunction("WindowsCreateString").invokeInt(new Object[]{new WString(text), text.length(), pointerByReference}));
        return pointerByReference.getValue();
    }

    private static Memory toGuid(UUID uuid) {
        Memory memory = new Memory(16L);
        long mostSignificantBits = uuid.getMostSignificantBits();
        memory.setInt(0L, (int)(mostSignificantBits >>> 32));
        memory.setShort(4L, (short)(mostSignificantBits >>> NEXT));
        memory.setShort(6L, (short)mostSignificantBits);

        for (int i = 0; i < 8; i++) {
            memory.setByte(8 + i, (byte)(uuid.getLeastSignificantBits() >>> 56 - 8 * i));
        }

        return memory;
    }

    private static Function combaseFunction(String text) {
        return NativeLibrary.getInstance("combase").getFunction(text);
    }

    private static Function vtableFunction(Pointer pointer, int i) {
        return Function.getFunction(pointer.getPointer(0L).getPointer((long)i * Native.POINTER_SIZE));
    }

    private static void callMethod(Pointer pointer, int i, Object... objects) {
        Object[] objects2 = new Object[objects.length + 1];
        objects2[0] = pointer;
        System.arraycopy(objects, 0, objects2, 1, objects.length);
        checkResult(vtableFunction(pointer, i).invokeInt(objects2));
    }

    private static void checkResult(int i) {
        if (i < 0) {
            throw new IllegalStateException("Windows media call failed: 0x" + Integer.toHexString(i));
        }
    }

    private static void release(Pointer pointer) {
        if (pointer != null) {
            vtableFunction(pointer, 2).invokeInt(new Object[]{pointer});
        }
    }

    @Environment(EnvType.CLIENT)
    record Line(String owner, String title, String artist, boolean playing, long positionSeconds, long durationSeconds) {
    }

    @Environment(EnvType.CLIENT)
    private interface VisitFunction {
        boolean visit(Pointer pointer, String text);
    }
}
