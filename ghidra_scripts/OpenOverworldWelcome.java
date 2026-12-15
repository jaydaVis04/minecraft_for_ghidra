// Opens a Minecraft scenery welcome screen for the Ghidra front end.
// @category Overworld
// @menupath Window.Overworld Welcome

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import docking.ComponentProvider;
import generic.theme.GColor;
import ghidra.app.script.GhidraScript;
import ghidra.framework.plugintool.ComponentProviderAdapter;
import ghidra.framework.plugintool.PluginTool;

/** A reversible, dockable welcome surface; it never replaces Ghidra's project UI. */
public class OpenOverworldWelcome extends GhidraScript {
    private static final String KEY = "overworld.welcome.provider";

    @Override public void run() throws Exception {
        PluginTool tool = state.getTool();
        if (tool == null) {
            printerr("Run this script from Ghidra's graphical front end or CodeBrowser.");
            return;
        }
        Path root = getSourceFile().getFile(false).toPath().getParent().getParent();
        Path artPath = root.resolve("assets/backgrounds/overworld-dusk.png");
        Path fontPath = root.resolve("assets/fonts/Monocraft.ttf");
        if (!Files.isRegularFile(artPath) || !Files.isRegularFile(fontPath)) {
            printerr("Keep assets beside ghidra_scripts in the extracted Overworld Workbench bundle.");
            return;
        }
        BufferedImage art = ImageIO.read(artPath.toFile());
        Font font = Font.createFont(Font.TRUETYPE_FONT, fontPath.toFile());
        GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
        SwingUtilities.invokeAndWait(() -> {
            JRootPane rootPane = SwingUtilities.getRootPane(tool.getToolFrame());
            Object existing = rootPane.getClientProperty(KEY);
            if (existing instanceof ComponentProvider provider && provider.isInTool()) {
                provider.toFront();
                return;
            }
            Welcome provider = new Welcome(tool, rootPane, art, font);
            rootPane.putClientProperty(KEY, provider);
            provider.addToTool();
            provider.setVisible(true);
        });
    }

    private static final class Welcome extends ComponentProviderAdapter {
        private final JRootPane root;
        private final JPanel panel = new JPanel(new BorderLayout());
        Welcome(PluginTool tool, JRootPane root, BufferedImage art, Font font) {
            super(tool, "Overworld Welcome", "OverworldWorkbench");
            this.root = root;
            setTransient();
            setWindowGroup("OverworldWorkbench");
            panel.setPreferredSize(new Dimension(900, 590));
            panel.setBackground(new GColor("color.bg"));
            JPanel scene = new JPanel(new BorderLayout()) {
                @Override protected void paintComponent(Graphics graphics) {
                    super.paintComponent(graphics);
                    int w = getWidth(), h = getHeight();
                    if (w <= 0 || h <= 0) return;
                    double scale = Math.max((double) w / art.getWidth(), (double) h / art.getHeight());
                    int dw = (int)Math.ceil(art.getWidth() * scale), dh = (int)Math.ceil(art.getHeight() * scale);
                    Graphics2D g = (Graphics2D)graphics.create();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    g.drawImage(art, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
                    g.setColor(new Color(12, 20, 14, 125));
                    g.fillRect(0, 0, w, h);
                    g.dispose();
                }
            };
            scene.getAccessibleContext().setAccessibleName("Overworld dusk landscape welcome screen");
            JPanel copy = new JPanel(); copy.setOpaque(false);
            copy.setLayout(new BoxLayout(copy, BoxLayout.Y_AXIS));
            copy.setBorder(new EmptyBorder(42, 48, 28, 48));
            JLabel eyebrow = label("OVERWORLD WORKBENCH", font.deriveFont(14f), new GColor("color.overworld.grass"));
            JLabel title = label("CRAFT YOUR NEXT ANALYSIS", font.deriveFont(27f), new GColor("color.overworld.text"));
            JLabel sub = label("A block-built Ghidra workspace for exploring unknown worlds.", font.deriveFont(13f), new GColor("color.overworld.wood"));
            copy.add(eyebrow); copy.add(Box.createVerticalStrut(12)); copy.add(title);
            copy.add(Box.createVerticalStrut(10)); copy.add(sub);
            scene.add(copy, BorderLayout.NORTH);
            JPanel footer = new JPanel(new BorderLayout()); footer.setOpaque(false);
            footer.setBorder(new EmptyBorder(18, 48, 24, 48));
            JLabel hint = label("Open a project to begin  •  Listing  •  Decompiler  •  Function Graph", font.deriveFont(12f), new GColor("color.overworld.text"));
            footer.add(hint, BorderLayout.WEST);
            JLabel status = label("●  READY", font.deriveFont(12f), new GColor("color.overworld.redstone_lit"));
            footer.add(status, BorderLayout.EAST);
            scene.add(footer, BorderLayout.SOUTH);
            panel.add(scene, BorderLayout.CENTER);
        }
        private static JLabel label(String text, Font font, Color color) {
            JLabel label = new JLabel(text); label.setFont(font); label.setForeground(color); return label;
        }
        @Override public JComponent getComponent() { return panel; }
        @Override public void closeComponent() { root.putClientProperty(KEY, null); super.closeComponent(); }
    }
}
