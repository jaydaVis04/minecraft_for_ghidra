// Apply all Overworld Workbench panels and skins from one Script Manager command.
// @category Overworld
// @menupath Window.Apply Overworld Workbench

import ghidra.app.script.GhidraScript;
import ghidra.app.services.CodeViewerService;
import ghidra.app.plugin.core.functiongraph.FGProvider;
import docking.ComponentProvider;

/**
 * One-command setup for the visual theme add-ons. Existing toggle skins are detected and
 * left enabled; the artwork panels already focus their existing provider when run again.
 */
public class ApplyOverworldTheme extends GhidraScript {
    private int attempted;
    private int alreadyEnabled;
    private int unavailable;

    @Override public void run() throws Exception {
        if (state.getTool() == null) {
            printerr("Open a graphical CodeBrowser tool, then run ApplyOverworldTheme.java.");
            return;
        }

        // The welcome and landscape panels are idempotent: their scripts focus an existing panel.
        runStep("OpenOverworldWorkbench.java");
        runStep("OpenOverworldWelcome.java");

        CodeViewerService codeViewer = state.getTool().getService(CodeViewerService.class);
        if (codeViewer == null || codeViewer.getListingPanel() == null) {
            unavailable++;
            println("Listing skin skipped: open a CodeBrowser Listing first.");
        } else if (codeViewer.getListingPanel().getClientProperty("overworld.listing.skin") != null) {
            alreadyEnabled++;
        } else {
            runStep("ToggleMinecraftListingSkin.java");
        }

        Object graphProvider = state.getTool().getComponentProvider("Function Graph");
        if (!(graphProvider instanceof FGProvider)) {
            unavailable++;
            println("Redstone graph skin skipped: open Window > Function Graph first.");
        } else if (((ComponentProvider)graphProvider).getComponent()
                .getClientProperty("overworld.redstone.graph.restore") != null) {
            alreadyEnabled++;
        } else {
            runStep("ToggleRedstoneGraphSkin.java");
        }

        ComponentProvider scriptManager = state.getTool().getComponentProvider("Script Manager");
        if (scriptManager == null) {
            unavailable++;
            println("Enchanting Script Manager skin skipped: open Script Manager first.");
        } else if (scriptManager.getComponent().getClientProperty("overworld.enchanting.restore") != null) {
            alreadyEnabled++;
        } else {
            runStep("ToggleEnchantingScriptManager.java");
        }

        println("Overworld setup finished: " + attempted + " scripts started, " + alreadyEnabled +
            " already enabled, " + unavailable + " unavailable. Run individual Toggle scripts to remove skins.");
    }

    private void runStep(String script) {
        try {
            runScript(script, state);
            attempted++;
        } catch (Exception error) {
            unavailable++;
            printerr("Could not run " + script + ": " + error.getMessage());
        }
    }
}
