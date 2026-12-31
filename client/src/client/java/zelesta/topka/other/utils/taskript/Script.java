package zelesta.topka.other.utils.taskript;

import com.google.common.collect.Lists;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
@Getter
public class Script {
    private final ScriptTimer time = new ScriptTimer();
    private final List<DelayStep> scriptSteps = Lists.newCopyOnWriteArrayList();
    private final List<TickStep> scriptTickSteps = Lists.newCopyOnWriteArrayList();
    @Setter
    private int currentStepIndex;
    @Setter
    private int currentTickStepIndex;
    @Setter
    private boolean interrupt;
    private LoopStrategy loopStrategy = new CountedLoop(1);

    public Script() {
        this.cleanup();
    }

    public Script addStep(int i, ScriptAction scriptAction) {
        return this.addStep(i, scriptAction, () -> true, 0);
    }

    public Script addStep(int i, ScriptAction scriptAction, BooleanSupplier booleanSupplier) {
        return this.addStep(i, scriptAction, booleanSupplier, 0);
    }

    public Script addStep(int i, ScriptAction scriptAction, int i2) {
        return this.addStep(i, scriptAction, () -> true, i2);
    }

    public Script addStep(int delay, ScriptAction scriptAction, BooleanSupplier booleanSupplier, int priority) {
        this.scriptSteps.add(new DelayStep(delay, scriptAction, booleanSupplier, priority));
        Collections.sort(this.scriptSteps);
        return this;
    }

    public Script addTickStep(int i, ScriptAction scriptAction) {
        return this.addTickStep(i, scriptAction, () -> true, 0);
    }

    public Script addTickStep(int i, ScriptAction scriptAction, BooleanSupplier booleanSupplier) {
        return this.addTickStep(i, scriptAction, booleanSupplier, 0);
    }

    public Script addTickStep(int i, ScriptAction scriptAction, int i2) {
        return this.addTickStep(i, scriptAction, () -> true, i2);
    }

    public Script addTickStep(int i, ScriptAction scriptAction, BooleanSupplier booleanSupplier, int priority) {
        this.scriptTickSteps.add(new TickStep(i, scriptAction, booleanSupplier, priority));
        Collections.sort(this.scriptTickSteps);
        return this;
    }

    public void resetTime() {
        this.time.reset();
    }

    public void resetStepIndex() {
        this.currentStepIndex = 0;
        this.currentTickStepIndex = 0;
    }

    public Script cleanup() {
        this.scriptSteps.clear();
        this.scriptTickSteps.clear();
        this.resetTime();
        this.resetStepIndex();
        return this;
    }

    public void update() {
        if ((!this.scriptSteps.isEmpty() || !this.scriptTickSteps.isEmpty()) && !this.interrupt) {
            this.scriptSteps.forEach(helper -> {
                if (this.currentStepIndex < this.scriptSteps.size()) {
                    DelayStep scriptStep = this.scriptSteps.get(this.currentStepIndex);
                    if (scriptStep.condition().getAsBoolean() && this.time.finished(scriptStep.delay())) {
                        scriptStep.action().perform();
                        this.currentStepIndex++;
                        this.resetTime();
                        if (this.loopStrategy.shouldLoop(this.currentStepIndex, this.scriptSteps.size())) {
                            this.resetStepIndex();
                            this.loopStrategy.onLoop();
                        }
                    }
                }
            });
            this.scriptTickSteps.forEach(helper22 -> {
                if (this.currentTickStepIndex < this.scriptTickSteps.size()) {
                    TickStep scriptTickStep = this.scriptTickSteps.get(this.currentTickStepIndex);
                    if (scriptTickStep.condition().getAsBoolean() && scriptTickStep.ticks() <= 0) {
                        scriptTickStep.action().perform();
                        this.currentTickStepIndex++;
                        this.resetTime();
                        if (this.loopStrategy.shouldLoop(this.currentTickStepIndex, this.scriptTickSteps.size())) {
                            this.resetStepIndex();
                            this.loopStrategy.onLoop();
                        }
                    }

                    scriptTickStep.decrementTicks();
                }
            });
            this.currentStepIndex = Math.min(this.currentStepIndex, this.scriptSteps.size());
            this.currentTickStepIndex = Math.min(this.currentTickStepIndex, this.scriptTickSteps.size());
        }
    }

    public Script setLoopStrategy(LoopStrategy loopStrategy) {
        this.loopStrategy = loopStrategy;
        return this;
    }

    public boolean isFinished() {
        return this.currentStepIndex >= this.scriptSteps.size()
            && this.currentTickStepIndex >= this.scriptTickSteps.size()
            && !this.interrupt
            && this.loopStrategy.isFinished();
    }

    @Environment(EnvType.CLIENT)
    @Getter
    @Setter
    @Accessors(fluent = true)
    public static final class DelayStep implements Comparable<DelayStep> {
        private int delay;
        private ScriptAction action;
        private BooleanSupplier condition;
        private int priority;

        public DelayStep(int delay, ScriptAction action2, BooleanSupplier condition, int priority) {
            this.delay = delay;
            this.action = action2;
            this.condition = condition;
            this.priority = priority;
        }

        public int compareTo(DelayStep helper) {
            return Integer.compare(helper.priority(), this.priority());
        }
    }

    @Environment(EnvType.CLIENT)
    @Getter
    @Setter
    @Accessors(fluent = true)
    public static final class TickStep implements Comparable<TickStep> {
        private int ticks;
        private ScriptAction action;
        private BooleanSupplier condition;
        private int priority;

        public TickStep(int ticks2, ScriptAction action2, BooleanSupplier condition, int priority) {
            this.ticks = ticks2;
            this.action = action2;
            this.condition = condition;
            this.priority = priority;
        }

        public int compareTo(TickStep helper) {
            return Integer.compare(helper.priority(), this.priority());
        }

        public void decrementTicks() {
            this.ticks--;
        }
    }

    @Environment(EnvType.CLIENT)
    public static class CountedLoop implements LoopStrategy {
        private final int maxRepeats;
        private int repeats;

        public CountedLoop(int i) {
            this.maxRepeats = i - 1;
        }

        @Override
        public boolean shouldLoop(int i, int i2) {
            return i >= i2 && this.repeats < this.maxRepeats;
        }

        @Override
        public void onLoop() {
            this.repeats++;
        }

        @Override
        public boolean isFinished() {
            return this.repeats >= this.maxRepeats;
        }
    }

    @Environment(EnvType.CLIENT)
    public static class EndlessLoop implements LoopStrategy {
        @Override
        public boolean shouldLoop(int i, int i2) {
            return i >= i2;
        }

        @Override
        public void onLoop() {
        }

        @Override
        public boolean isFinished() {
            return false;
        }
    }

    @Environment(EnvType.CLIENT)
    public interface LoopStrategy {
        boolean shouldLoop(int i, int i2);

        void onLoop();

        boolean isFinished();
    }
}
