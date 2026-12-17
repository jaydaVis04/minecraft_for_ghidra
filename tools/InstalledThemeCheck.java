import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import generic.theme.GTheme;
import ghidra.GhidraApplicationLayout;
import ghidra.framework.Application;
import ghidra.framework.ApplicationConfiguration;

/** Load the installer's plain text theme through Ghidra's real theme reader. */
public class InstalledThemeCheck {
    public static void main(String[] args) throws Exception {
        Application.initializeApplication(new GhidraApplicationLayout(Path.of(args[0]).toFile()),
            new ApplicationConfiguration());
        Path prepared = Path.of(args[1]).getParent().getParent();
        Path settings = Application.getUserSettingsDirectory().toPath();
        // Ghidra adds a release-specific directory beneath application.settingsdir.
        // Place the prepared installer output there before asking the real reader to load it.
        try (var paths = Files.walk(prepared)) {
            for (Path source : paths.filter(Files::isRegularFile).toList()) {
                Path destination = settings.resolve(prepared.relativize(source));
                Files.createDirectories(destination.getParent());
                Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        GTheme theme = GTheme.loadTheme(settings.resolve("themes/OverworldWorkbench.theme").toFile());
        if (!"Overworld Workbench".equals(theme.getName())) throw new AssertionError("Theme name");
        for (String id : theme.getColorIds()) {
            if (theme.getResolvedColor(id) == null) throw new AssertionError(id);
        }
        if (theme.getIconIds().size() != 22) throw new AssertionError("Expected all 22 icon assignments");
        for (String id : theme.getIconIds()) {
            var icon = theme.getResolvedIcon(id);
            if (icon == null || icon.getIconWidth() <= 0) throw new AssertionError(id);
        }
        System.out.println("PASS: installed plain theme loads with all colors and icons resolved");
        System.exit(0);
    }
}
