import java.awt.*;
import java.awt.image.BufferedImage;
import javax.swing.*;

/** Offscreen check of the real Project Window layer painter and existing controls. */
public class ProjectBackgroundCheck {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage art = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
            Graphics2D artGraphics = art.createGraphics();
            artGraphics.setColor(new Color(80, 180, 90));
            artGraphics.fillRect(0, 0, 16, 16);
            artGraphics.dispose();
            JPanel nativePanel = new JPanel(null);
            JButton button = new JButton("Open Project");
            button.setBounds(20, 20, 140, 30);
            int[] clicks = {0};
            button.addActionListener(event -> clicks[0]++);
            nativePanel.add(button);
            var skin = new OverworldWorkbenchPlugin.ProjectBackground(null, nativePanel, art);
            JLayer<JComponent> layer = skin.install();
            layer.setSize(400, 240);
            layer.doLayout();
            if (nativePanel.isOpaque()) throw new AssertionError("Native background blocks scenery");
            if (layer.getView() != nativePanel) throw new AssertionError("Native content was replaced");
            BufferedImage result = new BufferedImage(400, 240, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = result.createGraphics();
            layer.paint(graphics);
            graphics.dispose();
            Color scenery = new Color(result.getRGB(350, 180));
            if (scenery.getGreen() <= scenery.getRed() + 25) {
                throw new AssertionError("Landscape is not visible behind the native content");
            }
            button.doClick();
            if (clicks[0] != 1 || button.getParent() != nativePanel) {
                throw new AssertionError("Native button action or parent changed");
            }
            JPanel newProjectPanel = new JPanel();
            nativePanel.add(newProjectPanel);
            if (newProjectPanel.isOpaque()) throw new AssertionError("New project content hides scenery");
            skin.restore();
            if (!nativePanel.isOpaque() || !newProjectPanel.isOpaque()) {
                throw new AssertionError("Original opacity not restored");
            }
            JPanel afterRemoval = new JPanel();
            nativePanel.add(afterRemoval);
            if (!afterRemoval.isOpaque()) throw new AssertionError("Listener survived removal");
        });
        System.out.println("PASS: Project Window landscape, native controls, project changes, and restoration");
    }
}
