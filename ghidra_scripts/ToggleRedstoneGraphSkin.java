// Decorate Function Graph blocks as redstone devices. Run again to restore them.
// @category Overworld
// @menupath Window.Toggle Redstone Graph Skin

import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.geom.*;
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
import ghidra.app.plugin.core.functiongraph.graph.FGEdge;
import ghidra.app.plugin.core.functiongraph.graph.jung.renderer.FGVertexRenderer;
import ghidra.app.plugin.core.functiongraph.graph.jung.renderer.FGEdgeRenderer;
import ghidra.graph.viewer.GraphViewer;
import ghidra.graph.viewer.edge.VisualEdgeRenderer;
import edu.uci.ics.jung.algorithms.layout.Layout;
import edu.uci.ics.jung.graph.Graph;
import edu.uci.ics.jung.graph.util.Context;
import edu.uci.ics.jung.visualization.*;
import edu.uci.ics.jung.visualization.renderers.Renderer;
import edu.uci.ics.jung.visualization.transform.shape.GraphicsDecorator;
import com.google.common.base.Function;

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
        CanvasSkin canvas;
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
            GraphViewer<FGVertex, FGEdge> viewer = provider.getView().getPrimaryGraphViewer();
            if (canvas != null && !canvas.matches(viewer)) { canvas.run(); canvas = null; }
            if (canvas == null && viewer != null) canvas = new CanvasSkin(viewer, assets, colors);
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
                String device = deviceName(vertex);
                Icon icon = assets.device(device, () -> vertex.isEntry() || vertex.isSelected() || vertex.isFocused());
                nodes.put(vertex, decorateNode(component, findTitle(header, header.getTitle()), icon, colors));
            }
        }

        @Override public void run() {
            if (stopped) return;
            stopped = true; timer.stop();
            if (canvas != null) { canvas.run(); canvas = null; }
            for (Runnable restore : nodes.values()) restore.run();
            nodes.clear();
            if (panel.getBorder() == frame) panel.setBorder(original);
            panel.putClientProperty(KEY, null);
            panel.revalidate(); panel.repaint();
        }
    }

    /** Own only rendering hooks: graph topology, layout, picking and mouse handlers stay native. */
    public static final class CanvasSkin implements Runnable {
        final BasicVisualizationServer<FGVertex, FGEdge> viewer;
        final Renderer<FGVertex, FGEdge> renderer;
        final Renderer.Edge<FGVertex, FGEdge> oldEdge;
        final Renderer.Vertex<FGVertex, FGEdge> oldVertex;
        final DustRenderer edge;
        final DeviceRenderer vertex;
        final Function<? super Context<Graph<FGVertex, FGEdge>, FGEdge>, Shape> oldArrow;
        final Function<Context<Graph<FGVertex, FGEdge>, FGEdge>, Shape> arrow = context -> circuitArrow();
        final VisualizationServer.Paintable floor;
        boolean stopped;

        @SuppressWarnings("unchecked")
        public CanvasSkin(BasicVisualizationServer<FGVertex, FGEdge> viewer, Assets assets, GThemeValueMap colors) {
            this.viewer = viewer; renderer = viewer.getRenderer();
            oldEdge = renderer.getEdgeRenderer(); oldVertex = renderer.getVertexRenderer();
            if (!(oldEdge instanceof VisualEdgeRenderer) || oldVertex.getClass() != FGVertexRenderer.class)
                throw new IllegalStateException("This graph uses an unsupported renderer; no canvas hooks changed.");
            edge = new DustRenderer((VisualEdgeRenderer<FGVertex, FGEdge>)oldEdge, colors);
            vertex = new DeviceRenderer(assets, colors);
            vertex.setVertexFillPaintTransformer(((FGVertexRenderer)oldVertex).getVertexFillPaintTransformer());
            oldArrow = viewer.getRenderContext().getEdgeArrowTransformer();
            floor = new VisualizationServer.Paintable() {
                public boolean useTransform() { return false; }
                public void paint(Graphics graphics) {
                    paintFloor((Graphics2D)graphics, viewer.getWidth(), viewer.getHeight(), colors);
                }
            };
            renderer.setEdgeRenderer(edge); renderer.setVertexRenderer(vertex);
            viewer.getRenderContext().setEdgeArrowTransformer(arrow);
            viewer.prependPreRenderPaintable(floor); viewer.repaint();
        }

        boolean matches(BasicVisualizationServer<FGVertex, FGEdge> current) {
            return current == viewer && current.getRenderer() == renderer &&
                renderer.getEdgeRenderer() == edge && renderer.getVertexRenderer() == vertex;
        }

        @Override public void run() {
            if (stopped) return;
            stopped = true;
            if (renderer.getEdgeRenderer() == edge) renderer.setEdgeRenderer(oldEdge);
            if (renderer.getVertexRenderer() == vertex) renderer.setVertexRenderer(oldVertex);
            if (viewer.getRenderContext().getEdgeArrowTransformer() == arrow)
                viewer.getRenderContext().setEdgeArrowTransformer(oldArrow);
            viewer.removePreRenderPaintable(floor); viewer.repaint();
        }
    }

    /** Native renderer still draws the core, arrow placement and hover/selection effects. */
    public static final class DustRenderer extends FGEdgeRenderer {
        final VisualEdgeRenderer<FGVertex, FGEdge> delegate;
        final GThemeValueMap colors;
        public DustRenderer(VisualEdgeRenderer<FGVertex, FGEdge> delegate, GThemeValueMap colors) {
            this.delegate = delegate; this.colors = colors;
        }
        @Override public Shape getEdgeShape(RenderContext<FGVertex, FGEdge> rc, Graph<FGVertex, FGEdge> graph,
                FGEdge e, float x1, float y1, float x2, float y2, boolean loop, Shape shape) {
            return delegate.getEdgeShape(rc, graph, e, x1, y1, x2, y2, loop, shape);
        }
        @Override public void drawSimpleEdge(RenderContext<FGVertex, FGEdge> rc, Layout<FGVertex, FGEdge> layout, FGEdge e) {
            Point2D start = rc.getMultiLayerTransformer().transform(Layer.LAYOUT, layout.apply(e.getStart()));
            Point2D end = rc.getMultiLayerTransformer().transform(Layer.LAYOUT, layout.apply(e.getEnd()));
            Shape path = getEdgeShape(rc, layout.getGraph(), e, (float)start.getX(), (float)start.getY(),
                (float)end.getX(), (float)end.getY(), e.getStart().equals(e.getEnd()), getCompactShape(rc, layout, e.getStart()));
            Graphics2D g = (Graphics2D)rc.getGraphicsContext().create();
            try {
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float)Math.max(0, Math.min(1, e.getAlpha()))));
                boolean lit = e.isSelected() || e.isInFocusedVertexPath() || e.isInHoveredVertexPath();
                Color ink = e.isSelected() ? delegate.getSelectedColor(layout.getGraph(), e) : delegate.getDrawColor(layout.getGraph(), e);
                paintDust(g, path, ink, lit, colors);
            } finally { g.dispose(); }
            delegate.drawSimpleEdge(rc, layout, e);
        }
    }

    /** Retains Ghidra's listing painting, grouping, zoom thresholds and model refresh. */
    public static final class DeviceRenderer extends FGVertexRenderer {
        final Assets assets;
        final GThemeValueMap colors;
        public DeviceRenderer(Assets assets, GThemeValueMap colors) { this.assets = assets; this.colors = colors; }
        @Override protected void paintVertexOrVertexShape(RenderContext<FGVertex, FGEdge> rc, GraphicsDecorator graphics,
                Layout<FGVertex, FGEdge> layout, FGVertex vertex, Shape compact, Shape full) {
            Rectangle bounds = (isScaledPastVertexPaintingThreshold(rc) ? compact : full).getBounds();
            Graphics2D g = (Graphics2D)graphics.create();
            try { paintDeviceBase(g, bounds, deviceName(vertex), vertex.isEntry() || vertex.isSelected() || vertex.isFocused(), assets, colors); }
            finally { g.dispose(); }
            super.paintVertexOrVertexShape(rc, graphics, layout, vertex, compact, full);
        }
    }

    private static String deviceName(FGVertex vertex) {
        return vertex.isEntry() ? "torch" : vertex.getFlowType() != null && vertex.getFlowType().isTerminal() ? "lamp" : "repeater";
    }

    /** Stepped arrow points toward +X, as expected by JUNG's native arrow placement. */
    public static Shape pixelArrow() {
        return new Polygon(new int[]{0,-4,-4,-8,-8,-12,-12,-8,-8,-4,-4},
            new int[]{0,-2,-4,-4,-6,-6,6,6,4,4,2}, 11);
    }

    public static Shape circuitArrow() {
        // Keep the direction marker visible just outside the eight-pixel device casing.
        return AffineTransform.getTranslateInstance(-10, 0).createTransformedShape(pixelArrow());
    }

    public static void paintFloor(Graphics2D graphics, int width, int height, GThemeValueMap colors) {
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            g.setColor(color(colors, "redstone_dark")); g.fillRect(0, 0, width, height);
            Color stone = color(colors, "edge");
            g.setColor(new Color(stone.getRed(), stone.getGreen(), stone.getBlue(), 42));
            for (int y = 0; y < height; y += 48) {
                for (int x = (y / 48 % 2) * -24; x < width; x += 48) {
                    g.drawRect(x + 1, y + 1, 45, 45);
                    g.fillRect(x + 7, y + 8, 8, 2); g.fillRect(x + 34, y + 36, 5, 2);
                }
            }
        } finally { g.dispose(); }
    }

    /** A dark bed, colored dust and square grains follow the exact native route. */
    public static void paintDust(Graphics2D graphics, Shape path, Color ink, boolean lit, GThemeValueMap colors) {
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            g.setStroke(new BasicStroke(lit ? 13 : 11, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
            g.setColor(color(colors, "canvas")); g.draw(path);
            g.setStroke(new BasicStroke(lit ? 7 : 5, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
            g.setColor(ink); g.draw(path);
            g.setStroke(new BasicStroke(2, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
            g.setColor(lit ? color(colors, "redstone_lit") : color(colors, "redstone_dark")); g.draw(path);
            // Flatten curves for loop edges. Bound both work and detail at very low zoom.
            double scale = Math.hypot(g.getTransform().getScaleX(), g.getTransform().getShearY());
            if (scale < .35) return;
            PathIterator it = path.getPathIterator(null, 2);
            double[] p = new double[6]; double px = 0, py = 0; int grains = 0;
            while (!it.isDone() && grains < 2048) {
                int kind = it.currentSegment(p);
                if (kind == PathIterator.SEG_LINETO) {
                    double length = Point2D.distance(px, py, p[0], p[1]);
                    for (double d = 12; d < length && grains < 2048; d += 24, grains++) {
                        int x = (int)Math.round(px + (p[0] - px) * d / length);
                        int y = (int)Math.round(py + (p[1] - py) * d / length);
                        if (g.getClip() != null && !g.getClip().intersects(x - 5, y - 5, 10, 10)) continue;
                        g.setColor(ink); g.fillRect(x - 4, y - 4, 8, 8);
                        g.setColor(lit ? color(colors, "redstone_lit") : color(colors, "redstone_dark"));
                        g.fillRect(x - 1, y - 1, 2, 2);
                    }
                }
                if (kind != PathIterator.SEG_CLOSE) { px = p[0]; py = p[1]; }
                it.next();
            }
        } finally { g.dispose(); }
    }

    /** Paint only outside the native code rectangle; never change vertex bounds or child events. */
    public static void paintDeviceBase(Graphics2D graphics, Rectangle b, String device, boolean lit, Assets assets, GThemeValueMap colors) {
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            Area outside = new Area(new Rectangle(b.x - 8, b.y - 8, b.width + 16, b.height + 36));
            outside.subtract(new Area(b)); g.clip(outside);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            g.setColor(color(colors, "edge")); g.fillRect(b.x - 8, b.y - 8, b.width + 16, b.height + 36);
            g.setColor(color(colors, "muted")); g.fillRect(b.x - 6, b.y - 6, b.width + 12, 4);
            g.fillRect(b.x - 6, b.y - 2, 4, b.height + 20);
            g.setColor(color(colors, "redstone_dark"));
            for (int x = b.x + 12; x < b.x + b.width; x += 24) { g.fillRect(x, b.y - 8, 2, 6); g.fillRect(x, b.y + b.height + 24, 2, 4); }
            int y = b.y + b.height;
            g.setColor(color(colors, "panel")); g.fillRect(b.x, y + 4, b.width, 20);
            g.setColor(color(colors, lit ? "redstone_lit" : "redstone"));
            g.fillRect(b.x + 4, y + 12, Math.max(0, b.width - 8), 3);
            g.fillRect(b.x + b.width / 2 - 4, y, 8, 28); // output connector
            g.fillRect(b.x + b.width / 2 - 4, b.y - 8, 8, 8); // input connector
            if (device.equals("repeater") && b.width > 90) {
                // Full-width quartz repeater deck with two upright redstone torches.
                g.setColor(color(colors, "muted")); g.fillRect(b.x + 8, y + 7, 68, 14);
                g.setColor(color(colors, "text")); g.fillRect(b.x + 8, y + 5, 68, 3);
                g.setColor(color(colors, "redstone")); g.fillRect(b.x + 14, y + 13, 56, 3);
                for (int x : new int[]{b.x + 22, b.x + 54}) {
                    g.setColor(color(colors, "redstone_dark")); g.fillRect(x, y + 9, 4, 10);
                    g.setColor(color(colors, lit ? "redstone_lit" : "redstone")); g.fillRect(x - 2, y + 7, 8, 6);
                }
            } else assets.device(device, () -> lit).paintIcon(null, g, b.x + 10, y + 5);
            if (b.width > 200) {
                g.setFont(assets.font.deriveFont(10f)); g.setColor(color(colors, "text"));
                g.setColor(color(colors, "panel")); g.fillRect(b.x + b.width - 98, y + 5, 90, 16);
                g.setColor(color(colors, "text")); g.drawString(device.equals("torch") ? "INPUT" : device.equals("lamp") ? "RETURN" : "REPEATER", b.x + b.width - 90, y + 17);
            }
        } finally { g.dispose(); }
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
