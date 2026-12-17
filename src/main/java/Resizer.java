import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.HashMap;
import java.util.Map;

/**
 * Keeps components at their original size while moving them proportionally as
 * their panel is resized, so the layout moves with the window instead of
 * staying pinned to fixed pixel positions.
 *
 * The panel must use a null layout (absolute positioning), which is what this
 * project uses.
 *
 * There are two ways to use it. Pick one:
 *
 * 1) Every component at once - call install() after all components have been
 *    added to the panel:
 *
 *        panel.setLayout(null);
 *        // ...create components and set their bounds...
 *        Resizer.install(panel);
 *
 * 2) One component at a time - call resize() from your own resize listener,
 *    passing the component's original (design-time) bounds:
 *
 *        panel.addComponentListener(new ComponentAdapter() {
 *            @Override
 *            public void componentResized(ComponentEvent e) {
 *                Resizer.resize(panel, myLabel, 100, 100, 150, 100);
 *            }
 *        });
 *
 * Both options record the panel size the first time it has a real size (its
 * design size) and use it as the reference for all later resizes. Calling both
 * for the same panel is harmless: both compute positions from the same original
 * bounds, so the result is the same.
 */
public final class Resizer {

    private static final String BASELINE_KEY = "Resizer.baseline";
    private static final String INSTALLED_KEY = "Resizer.installed";

    private Resizer() {
    }

    /**
     * Makes every component already added to {@code panel} keep its size and
     * move proportionally whenever the panel is resized.
     *
     * Call this once, after all components have been added to the panel.
     * Components added later are not tracked.
     */
    public static void install(JPanel panel) {
        if (Boolean.TRUE.equals(panel.getClientProperty(INSTALLED_KEY))) {
            return;
        }
        panel.putClientProperty(INSTALLED_KEY, Boolean.TRUE);

        // If the panel already has its real size, remember the current layout
        // as the reference. Otherwise remember it on the first resize event.
        if (hasSize(panel)) {
            panel.putClientProperty(BASELINE_KEY, captureBaseline(panel));
        }

        panel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                Baseline baseline = baselineOf(panel);
                if (baseline == null) {
                    if (hasSize(panel)) {
                        panel.putClientProperty(BASELINE_KEY, captureBaseline(panel));
                    }
                    return;
                }
                moveChildren(panel, baseline);
            }
        });
    }

    /**
     * Moves a single component proportionally to the panel's current size,
     * keeping the given original width and height.
     *
     * Call this from the panel's componentResized listener, passing the
     * component's original (design-time) bounds.
     */
    public static void resize(JPanel panel, JComponent component,
                              int originalX, int originalY,
                              int originalWidth, int originalHeight) {
        Baseline baseline = baselineOf(panel);
        if (baseline == null && hasSize(panel)) {
            baseline = captureBaseline(panel);
            panel.putClientProperty(BASELINE_KEY, baseline);
        }

        if (baseline == null) {
            component.setBounds(originalX, originalY, originalWidth, originalHeight);
            return;
        }

        component.setBounds(
                scale(originalX, panel.getWidth(), baseline.panelWidth),
                scale(originalY, panel.getHeight(), baseline.panelHeight),
                originalWidth,
                originalHeight);
    }

    private static void moveChildren(JPanel panel, Baseline baseline) {
        for (Map.Entry<Component, Rectangle> entry : baseline.bounds.entrySet()) {
            Component child = entry.getKey();
            Rectangle original = entry.getValue();
            child.setBounds(
                    scale(original.x, panel.getWidth(), baseline.panelWidth),
                    scale(original.y, panel.getHeight(), baseline.panelHeight),
                    original.width,
                    original.height);
        }
    }

    /** Records the panel's design size and the current bounds of its children. */
    private static Baseline captureBaseline(JPanel panel) {
        Baseline baseline = new Baseline(panel.getWidth(), panel.getHeight());
        for (Component child : panel.getComponents()) {
            baseline.bounds.put(child, child.getBounds());
        }
        return baseline;
    }

    private static Baseline baselineOf(JPanel panel) {
        return (Baseline) panel.getClientProperty(BASELINE_KEY);
    }

    private static boolean hasSize(JPanel panel) {
        return panel.getWidth() > 0 && panel.getHeight() > 0;
    }

    private static int scale(int value, int currentSize, int designSize) {
        return (int) Math.round(value * (currentSize / (double) designSize));
    }

    private static final class Baseline {
        final int panelWidth;
        final int panelHeight;
        final Map<Component, Rectangle> bounds = new HashMap<>();

        Baseline(int panelWidth, int panelHeight) {
            this.panelWidth = panelWidth;
            this.panelHeight = panelHeight;
        }
    }
}
