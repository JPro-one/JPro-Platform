package one.jpro.platform.sticky;

import javafx.animation.AnimationTimer;
import javafx.application.Platform;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Shared plumbing for the JavaFX unit tests of the desktop-parity implementations (the
 * {@code one.jpro.platform.sticky.impl} classes). No TestFX: the toolkit is bootstrapped once with
 * {@link Platform#startup} and work runs on the JavaFX thread, with layout forced synchronously via
 * {@code root.applyCss()} + {@code root.layout()}. Tests that need render pulses show a stage
 * (Xvfb on CI).
 *
 * @author Tobias Horak
 */
public final class FxTestSupport {

    private static final long TIMEOUT_MS = 20_000;

    private FxTestSupport() {
        // test utility
    }

    /** Boots the JavaFX toolkit once; a no-op if it is already running. */
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
            latch.await();
        } catch (IllegalStateException alreadyStarted) {
            // Toolkit already initialized by an earlier test class.
        }
        // closing a test's stage must not stop the toolkit for later tests.
        Platform.setImplicitExit(false);
    }

    /**
     * Runs {@code action} on the JavaFX application thread and blocks until it completes, propagating
     * any {@link Throwable} it raises (so assertion failures surface as test failures) rather than
     * letting it vanish on the FX thread.
     */
    public static void onFx(FxAction action) {
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                done.countDown();
            }
        });
        await(done, "FX action");
        Throwable t = error.get();
        if (t instanceof AssertionError) {
            throw (AssertionError) t;
        }
        if (t != null) {
            throw new AssertionError("FX action threw", t);
        }
    }

    /** Blocks until a full pulse has completed. Needs a showing window. */
    public static void awaitPulse() {
        // the second tick comes after the first tick's pulse has finished.
        CountDownLatch ticks = new CountDownLatch(2);
        AnimationTimer timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                ticks.countDown();
                if (ticks.getCount() == 0) stop();
            }
        };
        onFx(timer::start);
        await(ticks, "JavaFX pulse");
        // let the second tick's pulse finish too.
        onFx(() -> { });
    }

    /**
     * Warns above 50% of the timeout and fails above 100%, but waits up to 200% to tell "too slow"
     * from "never".
     */
    private static void await(CountDownLatch latch, String what) {
        long start = System.nanoTime();
        boolean completed;
        try {
            completed = latch.await(2 * TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("interrupted waiting for " + what, e);
        }
        long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        if (!completed) {
            throw new AssertionError(what + " never completed (waited " + elapsed + "ms, timeout " + TIMEOUT_MS + "ms)");
        }
        if (elapsed > TIMEOUT_MS) {
            throw new AssertionError(what + " completed too late: " + elapsed + "ms, timeout " + TIMEOUT_MS + "ms");
        }
        if (elapsed > TIMEOUT_MS / 2) {
            System.out.println("WARNING: " + what + " took " + elapsed + "ms of the " + TIMEOUT_MS + "ms timeout");
        }
    }

    /** An FX-thread action that may throw a checked exception or an assertion failure. */
    @FunctionalInterface
    public interface FxAction {
        void run() throws Exception;
    }
}
