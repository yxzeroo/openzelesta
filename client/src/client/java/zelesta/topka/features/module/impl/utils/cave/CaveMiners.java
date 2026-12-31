package zelesta.topka.features.module.impl.utils.cave;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
final class CaveMiners {
    static final int CREW = Math.clamp((long)(Runtime.getRuntime().availableProcessors() / 4), 1, 3);
    static final int AHEAD = CREW * 3;
    private final LinkedBlockingQueue<Job> linkedBlockingQueue = new LinkedBlockingQueue<>();
    private final ConcurrentLinkedQueue<Result> concurrentLinkedQueue = new ConcurrentLinkedQueue<>();
    private final Runnable onResult;
    private final Thread[] minerThreads = new Thread[CREW];
    private volatile boolean stopped;
    private volatile boolean failureLogged;

    CaveMiners(Runnable onResult) {
        this.onResult = onResult;
    }

    void start() {
        for (int i = 0; i < CREW; i++) {
            this.minerThreads[i] = new Thread(this::mineGrounds, "Zelesta Cave Analyzer ground " + (i + 1));
            this.minerThreads[i].setDaemon(true);
            this.minerThreads[i].setPriority(1);
            this.minerThreads[i].start();
        }
    }

    void make(CaveWorld world, int cx, int cz) {
        this.linkedBlockingQueue.add(new Job(world, cx, cz));
    }

    void forget() {
        this.linkedBlockingQueue.clear();
    }

    Result next() {
        return this.concurrentLinkedQueue.poll();
    }

    void stop() {
        this.stopped = true;
        this.linkedBlockingQueue.clear();

        for (Thread thread : this.minerThreads) {
            if (thread != null) {
                thread.interrupt();
            }
        }
    }

    private void mineGrounds() {
        while (!this.stopped) {
            Job data;
            try {
                data = this.linkedBlockingQueue.take();
            } catch (InterruptedException exception) {
                return;
            }

            long nanoTime = System.nanoTime();
            CaveGround ground = null;

            try {
                ground = data.world.ground(data.cx, data.cz);
            } catch (Throwable throwable) {
                if (!this.failureLogged) {
                    this.failureLogged = true;
                    CaveLog.LOGGER.error("Cave Analyzer could not make the ground of chunk {} {}", new Object[]{data.cx, data.cz, throwable});
                }
            }

            this.concurrentLinkedQueue.add(new Result(data.world, data.cx, data.cz, ground, System.nanoTime() - nanoTime));
            this.onResult.run();
        }
    }

    @Environment(EnvType.CLIENT)
    private record Job(CaveWorld world, int cx, int cz) {
    }

    @Environment(EnvType.CLIENT)
    record Result(CaveWorld world, int cx, int cz, @Nullable CaveGround ground, long nanos) {
    }
}
