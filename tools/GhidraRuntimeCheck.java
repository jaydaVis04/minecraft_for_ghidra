// Run through runtime_check.py with isolated application directories.
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import generic.jar.ResourceFile;
import generic.theme.*;
import ghidra.GhidraApplicationLayout;
import ghidra.app.script.GhidraState;
import ghidra.base.project.GhidraProject;
import ghidra.framework.*;
import ghidra.framework.model.ToolTemplate;
import ghidra.framework.plugintool.PluginTool;
import ghidra.util.*;
import docking.ComponentProvider;

public class GhidraRuntimeCheck {
    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        try {
            check(args);
            System.exit(0);
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }

    private static void check(String[] args) throws Exception {
        Path install = Path.of(args[0]), root = Path.of(args[1]), temp = Path.of(args[2]);
        boolean gui = args.length > 3 && args[3].equals("--gui");
        ApplicationConfiguration config;
        if (gui) {
            GhidraApplicationConfiguration graphical = new GhidraApplicationConfiguration() {
                @Override public ErrorDisplay getErrorDisplay() { return new ConsoleErrorDisplay(); }
            };
            graphical.setShowSplashScreen(false);
            config = graphical;
        } else config = new ApplicationConfiguration();
        config.setApplicationLogFile(temp.resolve("application.log").toFile());
        config.setScriptLogFile(temp.resolve("script.log").toFile());
        Application.initializeApplication(new GhidraApplicationLayout(install.toFile()), config);
        require(Application.getUserSettingsDirectory().toPath().toAbsolutePath().startsWith(temp),
                "Settings escaped temporary directory");
        Font font = Font.createFont(Font.TRUETYPE_FONT, root.resolve("assets/fonts/Monocraft.ttf").toFile());
        GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
        GTheme theme = GTheme.loadTheme(root.resolve("dist/OverworldWorkbench.theme.zip").toFile());
        require(theme != null && theme.getName().equals("Overworld Workbench"), "Theme name");
        require(theme.useDarkDefaults(), "Dark defaults");
        for (String id : theme.getColorIds()) require(theme.getResolvedColor(id) != null, id);
        for (String id : theme.getFontIds())
            require(theme.getResolvedFont(id).getFamily().equals("Monocraft"), "Font fallback: " + id);
        for (String id : theme.getIconIds()) {
            Icon icon = theme.getResolvedIcon(id);
            require(icon != null && icon.getIconWidth() > 0, id);
            int size = id.endsWith(".256") ? 256 : id.endsWith(".128") ? 128 : 16;
            require(icon.getIconWidth() == size && icon.getIconHeight() == size, "Icon size: " + id);
        }
        require(theme.getIcons().size() == 22, "Lost icon assignments");
        require(theme.getFonts().size() == 26, "Lost font assignments");
        System.out.println("PASS: Ghidra " + Application.getApplicationVersion() + " actual theme ZIP import; " +
                theme.getColors().size() + " colors, " + theme.getFonts().size() + " Monocraft fonts, " +
                theme.getIcons().size() + " icons resolved in fresh settings");
        ListingSkinCheck.check(root, font, theme);
        RedstoneGraphCheck.check(root, font, theme);
        EnchantingSkinCheck.check(root, font, theme);
        if (!gui) return;

        SwingUtilities.invokeAndWait(() -> ThemeManager.getInstance().setTheme(theme));
        GhidraProject project = GhidraProject.createProject(temp.toString(), "OverworldRuntime", true);
        PluginTool[] tool = new PluginTool[1];
        SwingUtilities.invokeAndWait(() -> {
            ToolTemplate template = ToolUtils.getDefaultApplicationTools().stream()
                    .filter(t -> t.getName().equals("CodeBrowser")).findFirst().orElseThrow();
            tool[0] = template.createTool(project.getProject());
            tool[0].setVisible(true);
            tool[0].getToolFrame().setSize(1440, 1000);
        });
        OpenOverworldWorkbench script = new OpenOverworldWorkbench();
        script.setSourceFile(new ResourceFile(root.resolve("ghidra_scripts/OpenOverworldWorkbench.java").toFile()));
        script.set(new GhidraState(tool[0], project.getProject(), null, null, null, null));
        ToggleMinecraftListingSkin skin = new ToggleMinecraftListingSkin();
        skin.setSourceFile(new ResourceFile(root.resolve("ghidra_scripts/ToggleMinecraftListingSkin.java").toFile()));
        skin.set(new GhidraState(tool[0], project.getProject(), null, null, null, null));
        skin.run();
        script.run();
        Object[] first = new Object[1];
        SwingUtilities.invokeAndWait(() -> first[0] = tool[0].getToolFrame().getRootPane()
                .getClientProperty("overworld.workbench.provider"));
        require(first[0] instanceof ComponentProvider, "Panel was not registered");
        script.run();
        SwingUtilities.invokeAndWait(() -> {
            require(first[0] == tool[0].getToolFrame().getRootPane().getClientProperty("overworld.workbench.provider"),
                    "Duplicate panel created");
            require(ThemeManager.getInstance().getFont("font.decompiler").getFamily().equals("Monocraft"),
                    "Live Decompiler font fallback");
        });
        Thread.sleep(2000);
        skin.run();
        SwingUtilities.invokeAndWait(() -> {
            try {
                JRootPane pane = tool[0].getToolFrame().getRootPane();
                BufferedImage image = new BufferedImage(pane.getWidth(), pane.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D g = image.createGraphics();
                pane.printAll(g); g.dispose();
                ImageIO.write(image, "png", root.resolve("previews/ghidra-runtime.png").toFile());
                ((ComponentProvider) first[0]).closeComponent();
                require(pane.getClientProperty("overworld.workbench.provider") == null, "Close did not clear panel");
                require(!((ComponentProvider) first[0]).isInTool(), "Closed panel still in tool");
                tool[0].close();
            } catch (IOException error) { throw new RuntimeException(error); }
        });
        project.close();
        System.out.println("PASS: live CodeBrowser theme, background script, duplicate/close lifecycle, client render");
    }
}
