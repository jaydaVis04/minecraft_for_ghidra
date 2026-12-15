// Decorate Function Graph blocks as redstone devices. Run again to restore them.
// @category Overworld
// @menupath Window.Toggle Redstone Graph Skin

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import docking.GenericHeader;
import generic.theme.GThemeValueMap;
import generic.theme.ThemeManager;
import ghidra.app.script.GhidraScript;
import ghidra.app.plugin.core.functiongraph.FGProvider;
import ghidra.app.plugin.core.functiongraph.graph.vertex.FGVertex;

public class ToggleRedstoneGraphSkin extends GhidraScript {
    private static final String KEY = "overworld.redstone.graph.restore";

    @Override public void run() throws Exception {
        if (state.getTool() == null) {
            printerr("Open Function Graph in CodeBrowser first.");
            return;
        }
        Path root = getSourceFile().getFile(false).toPath().getParent().getParent();
        Runnable change = () -> {
            if (!(state.getTool().getComponentProvider("Function Graph") instanceof FGProvider provider)) {
                printerr("Open Window > Function Graph, then run this script again.");
                return;
            }
            JComponent panel = provider.getComponent();
            Object existing = panel.getClientProperty(KEY);
            if (existing instanceof Runnable restore) {
                restore.run();
                println("Redstone graph skin removed.");
                return;
            }
            GThemeValueMap colors = ThemeManager.getInstance().getCurrentValues();
            if (colors.getColor("color.overworld.redstone_selected") == null) {
                printerr("Import and select the updated OverworldWorkbench.theme.zip first.");
                return;
            }
            try {
                new Session(provider, new Assets(root), colors).start();
                println("Redstone graph skin enabled. Selection/focus lights the devices; this is not execution tracing.");
            } catch (Exception error) {
                printerr("Unable to load redstone assets: " + error.getMessage());
            }
        };
        if (SwingUtilities.isEventDispatchThread()) change.run();
        else SwingUtilities.invokeAndWait(change);
    }

    private static final class Session implements Runnable {
        final FGProvider provider;
        final JComponent panel;
        final Assets assets;
        final GThemeValueMap colors;
        final Map<FGVertex, Runnable> nodes = new IdentityHashMap<>();
        final javax.swing.Timer timer;
        final Border original, frame;
        boolean stopped;

        Session(FGProvider provider, Assets assets, GThemeValueMap colors) {
            this.provider = provider; this.panel = provider.getComponent();
            this.assets = assets; this.colors = colors;
            original = panel.getBorder();
            frame = createFrame(original, assets, colors);
            timer = new javax.swing.Timer(750, e -> {
                try { refresh(); }
                catch (RuntimeException error) {
                    run();
                    ghidra.util.Msg.warn(this, "Redstone skin stopped after graph changed: " + error);
                }
            });
            timer.setCoalesce(true);
        }

        void start() {
            panel.putClientProperty(KEY, this); // Runnable survives Script Manager class reloads.
            panel.setBorder(frame); panel.revalidate(); panel.repaint();
            try { refresh(); timer.start(); }
            catch (RuntimeException error) { run(); throw error; }
        }

        void refresh() {
            if (stopped) return;
            if (provider.isDisposed() || !provider.isInTool()) { run(); return; }
            if (!provider.isVisible()) return;
            var graph = provider.getView().getVisualGraph();
            Set<FGVertex> current = Collections.newSetFromMap(new IdentityHashMap<>());
            if (graph != null) current.addAll(graph.getVertices());
            var iterator = nodes.entrySet().iterator();
            while (iterator.hasNext()) {
                var item = iterator.next();
                if (!current.contains(item.getKey())) { item.getValue().run(); iterator.remove(); }
            }
            for (FGVertex vertex : current) {
                if (nodes.containsKey(vertex)) continue;
                JComponent component = vertex.getComponent();
                GenericHeader header = findHeader(component);
                if (header == null) continue;
                String device = vertex.isEntry() ? "torch" :
                    vertex.getFlowType() != null && vertex.getFlowType().isTerminal() ? "lamp" : "repeater";
                Icon icon = assets.device(device, () -> vertex.isEntry() || vertex.isSelected() || vertex.isFocused());
                nodes.put(vertex, decorateNode(component, findTitle(header, header.getTitle()), icon, colors));
            }
        }

        @Override public void run() {
            if (stopped) return;
            stopped = true; timer.stop();
            for (Runnable restore : nodes.values()) restore.run();
            nodes.clear();
            if (panel.getBorder() == frame) panel.setBorder(original);
            panel.putClientProperty(KEY, null);
            panel.revalidate(); panel.repaint();
        }
    }

    private static GenericHeader findHeader(Container parent) {
        for (Component child : parent.getComponents()) {
            if (child instanceof GenericHeader header) return header;
            if (child instanceof Container nested) {
                GenericHeader result = findHeader(nested);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static JLabel findTitle(Container parent, String title) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JLabel label && Objects.equals(label.getText(), title)) return label;
            if (child instanceof Container nested) {
                JLabel result = findTitle(nested, title);
                if (result != null) return result;
            }
        }
        return null;
    }

    /** Used by the live adapter and headless tests. Does not change vertex geometry. */
    public static Runnable decorateNode(JComponent node, JLabel title, Icon icon, GThemeValueMap colors) {
        Icon previousIcon = title == null ? null : title.getIcon();
        Border original = node.getBorder();
        Insets originalInsets = node.getInsets();
        Border frame = new AbstractBorder() {
            @Override public Insets getBorderInsets(Component c) { return (Insets) originalInsets.clone(); }
            @Override public Insets getBorderInsets(Component c, Insets value) {
                value.set(originalInsets.top, originalInsets.left, originalInsets.bottom, originalInsets.right);
                return value;
            }
            @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int w, int h) {
                Graphics g = graphics.create(x, y, w, h);
                try {
                    g.setColor(color(colors, "muted")); g.fillRect(0, 0, w, originalInsets.top);
                    g.setColor(color(colors, "edge")); g.fillRect(0, 0, originalInsets.left, h);
                    g.setColor(color(colors, "redstone"));
                    g.fillRect(w - originalInsets.right, 0, originalInsets.right, h);
                    g.fillRect(0, h - originalInsets.bottom, w, originalInsets.bottom);
                } finally { g.dispose(); }
            }
        };
        node.setBorder(frame);
        if (title != null) title.setIcon(icon);
        node.repaint();
        return () -> {
            if (node.getBorder() == frame) node.setBorder(original);
            if (title != null && title.getIcon() == icon) title.setIcon(previousIcon);
            node.repaint();
        };
    }

    public static final class Assets {
        final Map<String, BufferedImage> icons = new HashMap<>();
        final Font font;
        public Assets(Path root) throws Exception {
            font = Font.createFont(Font.TRUETYPE_FONT, root.resolve("assets/fonts/Monocraft.ttf").toFile());
            for (String name : new String[] { "repeater", "repeater-off", "torch", "torch-off", "lamp", "lamp-off", "comparator", "lever" }) {
                BufferedImage image = ImageIO.read(root.resolve("assets/icons/export/overworld-" + name + "-16.png").toFile());
                if (image == null) throw new IllegalArgumentException("Unreadable icon " + name);
                icons.put(name, image);
            }
        }
        public Icon device(String name, BooleanSupplier powered) {
            return new Icon() {
                public int getIconWidth() { return 16; }
                public int getIconHeight() { return 16; }
                public void paintIcon(Component c, Graphics g, int x, int y) {
                    g.drawImage(icons.get(name + (powered.getAsBoolean() ? "" : "-off")), x, y, null);
                }
            };
        }
    }

    private static Color color(GThemeValueMap colors, String name) {
        return Objects.requireNonNull(colors.getResolvedColor("color.overworld." + name));
    }

    public static Border createFrame(Border original, Assets assets, GThemeValueMap colors) {
        return new CompoundBorder(new AbstractBorder() {
            @Override public Insets getBorderInsets(Component c) { return new Insets(64, 8, 28, 8); }
            @Override public Insets getBorderInsets(Component c, Insets insets) { insets.set(64, 8, 28, 8); return insets; }
            @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int w, int h) {
                Graphics2D g = (Graphics2D) graphics.create(x, y, w, h);
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    g.setColor(color(colors, "redstone_dark"));
                    g.fillRect(0, 0, w, 64); g.fillRect(0, h - 28, w, 28);
                    g.fillRect(0, 0, 8, h); g.fillRect(w - 8, 0, 8, h);
                    g.setColor(color(colors, "edge"));
                    g.drawRect(0, 0, w - 1, h - 1);
                    g.setColor(color(colors, "redstone"));
                    g.fillRect(3, 4, Math.max(0, w - 6), 3);
                    for (int i = 16; i < w - 16; i += 32) g.fillRect(i, 2, 5, 7);
                    g.drawImage(assets.icons.get("repeater"), 16, 20, 32, 32, null);
                    Graphics2D text = (Graphics2D)g.create();
                    try {
                        text.clipRect(60, 12, Math.max(0, w - 116), 48);
                        text.setFont(assets.font.deriveFont(18f)); text.setColor(color(colors, "text"));
                        text.drawString("REDSTONE CIRCUIT", 60, 34);
                        if (w > 420) {
                            text.setFont(assets.font.deriveFont(11f)); text.setColor(color(colors, "redstone_lit"));
                            text.drawString("FUNCTION GRAPH / REPEATERS + TORCHES", 60, 51);
                        }
                    } finally { text.dispose(); }
                    if (w > 220) g.drawImage(assets.icons.get("torch"), w - 48, 20, 32, 32, null);
                    g.setFont(assets.font.deriveFont(10f));
                    g.setColor(color(colors, "muted"));
                    g.clipRect(10, h - 27, Math.max(0, w - 20), 26);
                    g.drawString(w > 660 ? "TORCH: ENTRY   REPEATER: BLOCK   LAMP: RETURN    POWERED = SELECTED / FOCUSED" :
                        "POWERED = SELECTED / FOCUSED", 16, h - 10);
                } finally { g.dispose(); }
            }
        }, original);
    }
}
