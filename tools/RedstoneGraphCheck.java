import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import generic.theme.GThemeValueMap;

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
        System.out.println("PASS: redstone device on/off rendering, unchanged node insets/children/title, reversible borders, frame content isolation at 3 sizes and scales");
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
                g.setStroke(new BasicStroke(3, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
                wire(g, color(colors, "redstone_conditional"), new int[] {540, 540, 275, 275}, new int[] {210, 250, 250, 294});
                wire(g, color(colors, "redstone"), new int[] {570, 570, 815, 815}, new int[] {210, 250, 250, 294});
                wire(g, color(colors, "redstone_wire"), new int[] {275, 275, 525, 525}, new int[] {414, 456, 456, 490});
                wire(g, color(colors, "redstone_wire"), new int[] {815, 815, 575, 575}, new int[] {414, 456, 456, 490});
                g.setFont(font.deriveFont(11f)); g.setColor(color(colors, "muted"));
                g.drawString("CONDITIONAL", 300, 238); g.drawString("FALL-THROUGH", 680, 238);
                g.dispose();
            }
        };
        graph.setBackground(color(colors, "redstone_dark"));
        graph.setBorder(ToggleRedstoneGraphSkin.createFrame(null, assets, colors));
        graph.setSize(1100, 650);
        addNode(graph, assets, colors, font, "torch", true, "entry / 00401000", "CMP EDI, 3\nJL  craft_failed", 385, 90, 330, 120);
        addNode(graph, assets, colors, font, "repeater", true, "craft_failed / selected", "XOR EAX, EAX\nJMP return", 110, 294, 330, 120);
        addNode(graph, assets, colors, font, "repeater", false, "craft_success", "MOV EAX, 1\nJMP return", 650, 294, 330, 120);
        addNode(graph, assets, colors, font, "lamp", false, "return / 00401020", "POP RBP\nRET", 385, 490, 330, 120);
        BufferedImage image = new BufferedImage(1148, 738, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics(); g.setColor(color(colors, "canvas")); g.fillRect(0, 0, 1148, 738);
        g.setFont(font.deriveFont(14f)); g.setColor(color(colors, "text"));
        g.drawString("REDSTONE FUNCTION GRAPH", 24, 28);
        Graphics2D area = (Graphics2D)g.create(24, 46, 1100, 650); graph.printAll(area); area.dispose();
        g.setFont(font.deriveFont(11f)); g.setColor(color(colors, "muted"));
        g.drawString("Actual skin components; illustrative nodes and wires. Not a live Ghidra screenshot.", 24, 722);
        g.dispose(); ImageIO.write(image, "png", root.resolve("previews/redstone-graph-preview.png").toFile());
    }

    static void wire(Graphics2D g, Color color, int[] x, int[] y) {
        g.setColor(color); g.drawPolyline(x, y, x.length);
        int last = x.length - 1;
        g.fillPolygon(new int[]{x[last] - 5, x[last], x[last] + 5}, new int[]{y[last] - 8, y[last], y[last] - 8}, 3);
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
