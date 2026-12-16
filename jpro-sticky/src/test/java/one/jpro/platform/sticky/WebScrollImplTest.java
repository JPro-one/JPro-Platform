package one.jpro.platform.sticky;

import com.jpro.webapi.JSVariable;
import com.jpro.webapi.WebAPI;
import com.jpro.webapi.WebAPIConsumer;
import com.jpro.webapi.js.JS;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;

/**
 * Headless JavaFX test of the web compositor path
 * ({@link one.jpro.platform.sticky.impl.WebScrollImpl}) selected by
 * {@link one.jpro.platform.sticky.impl.ScrollDispatcher} when {@link WebAPI#isBrowser()} is true.
 * <p>
 * The compositor motion itself is driven by injected CSS in the browser and cannot run headless, so
 * this does not assert pixel positions (that is verified manually on {@code ScrollSample}). What it
 * does exercise is the shared reparenting <em>lifecycle</em>: the node is lifted into the overlay,
 * and, after its flow subtree leaves the scene and later returns (a route navigate-away / back), it
 * is re-pinned rather than orphaned in plain flow. {@link WebAPI} is stubbed just enough to let
 * install / sync / teardown run: {@code getWebAPI} delivers a mock synchronously and the mock answers
 * the viewport, element, and {@code js().execute} calls the compositor path makes.
 *
 * @author Tobias Horak
 */
class WebScrollImplTest {

    private static final Rectangle2D VIEWPORT = new Rectangle2D(0, 0, 400, 600);

    @BeforeAll
    static void initToolkit() throws InterruptedException {
        FxTestSupport.startToolkit();
    }

    private static void layout(Parent root) {
        root.applyCss();
        root.layout();
    }

    /** A browser-mode {@link WebAPI} stub wired to deliver itself and answer the compositor's calls. */
    private static WebAPI stubBrowser(MockedStatic<WebAPI> web) {
        web.when(WebAPI::isBrowser).thenReturn(true);
        final WebAPI api = Mockito.mock(WebAPI.class);
        Mockito.when(api.js()).thenReturn(Mockito.mock(JS.class));
        final ReadOnlyObjectProperty<Rectangle2D> viewport = new SimpleObjectProperty<>(VIEWPORT);
        Mockito.when(api.browserViewport()).thenReturn(viewport);
        Mockito.when(api.getBrowserViewport()).thenReturn(VIEWPORT);
        final JSVariable element = Mockito.mock(JSVariable.class);
        Mockito.when(element.getName()).thenReturn("window.__jproStickyTestElement");
        Mockito.when(api.getElement(any(Node.class))).thenReturn(element);
        // getWebAPI(node, consumer) is static void: deliver the stub synchronously so attach() runs inline.
        web.when(() -> WebAPI.getWebAPI(any(Node.class), any(WebAPIConsumer.class)))
                .thenAnswer(invocation -> {
                    invocation.getArgument(1, WebAPIConsumer.class).consume(api);
                    return null;
                });
        return api;
    }

    private static boolean inOverlay(Node node) {
        // a web pin is mounted inside its own span, which is the overlay's child.
        for (Node p = node.getParent(); p != null; p = p.getParent()) {
            if (p instanceof Group && "jpro-sticky-overlay".equals(p.getId())) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------------
    // Re-mount (route navigate away, then back): the web-pinned node must re-pin on re-entry, not be
    // left orphaned in plain flow with getScrollPosition() still reporting FIXED.
    // ---------------------------------------------------------------------

    @Test
    void webFixedReAttachesWhenTheRouteReturnsToTheScene() {
        final Label[] nodeRef = new Label[1];
        final VBox[] parentRef = new VBox[1];
        final StackPane[] rootRef = new StackPane[1];

        // Pin in browser mode, then unmount the route (parent holding the placeholder leaves the scene).
        FxTestSupport.onFx(() -> {
            try (MockedStatic<WebAPI> web = Mockito.mockStatic(WebAPI.class)) {
                stubBrowser(web);

                Label node = new Label("fixed");
                VBox parent = new VBox(node);
                StackPane root = new StackPane(parent);
                new Scene(root, 400, 600);
                layout(root);

                Scroll.setFixedPosition(node, Side.TOP, 0);
                layout(root);
                assertTrue(inOverlay(node), "web fixed node should start mounted in the overlay");

                nodeRef[0] = node;
                parentRef[0] = parent;
                rootRef[0] = root;

                root.getChildren().remove(parent); // navigate away
            }
        });

        // The guarded teardown (route unmount -> dispatcher detach) has now run. Navigate back.
        FxTestSupport.onFx(() -> {
            try (MockedStatic<WebAPI> web = Mockito.mockStatic(WebAPI.class)) {
                stubBrowser(web);
                rootRef[0].getChildren().add(parentRef[0]); // navigate back; scene re-entry re-installs inline
                layout(rootRef[0]);
            }
        });

        // The node must be pinned again: re-selected and re-installed into the overlay.
        FxTestSupport.onFx(() -> {
            assertEquals(ScrollPosition.FIXED, Scroll.getScrollPosition(nodeRef[0]),
                    "position mode should survive a route round-trip");
            assertTrue(inOverlay(nodeRef[0]),
                    "returning to the scene must re-pin the web node into the overlay, not leave it in plain flow");
        });
    }

    // ---------------------------------------------------------------------
    // A page-level sticky header is reparented into the overlay and must leave a placeholder that
    // RESERVES its height in the flow slot (README: "leaving a placeholder in its original layout
    // slot"), or the following content is laid out behind the header. Regression guard: the reservation
    // must be set in a clean context, not only from the first sync (which runs during a layout pass,
    // where its setPrefHeight is dropped).
    // ---------------------------------------------------------------------

    @Test
    void webPageLevelStickyLeavesAHeightReservingPlaceholder() {
        final double[] r = new double[3]; // [headerHeight, placeholderHeight, belowTop]

        FxTestSupport.onFx(() -> {
            try (MockedStatic<WebAPI> web = Mockito.mockStatic(WebAPI.class)) {
                stubBrowser(web);

                Label header = new Label("HEADER");
                header.setMinHeight(48);
                header.setMaxWidth(Double.MAX_VALUE);
                Region below = new Region();
                below.setPrefHeight(30);
                VBox content = new VBox(header, below);
                // A few rows, but the column stays SHORTER than the 600px scene: an over-full VBox shrinks
                // every child to fit (a scrolling browser page never does), which would mask the reservation.
                for (int i = 0; i < 3; i++) {
                    Region row = new Region();
                    row.setPrefHeight(50);
                    content.getChildren().add(row);
                }
                StackPane root = new StackPane(content);
                root.setAlignment(Pos.TOP_LEFT);
                new Scene(root, 400, 600);

                // a window-less scene gets no pulses, so the pin mounts right away only on a clean layout.
                // twice, because a Label asks for another layout during its first one. pinning before the
                // first layout is covered with a shown stage below.
                layout(root);
                layout(root);
                Scroll.setStickyPosition(header, Side.TOP, 0);
                assertTrue(inOverlay(header), "the sticky header should be mounted into the overlay");
                // pump several passes, as a running app's pulses would, so any deferred re-sync settles.
                for (int i = 0; i < 5; i++) layout(root);

                final Region placeholder = (Region) content.getChildren().get(0);
                r[0] = header.getLayoutBounds().getHeight(); // now laid out (in the overlay): its real height
                r[1] = placeholder.getHeight();
                r[2] = below.localToScene(0, 0).getY();
            }
        });

        assertEquals(r[0], r[1], 0.5,
                "page-level sticky must reserve the header height in its flow slot (else content hides behind it)");
        assertTrue(r[2] >= r[0] - 0.5,
                "content below a page-level sticky header must start at/after the header height, not behind it");
    }

    @Test
    void webStickyStuckStateResetsWhenTheRouteLeavesTheScene() {
        final Label[] nodeRef = new Label[1];

        FxTestSupport.onFx(() -> {
            try (MockedStatic<WebAPI> web = Mockito.mockStatic(WebAPI.class)) {
                web.when(WebAPI::isBrowser).thenReturn(true);
                final WebAPI api = Mockito.mock(WebAPI.class);
                Mockito.when(api.js()).thenReturn(Mockito.mock(JS.class));
                // A mutable viewport so we can simulate a native scroll; getBrowserViewport() reads it live.
                final SimpleObjectProperty<Rectangle2D> viewport = new SimpleObjectProperty<>(VIEWPORT);
                Mockito.when(api.browserViewport()).thenReturn(viewport);
                Mockito.when(api.getBrowserViewport()).thenAnswer(inv -> viewport.get());
                final JSVariable element = Mockito.mock(JSVariable.class);
                Mockito.when(element.getName()).thenReturn("window.__jproStickyTestElement");
                Mockito.when(api.getElement(any(Node.class))).thenReturn(element);
                web.when(() -> WebAPI.getWebAPI(any(Node.class), any(WebAPIConsumer.class)))
                        .thenAnswer(inv -> {
                            inv.getArgument(1, WebAPIConsumer.class).consume(api);
                            return null;
                        });

                Label header = new Label("HEADER");
                header.setPrefHeight(40);
                VBox content = new VBox(header); // tall containing block so the pin does not release early
                for (int i = 0; i < 40; i++) {
                    Region row = new Region();
                    row.setPrefHeight(50);
                    content.getChildren().add(row);
                }
                StackPane root = new StackPane(content);
                root.setAlignment(Pos.TOP_LEFT); // keep the flow top at scene y = 0, so scrolling drives the pin
                new Scene(root, 400, 600);
                // twice: a Label asks for another layout during its first one, and a pin mounts right away
                // only on a clean layout (a window-less scene gets no pulse to mount it on).
                layout(root);
                layout(root);

                // STICKY, browser, no ScrollPane ancestor -> WebScrollImpl (the reparenting path with a stuck sink).
                Scroll.setStickyPosition(header, Side.TOP, 0);
                layout(root);

                // Simulate a native scroll down: the viewport top passes the header's flow top, so the server
                // pin lifts it off its natural position -> stuck.
                viewport.set(new Rectangle2D(0, 200, 400, 600));
                layout(root);
                assertTrue(Scroll.isStuck(header), "scrolled past its flow top, the sticky header should read stuck");

                nodeRef[0] = header;
                root.getChildren().remove(content); // navigate away: the flow slot (placeholder) leaves the scene
            }
        });

        // After the guarded detach runs, the node is no longer pinned; its stuck channel must reflect that.
        FxTestSupport.onFx(() ->
                assertFalse(Scroll.isStuck(nodeRef[0]),
                        "a node whose route left the scene is not pinned; its stuck state must reset to false"));
    }

    // ---------------------------------------------------------------------
    // A sticky node pinned before its first layout (a page being built on navigation) must reach the
    // overlay already sized and placed at its flow slot, and stay there while the placeholder takes
    // over. Mounting it first and placing it a pulse later left one rendered frame with the node at
    // the overlay origin: the header flashed in the top left corner on every navigation.
    // ---------------------------------------------------------------------

    /** The page used by the stage tests: a 30px row, the 40px header, then rows. Shorter than the scene. */
    private static VBox pageWithHeaderAt30(Label header) {
        header.setPrefHeight(40);
        header.setMaxWidth(Double.MAX_VALUE);
        Region spacer = new Region();
        spacer.setPrefHeight(30);
        VBox content = new VBox(spacer, header);
        // shorter than the scene: an over-full VBox shrinks its children, which moves the flow slot.
        for (int i = 0; i < 5; i++) {
            Region row = new Region();
            row.setPrefHeight(50);
            content.getChildren().add(row);
        }
        return content;
    }

    /** Shows {@code scene} in a stage, so it gets pulses. */
    private static Stage show(Scene scene) {
        Stage stage = new Stage();
        stage.setScene(scene);
        stage.show();
        return stage;
    }

    @Test
    void webStickyPinnedBeforeLayoutIsPlacedInTheSamePulseItMounts() throws InterruptedException {
        final Stage[] stageRef = new Stage[1];
        final MockedStatic<?>[] webRef = new MockedStatic<?>[1];
        // per pulse in which the header sits in the overlay:
        // [width, sceneX, sceneY, flowWidth, placeholderHeight, nextRowY].
        final List<double[]> pulses = new CopyOnWriteArrayList<>();
        final CountDownLatch settled = new CountDownLatch(4);
        try {
            FxTestSupport.onFx(() -> {
                // the WebAPI stub must outlive this action, so pulses after it still see the browser.
                MockedStatic<WebAPI> web = Mockito.mockStatic(WebAPI.class);
                webRef[0] = web;
                stubBrowser(web);

                Label header = new Label("HEADER");
                VBox content = pageWithHeaderAt30(header);
                Region nextRow = (Region) content.getChildren().get(2);
                StackPane root = new StackPane(content);
                root.setAlignment(Pos.TOP_LEFT);
                Scene scene = new Scene(root, 400, 600);

                // pinned before any layout, as a page built on navigation does.
                Scroll.setStickyPosition(header, Side.TOP, 0);

                // registered after the pin, so it runs after the pin's own post-layout listener: it sees
                // the state each pulse renders.
                scene.addPostLayoutPulseListener(() -> {
                    if (inOverlay(header)) {
                        pulses.add(new double[]{header.getWidth(),
                                header.localToScene(0, 0).getX(), header.localToScene(0, 0).getY(),
                                content.getWidth(), ((Region) content.getChildren().get(1)).getHeight(),
                                nextRow.localToScene(0, 0).getY()});
                        settled.countDown();
                    }
                });
                stageRef[0] = show(scene);
            });
            // keep pulses with a layout pass coming, so the pulses after the mount are recorded too.
            for (int i = 0; i < 20 && settled.getCount() > 0; i++) {
                FxTestSupport.onFx(() -> {
                    javafx.application.Platform.requestNextPulse();
                    ((Region) stageRef[0].getScene().getRoot()).requestLayout();
                });
                Thread.sleep(50);
            }

            assertTrue(settled.await(5, TimeUnit.SECONDS),
                    "the sticky header should be mounted into the overlay and stay there over several pulses");
            for (int i = 0; i < pulses.size(); i++) {
                final double[] p = pulses.get(i);
                final String when = i == 0 ? "in the pulse it mounts" : "in pulse " + (i + 1) + " after the mount";
                assertEquals(p[3], p[0], 0.5, when + ", the header must have its flow width");
                assertEquals(0, p[1], 0.5, when + ", the header must sit at its flow x");
                assertEquals(30, p[2], 0.5, when + ", the header must sit at its flow y");
                if (i > 0) {
                    // the placeholder gets its first layout in the pulse after the mount.
                    assertEquals(40, p[4], 0.5, when + ", the placeholder must reserve the header height");
                    assertEquals(70, p[5], 0.5, when + ", the content below must start under the header");
                }
            }
        } finally {
            FxTestSupport.onFx(() -> {
                if (stageRef[0] != null) {
                    stageRef[0].close();
                }
                if (webRef[0] != null) {
                    webRef[0].close();
                }
            });
        }
    }

    @Test
    void webStickyClearedBeforeItsFirstLayoutIsNeverMounted() throws InterruptedException {
        final Stage[] stageRef = new Stage[1];
        final MockedStatic<?>[] webRef = new MockedStatic<?>[1];
        final Label[] headerRef = new Label[1];
        try {
            FxTestSupport.onFx(() -> {
                MockedStatic<WebAPI> web = Mockito.mockStatic(WebAPI.class);
                webRef[0] = web;
                stubBrowser(web);

                Label header = new Label("HEADER");
                StackPane root = new StackPane(pageWithHeaderAt30(header));
                root.setAlignment(Pos.TOP_LEFT);
                Scene scene = new Scene(root, 400, 600);

                // pinned and cleared again before any layout: the pending mount must be cancelled.
                Scroll.setStickyPosition(header, Side.TOP, 0);
                Scroll.clearScrollPosition(header);
                headerRef[0] = header;
                stageRef[0] = show(scene);
            });
            // let a few pulses run.
            for (int i = 0; i < 5; i++) {
                FxTestSupport.onFx(() -> javafx.application.Platform.requestNextPulse());
                Thread.sleep(50);
            }
            FxTestSupport.onFx(() -> {
                assertFalse(inOverlay(headerRef[0]), "a pin cleared before its first layout must never mount");
                assertEquals(30, headerRef[0].localToScene(0, 0).getY(), 0.5,
                        "the cleared header must stay in its flow slot");
            });
        } finally {
            FxTestSupport.onFx(() -> {
                if (stageRef[0] != null) {
                    stageRef[0].close();
                }
                if (webRef[0] != null) {
                    webRef[0].close();
                }
            });
        }
    }
}
