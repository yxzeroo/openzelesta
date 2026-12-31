package zelesta.topka.other.manager.events.orbit.listeners;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class ListenerUtil {
    private static final int BINARY_SEARCH_THRESHOLD = 8;

    public static IListener remove(List<IListener> iListeners, IListener iListener) {
        int priority = iListener.getPriority();

        for (int i = 0; i < iListeners.size(); i++) {
            IListener iListener2 = iListeners.get(i);
            if (iListener2 == iListener) {
                return iListeners.remove(i);
            }

            if (iListener2.getPriority() < priority) {
                break;
            }
        }

        return null;
    }

    public static boolean contains(List<IListener> iListeners, IListener iListener) {
        int priority = iListener.getPriority();

        for (IListener iListener2 : iListeners) {
            if (iListener2 == iListener) {
                return true;
            }

            if (iListener2.getPriority() < priority) {
                break;
            }
        }

        return false;
    }

    public static void insert(List<IListener> iListeners, IListener iListener) {
        int i = iListeners.size() < BINARY_SEARCH_THRESHOLD ? findInsertIndexLinear(iListeners, iListener) : findInsertIndexBinary(iListeners, iListener);
        iListeners.add(i, iListener);
    }

    private static int findInsertIndexLinear(List<IListener> iListeners, IListener iListener) {
        int i = iListeners.size();

        for (int j = 0; j < i; j++) {
            if (iListener.getPriority() > iListeners.get(j).getPriority()) {
                return j;
            }
        }

        return i;
    }

    private static int findInsertIndexBinary(List<IListener> iListeners, IListener iListener) {
        int i = 0;
        int i2 = iListeners.size() - 1;

        while (i <= i2) {
            int i3 = i + (i2 - i) / 2;
            IListener iListener2 = iListeners.get(i3);
            int i4 = Integer.compare(iListener.getPriority(), iListener2.getPriority());
            if (i4 == 0) {
                return i3;
            }

            if (i4 < 0) {
                i = i3 + 1;
            } else {
                i2 = i3 - 1;
            }
        }

        return i;
    }
}
