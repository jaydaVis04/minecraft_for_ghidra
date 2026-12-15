import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.geom.*;
import java.lang.reflect.Proxy;
import java.util.List;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import generic.theme.GThemeValueMap;
import ghidra.app.plugin.core.functiongraph.graph.FGEdge;
import ghidra.app.plugin.core.functiongraph.graph.FGEdgeImpl;
import ghidra.app.plugin.core.functiongraph.graph.vertex.FGVertex;
import ghidra.app.plugin.core.functiongraph.graph.jung.renderer.FGVertexRenderer;
import ghidra.graph.viewer.renderer.ArticulatedEdgeRenderer;
import ghidra.program.model.symbol.RefType;
import edu.uci.ics.jung.algorithms.layout.StaticLayout;
import edu.uci.ics.jung.graph.DirectedSparseGraph;
import edu.uci.ics.jung.visualization.*;
import edu.uci.ics.jung.visualization.transform.shape.GraphicsDecorator;

/** Renders the actual device icons, node decoration and outer frame with illustrative graph data. */
public class RedstoneGraphCheck {
    static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    static Color color(GThemeValueMap map, String name) { return map.getResolvedColor("color.overworld." + name); }

    public static void check(Path root, Font font, GThemeValueMap colors) throws Exception {
        var assets = new ToggleRedstoneGraphSkin.Assets(root);
        SwingUtilities.invokeAndWait(() -> {
            try {
                JPanel node = new JPanel(new BorderLayout());
                JLabel header = new JLabel("entry");
                node.add(header, BorderLayout.NORTH);
                JTextArea code = new JTextArea("MOV EAX, 1\nRET"); node.add(code);
                Border original = BorderFactory.createEmptyBorder(2, 2, 2, 2);
                node.setBorder(original);
                AtomicBoolean powered = new AtomicBoolean();
                Icon badge = assets.device("repeater", powered::get);
                Runnable restore = ToggleRedstoneGraphSkin.decorateNode(node, header, badge, colors);
                require(node.getInsets().equals(new Insets(2, 2, 2, 2)), "Vertex geometry changed");
                require(code.getParent() == node && node.getComponentCount() == 2, "Code hierarchy changed");
                int[] off = pixels(badge);
                powered.set(true);
                require(!java.util.Arrays.equals(off, pixels(badge)), "Powered repeater should light its torches");
                require(header.getText().equals("entry"), "Program title was changed");
                restore.run(); require(node.getBorder() == original, "Node border not restored");
                require(header.getIcon() == null, "Original node icon not restored");
                restore.run(); require(node.getBorder() == original, "Removal was not idempotent");
                Runnable foreignRestore = ToggleRedstoneGraphSkin.decorateNode(node, header, badge, colors);
                Border foreign = BorderFactory.createEmptyBorder(3, 3, 3, 3);
                node.setBorder(foreign); foreignRestore.run();
                require(node.getBorder() == foreign, "Foreign border was overwritten");
                checkCanvas(colors, assets);

                Border frame = ToggleRedstoneGraphSkin.createFrame(null, assets, colors);
                for (int width : new int[] { 140, 420, 1100 }) {
                    for (double scale : new double[] { 1, 1.5, 2 }) {
                        BufferedImage image = new BufferedImage((int)(width * scale), (int)(300 * scale), BufferedImage.TYPE_INT_RGB);
                        Graphics2D g = image.createGraphics();
                        g.setColor(Color.MAGENTA); g.fillRect(0, 0, image.getWidth(), image.getHeight());
                        g.scale(scale, scale); frame.paintBorder(node, g, 0, 0, width, 300); g.dispose();
                        for (int y = (int)(64 * scale); y < (int)(272 * scale); y++)
                            for (int x = (int)Math.ceil(8 * scale); x < (int)((width - 8) * scale); x++)
                                require(image.getRGB(x, y) == Color.MAGENTA.getRGB(), "Frame painted over graph area");
                    }
                }
                render(root, font, colors, assets);
            } catch (Exception error) { throw new RuntimeException(error); }
        });
        System.out.println("PASS: redstone native edge rendering (branches/loop/selected/hover/focus/alpha/zoom), dust follows native routes, device base leaves code untouched; original node and frame checks passed");
    }

    static FGVertex vertex(String name, Point2D location) {
        return vertex(name, location, null);
    }

    static FGVertex vertex(String name, Point2D location, JComponent component) {
        return (FGVertex)Proxy.newProxyInstance(FGVertex.class.getClassLoader(), new Class<?>[]{FGVertex.class}, (proxy, method, args) -> {
            return switch (method.getName()) {
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                case "toString" -> name;
                case "getLocation" -> location;
                case "getComponent" -> component;
                case "getFlowType" -> RefType.FALL_THROUGH;
                case "getAlpha" -> 1.0;
                case "getEmphasis" -> 0.0;
                default -> method.getReturnType() == boolean.class ? false : null;
            };
        });
    }

    /** Exercise the real Ghidra edge renderer with synthetic graph data, not a mock drawing. */
    static BufferedImage renderEdge(GThemeValueMap colors, double scale, int state, boolean loop) {
        BufferedImage image = new BufferedImage(600, 420, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        var graph = new DirectedSparseGraph<FGVertex, FGEdge>();
        Point2D a = new Point2D.Double(90, 70), b = new Point2D.Double(350, 260);
        FGVertex start = vertex("start", a), end = loop ? start : vertex("end", b);
        FGEdgeImpl edge = new FGEdgeImpl(start, end, RefType.CONDITIONAL_JUMP, null);
        List<Point2D> route = List.of(new Point2D.Double(90, 160), new Point2D.Double(350, 160));
        edge.setArticulationPoints(route); edge.setSelected(state == 1);
        edge.setInHoveredVertexPath(state == 2); edge.setInFocusedVertexPath(state == 3);
        edge.setAlpha(state == 4 ? 0 : 1);
        graph.addEdge(edge, start, end);
        var layout = new StaticLayout<FGVertex, FGEdge>(graph, v -> v == start ? a : b);
        var server = new BasicVisualizationServer<FGVertex, FGEdge>(layout, new Dimension(600, 420));
        var rc = server.getRenderContext();
        JPanel screen = new JPanel(); screen.setSize(600, 420); rc.setScreenDevice(screen);
        rc.setVertexShapeTransformer(v -> new Rectangle(-30, -20, 60, 40));
        rc.setEdgeArrowTransformer(context -> ToggleRedstoneGraphSkin.circuitArrow());
        rc.setEdgeArrowPredicate(context -> true); rc.setEdgeArrowStrokeTransformer(e -> new BasicStroke(1));
        rc.getMultiLayerTransformer().getTransformer(Layer.LAYOUT).translate(12, 8);
        rc.getMultiLayerTransformer().getTransformer(Layer.VIEW).scale(scale, scale, new Point2D.Double());
        g.scale(scale, scale); rc.setGraphicsContext(new GraphicsDecorator(g));
        var nativeRenderer = new ArticulatedEdgeRenderer<FGVertex, FGEdge>();
        nativeRenderer.setDrawColorTransformer(e -> color(colors, "redstone"));
        nativeRenderer.setSelectedColorTransformer(e -> color(colors, "redstone_lit"));
        nativeRenderer.setFocusedColorTransformer(e -> color(colors, "redstone_wire"));
        nativeRenderer.setHoveredColorTransformer(e -> color(colors, "redstone_conditional"));
        var renderer = new ToggleRedstoneGraphSkin.DustRenderer(nativeRenderer, colors);
        renderer.drawSimpleEdge(rc, layout, edge);
        require(edge.getArticulationPoints().equals(route), "Rendering changed the layout route");
        require(graph.getVertexCount() == (loop ? 1 : 2) && graph.getEdgeCount() == 1, "Rendering changed graph topology");
        g.dispose(); return image;
    }

    static void checkCanvas(GThemeValueMap colors, ToggleRedstoneGraphSkin.Assets assets) {
        var graph = new DirectedSparseGraph<FGVertex, FGEdge>();
        var layout = new StaticLayout<FGVertex, FGEdge>(graph);
        class Server extends BasicVisualizationServer<FGVertex, FGEdge> {
            Server() { super(layout, new Dimension(600, 420)); }
            int backgrounds() { return preRenderers.size(); }
        }
        Server server = new Server();
        var renderer = server.getRenderer();
        var edgeRenderer = new ArticulatedEdgeRenderer<FGVertex, FGEdge>();
        var vertexRenderer = new FGVertexRenderer();
        vertexRenderer.setVertexFillPaintTransformer(v -> Color.BLUE);
        renderer.setEdgeRenderer(edgeRenderer); renderer.setVertexRenderer(vertexRenderer);
        var arrow = server.getRenderContext().getEdgeArrowTransformer();
        var pick = server.getPickSupport();
        var originalLayout = server.getGraphLayout();
        int floors = server.backgrounds();
        var skin = new ToggleRedstoneGraphSkin.CanvasSkin(server, assets, colors);
        require(skin.matches(server) && server.backgrounds() == floors + 1, "Canvas hooks not installed");
        require(server.getGraphLayout() == originalLayout && server.getPickSupport() == pick, "Layout or picking replaced");
        require(((FGVertexRenderer)renderer.getVertexRenderer()).getVertexFillPaintTransformer() == vertexRenderer.getVertexFillPaintTransformer(), "Zoomed-out node colors lost");
        skin.run(); skin.run();
        require(renderer.getEdgeRenderer() == edgeRenderer && renderer.getVertexRenderer() == vertexRenderer &&
            server.getRenderContext().getEdgeArrowTransformer() == arrow && server.backgrounds() == floors, "Canvas restoration failed");
        skin = new ToggleRedstoneGraphSkin.CanvasSkin(server, assets, colors);
        var foreign = new ArticulatedEdgeRenderer<FGVertex, FGEdge>();
        renderer.setEdgeRenderer(foreign);
        require(!skin.matches(server), "Layout renderer replacement not detected");
        skin.run(); require(renderer.getEdgeRenderer() == foreign, "Foreign renderer overwritten");
        // Exercise Ghidra's native vertex pipeline with a simple code-content surrogate.
        JPanel content = new JPanel(); content.setBackground(Color.MAGENTA);
        FGVertex block = vertex("block", new Point2D.Double(180, 140), content);
        graph.addVertex(block); layout.setLocation(block, new Point2D.Double(180, 140));
        var rc = server.getRenderContext(); server.setSize(600, 420);
        rc.setScreenDevice(server);
        rc.setVertexShapeTransformer(v -> new Rectangle(-100, -50, 200, 100));
        var deviceRenderer = new ToggleRedstoneGraphSkin.DeviceRenderer(assets, colors);
        deviceRenderer.setVertexFillPaintTransformer(v -> Color.MAGENTA);
        for (double scale : new double[]{.25, 1, 1.5, 2}) {
            BufferedImage image = new BufferedImage(600, 420, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics(); g.scale(scale, scale);
            rc.setGraphicsContext(new GraphicsDecorator(g));
            rc.getMultiLayerTransformer().getTransformer(Layer.VIEW).setToIdentity();
            rc.getMultiLayerTransformer().getTransformer(Layer.VIEW).scale(scale, scale, new Point2D.Double());
            deviceRenderer.paintVertex(rc, layout, block); g.dispose();
            require(image.getRGB((int)(180 * scale), (int)(140 * scale)) == Color.MAGENTA.getRGB(), "Native vertex content/compact color overwritten");
        }
        int[] normal = renderEdge(colors, 1, 0, false).getRGB(0, 0, 600, 420, null, 0, 600);
        for (double scale : new double[]{.25, 1, 1.5, 2}) {
            for (boolean loop : new boolean[]{false, true}) {
                for (int state = 0; state < 5; state++) {
                    BufferedImage image = renderEdge(colors, scale, state, loop);
                    int painted = 0;
                    for (int pixel : image.getRGB(0, 0, 600, 420, null, 0, 600)) if ((pixel >>> 24) != 0) painted++;
                    require(state == 4 ? painted == 0 : painted > 0, "Edge alpha/zoom/loop rendering failed");
                    if (scale == 1 && !loop && state > 0 && state < 4)
                        require(!java.util.Arrays.equals(normal, image.getRGB(0, 0, 600, 420, null, 0, 600)), "Interactive edge state missing");
                }
            }
        }
        for (double scale : new double[]{.25, 1, 1.5, 2}) {
            BufferedImage image = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics(); g.setColor(Color.MAGENTA); g.fillRect(0, 0, 800, 600);
            g.scale(scale, scale);
            ToggleRedstoneGraphSkin.paintDeviceBase(g, new Rectangle(40, 40, 280, 180), "repeater", true, assets, colors);
            g.dispose();
            for (int y = (int)Math.ceil(40 * scale); y < (int)(220 * scale); y++)
                for (int x = (int)Math.ceil(40 * scale); x < (int)(320 * scale); x++)
                    require(image.getRGB(x, y) == Color.MAGENTA.getRGB(), "Device base covered code");
        }
    }

    static int[] pixels(Icon icon) {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics g = image.getGraphics(); icon.paintIcon(null, g, 0, 0); g.dispose();
        return image.getRGB(0, 0, 16, 16, null, 0, 16);
    }

    static void render(Path root, Font font, GThemeValueMap colors, ToggleRedstoneGraphSkin.Assets assets) throws Exception {
        JPanel graph = new JPanel(null) {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D)graphics.create();
                ToggleRedstoneGraphSkin.paintFloor(g, getWidth(), getHeight(), colors);
                g.setStroke(new BasicStroke(3, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
                wire(g, colors, color(colors, "redstone_conditional"), true, new int[] {540, 540, 275, 275}, new int[] {210, 260, 260, 294});
                wire(g, colors, color(colors, "redstone"), false, new int[] {570, 570, 815, 815}, new int[] {210, 260, 260, 294});
                wire(g, colors, color(colors, "redstone_wire"), true, new int[] {275, 275, 525, 525}, new int[] {414, 466, 466, 500});
                wire(g, colors, color(colors, "redstone_wire"), false, new int[] {815, 815, 575, 575}, new int[] {414, 466, 466, 500});
                g.setFont(font.deriveFont(11f)); g.setColor(color(colors, "muted"));
                g.drawString("CONDITIONAL", 190, 238); g.drawString("FALL-THROUGH", 770, 238);
                ToggleRedstoneGraphSkin.paintDeviceBase(g, new Rectangle(385, 90, 330, 120), "torch", true, assets, colors);
                ToggleRedstoneGraphSkin.paintDeviceBase(g, new Rectangle(110, 294, 330, 120), "repeater", true, assets, colors);
                ToggleRedstoneGraphSkin.paintDeviceBase(g, new Rectangle(650, 294, 330, 120), "repeater", false, assets, colors);
                ToggleRedstoneGraphSkin.paintDeviceBase(g, new Rectangle(385, 500, 330, 90), "lamp", false, assets, colors);
                g.dispose();
            }
        };
        graph.setBackground(color(colors, "redstone_dark"));
        graph.setBorder(ToggleRedstoneGraphSkin.createFrame(null, assets, colors));
        graph.setSize(1100, 650);
        addNode(graph, assets, colors, font, "torch", true, "entry / 00401000", "CMP EDI, 3\nJL  craft_failed", 385, 90, 330, 120);
        addNode(graph, assets, colors, font, "repeater", true, "craft_failed / selected", "XOR EAX, EAX\nJMP return", 110, 294, 330, 120);
        addNode(graph, assets, colors, font, "repeater", false, "craft_success", "MOV EAX, 1\nJMP return", 650, 294, 330, 120);
        addNode(graph, assets, colors, font, "lamp", false, "return / 00401020", "POP RBP\nRET", 385, 500, 330, 90);
        BufferedImage image = new BufferedImage(1148, 738, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics(); g.setColor(color(colors, "canvas")); g.fillRect(0, 0, 1148, 738);
        g.setFont(font.deriveFont(14f)); g.setColor(color(colors, "text"));
        g.drawString("REDSTONE FUNCTION GRAPH", 24, 28);
        Graphics2D area = (Graphics2D)g.create(24, 46, 1100, 650); graph.printAll(area); area.dispose();
        g.setFont(font.deriveFont(11f)); g.setColor(color(colors, "muted"));
        g.drawString("Actual skin components; illustrative nodes and wires. Not a live Ghidra screenshot.", 24, 722);
        g.dispose(); ImageIO.write(image, "png", root.resolve("previews/redstone-graph-preview.png").toFile());
    }

    static void wire(Graphics2D g, GThemeValueMap colors, Color color, boolean lit, int[] x, int[] y) {
        Path2D path = new Path2D.Double(); path.moveTo(x[0], y[0]);
        for (int i = 1; i < x.length; i++) path.lineTo(x[i], y[i]);
        ToggleRedstoneGraphSkin.paintDust(g, path, color, lit, colors);
        int last = x.length - 1;
        AffineTransform arrow = AffineTransform.getTranslateInstance(x[last], y[last] - 9);
        arrow.rotate(Math.PI / 2); g.setColor(color); g.fill(arrow.createTransformedShape(ToggleRedstoneGraphSkin.pixelArrow()));
    }

    static void addNode(JPanel graph, ToggleRedstoneGraphSkin.Assets assets, GThemeValueMap colors, Font font,
                        String device, boolean lit, String title, String code, int x, int y, int w, int h) {
        JPanel node = new JPanel(new BorderLayout());
        node.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        JLabel header = new JLabel(title); header.setOpaque(true);
        header.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        header.setBackground(color(colors, lit ? "redstone_selected" : "panel"));
        setFont(header, font.deriveFont(12f), color(colors, "text"));
        node.add(header, BorderLayout.NORTH);
        JTextArea listing = new JTextArea(code); listing.setFont(font.deriveFont(16f));
        listing.setBackground(color(colors, "canvas")); listing.setForeground(color(colors, "text"));
        listing.setBorder(BorderFactory.createEmptyBorder(12, 16, 8, 16));
        node.add(listing);
        ToggleRedstoneGraphSkin.decorateNode(node, header, assets.device(device, () -> lit), colors);
        node.setBounds(x, y, w, h); node.doLayout(); header.doLayout();
        layout(header); graph.add(node);
    }

    static void layout(Container c) { c.doLayout(); for (Component child : c.getComponents()) if (child instanceof Container nested) layout(nested); }
    static void setFont(Container c, Font font, Color color) {
        c.setFont(font); c.setForeground(color);
        for (Component child : c.getComponents()) {
            child.setFont(font); child.setForeground(color);
            if (child instanceof Container nested) setFont(nested, font, color);
        }
    }
}
