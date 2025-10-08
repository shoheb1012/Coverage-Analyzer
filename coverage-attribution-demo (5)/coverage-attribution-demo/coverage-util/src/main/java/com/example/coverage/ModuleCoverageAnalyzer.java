package com.example.coverage;

import org.jacoco.core.analysis.*;
import org.jacoco.core.data.ExecutionData;
import org.jacoco.core.data.ExecutionDataStore;
import org.jacoco.core.tools.ExecFileLoader;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dependency-Aware Module Coverage Analyzer with Overlap Detection
 * Properly handles duplicate test coverage across modules
 */
public class ModuleCoverageAnalyzer {
    private final String projectDir;
    private final String moduleName;
    private final String rootDir;
    private final Set<String> relevantModules;
    private final String coverageDir;
    private final Map<String, ModuleInfo> allModules = new HashMap<>();
    private final Map<String, String> classToModuleMap = new HashMap<>();


    public ModuleCoverageAnalyzer(String projectDir, String moduleName,
                                  Set<String> relevantModules, String rootDir) {
        this.projectDir = projectDir;
        this.moduleName = moduleName;
        this.relevantModules = relevantModules;
        this.rootDir = rootDir;
        this.coverageDir = projectDir + "/build/module-coverage";

        discoverAllModules();
        buildClassToModuleMapping();
    }
    public static void main(String[] args) throws IOException {
        if (args.length < 4) {
            System.err.println("Usage: ModuleCoverageAnalyzer <projectDir> <moduleName> <relevantModules> <rootDir>");
            System.exit(1);
        }

        String projectDir = args[0];
        String moduleName = args[1];
        Set<String> relevantModules = new HashSet<>(Arrays.asList(args[2].split(",")));
        String rootDir = args[3];

        ModuleCoverageAnalyzer analyzer = new ModuleCoverageAnalyzer(
                projectDir, moduleName, relevantModules, rootDir);
        analyzer.analyzeModuleCoverage();
    }

    public void analyzeModuleCoverage() throws IOException {
         // Load execution data from relevant modules only
        Map<String, ExecutionDataStore> execDataByModule = loadRelevantExecutionData();

        if (execDataByModule.isEmpty()) {
            System.err.println("✗ ERROR: No coverage data found for any relevant module");
            return;
        }

        // Analyze coverage with proper overlap handling
        ModuleCoverageData coverageData = analyzeCoverageWithAttribution(execDataByModule);

        // Generate reports
        generateReports(coverageData, execDataByModule.keySet());

        System.out.println("\n Module coverage analysis complete!");
        System.out.println("  Reports generated in: " + coverageDir);
    }

    private Map<String, ExecutionDataStore> loadRelevantExecutionData() throws IOException {
        Map<String, ExecutionDataStore> execDataByModule = new HashMap<>();
        int skippedCount = 0;

        for (String relevantModule : relevantModules) {
            File execFile = new File(rootDir, relevantModule + "/build/module-coverage/" +
                    relevantModule + "-tests.exec");

            if (execFile.exists() && execFile.length() > 0) {
                try {
                    ExecFileLoader loader = new ExecFileLoader();
                    loader.load(execFile);
                    execDataByModule.put(relevantModule, loader.getExecutionDataStore());
                    System.out.println("  ✓ Loaded: " + relevantModule + " (" + execFile.length() + " bytes)");
                } catch (Exception e) {
                    System.err.println("  ✗ Failed to load " + relevantModule + ": " + e.getMessage());
                }
            } else {
                skippedCount++;
                System.out.println("  ⊘ Skipped: " + relevantModule + " (no coverage data)");
            }
        }

        System.out.println("  Summary: " + execDataByModule.size() + " loaded, " + skippedCount + " skipped");
        return execDataByModule;
    }

    private ModuleCoverageData analyzeCoverageWithAttribution(
            Map<String, ExecutionDataStore> execDataByModule) throws IOException {

        ModuleCoverageData result = new ModuleCoverageData(moduleName);
        ModuleInfo targetModuleInfo = allModules.get(moduleName);

        if (targetModuleInfo == null || targetModuleInfo.classDirs.isEmpty()) {
            System.err.println("✗ ERROR: No class directories found for module: " + moduleName);
            return result;
        }

        System.out.println("\n→ Analyzing coverage with overlap detection:");

        // STEP 1: Merge all execution data to get TRUE total coverage (union)
        System.out.println("  Step 1: Merging execution data from all sources...");
        ExecutionDataStore mergedData = new ExecutionDataStore();
        for (Map.Entry<String, ExecutionDataStore> entry : execDataByModule.entrySet()) {
            for (ExecutionData execData : entry.getValue().getContents()) {
                mergedData.put(execData);
            }
        }

        // STEP 2: Analyze with merged data to get TRUE total coverage

        CoverageBuilder totalCoverageBuilder = new CoverageBuilder();
        Analyzer totalAnalyzer = new Analyzer(mergedData, totalCoverageBuilder);

        for (File classDir : targetModuleInfo.classDirs) {
            if (classDir.exists()) {
                try {
                    totalAnalyzer.analyzeAll(classDir);
                } catch (IOException e) {
                    System.err.println("    Warning: Failed to analyze " + classDir + ": " + e.getMessage());
                }
            }
        }

        // Store true totals
        Map<String, TrueCoverage> trueCoverageMap = new HashMap<>();
        for (IClassCoverage classCov : totalCoverageBuilder.getClasses()) {
            String className = classCov.getName().replace('/', '.');
            if (isTestClass(className)) continue;

            ICounter instructionCounter = classCov.getInstructionCounter();
            ICounter branchCounter = classCov.getBranchCounter();
            ICounter methodCounter = classCov.getMethodCounter();

            TrueCoverage tc = new TrueCoverage();
            tc.totalInstructions = instructionCounter.getTotalCount();
            tc.coveredInstructions = instructionCounter.getCoveredCount();
            tc.totalBranches = branchCounter.getTotalCount();
            tc.coveredBranches = branchCounter.getCoveredCount();
            tc.totalMethods = methodCounter.getTotalCount();
            tc.coveredMethods = methodCounter.getCoveredCount();
            tc.isCovered = classCov.getClassCounter().getCoveredCount() > 0;

            trueCoverageMap.put(className, tc);
        }

        System.out.println("  Step 3: Analyzing attribution per source module...");

        // STEP 3: Analyze each source module individually for attribution
        for (Map.Entry<String, ExecutionDataStore> entry : execDataByModule.entrySet()) {
            String sourceModule = entry.getKey();
            ExecutionDataStore executionData = entry.getValue();

            System.out.println("    Analyzing " + sourceModule + " tests...");

            CoverageBuilder coverageBuilder = new CoverageBuilder();
            Analyzer analyzer = new Analyzer(executionData, coverageBuilder);

            for (File classDir : targetModuleInfo.classDirs) {
                if (classDir.exists()) {
                    try {
                        analyzer.analyzeAll(classDir);
                    } catch (IOException e) {
                        System.err.println("      Warning: Failed to analyze " + classDir);
                    }
                }
            }

            int coveredClasses = 0;
            int coveredInstructions = 0;

            for (IClassCoverage classCov : coverageBuilder.getClasses()) {
                String className = classCov.getName().replace('/', '.');
                if (isTestClass(className)) continue;

                ICounter instructionCounter = classCov.getInstructionCounter();
                ICounter branchCounter = classCov.getBranchCounter();
                ICounter methodCounter = classCov.getMethodCounter();

                int coveredInstr = instructionCounter.getCoveredCount();
                int coveredBranch = branchCounter.getCoveredCount();
                int coveredMethods = methodCounter.getCoveredCount();
                boolean classCovered = classCov.getClassCounter().getCoveredCount() > 0;

                if (coveredInstr > 0) {
                    coveredClasses++;
                    coveredInstructions += coveredInstr;
                }

                // Add attribution (this module's contribution)
                result.addAttribution(
                        sourceModule,
                        className,
                        coveredInstr,
                        coveredBranch,
                        coveredMethods,
                        classCovered
                );
            }

            if (coveredInstructions > 0) {
                System.out.println("      → " + sourceModule + " covers " + coveredClasses +
                        " classes, " + coveredInstructions + " instructions");
            }
        }

        // STEP 4: Set true totals from merged analysis
        result.setTrueTotals(trueCoverageMap);

        return result;
    }

    private void generateReports(ModuleCoverageData coverageData, Set<String> analyzedModules)
            throws IOException {
        Files.createDirectories(Paths.get(coverageDir));

        generateModuleSummaryReport(coverageData, analyzedModules);
        generateCrossModuleAttributionReport(coverageData);
        generateDetailedBreakdownReport(coverageData);
        generateModuleSummaryReportHtml(coverageData, analyzedModules);
    }

    private void generateModuleSummaryReport(ModuleCoverageData coverageData,
                                             Set<String> analyzedModules) throws IOException {
        Path reportFile = Paths.get(coverageDir, "module-coverage-summary.txt");

        try (FileWriter writer = new FileWriter(reportFile.toFile())) {
            writer.write("       MODULE COVERAGE SUMMARY                             \n");
            writer.write("Target Module: " + moduleName + "\n");
            writer.write("Generated: " + new Date() + "\n");
            writer.write("Analyzed Modules: " + analyzedModules.size() + " (relevant only)\n");
            writer.write("Skipped Modules: ~" + (allModules.size() - analyzedModules.size()) + " (unrelated)\n\n");

            if (coverageData.trueTotalInstructions == 0) {
                writer.write("No coverage data available for this module.\n");
                return;
            }

            double totalCoveragePct = (coverageData.trueCoveredInstructions * 100.0) / coverageData.trueTotalInstructions;
            double branchCoveragePct = coverageData.trueTotalBranches > 0 ?
                    (coverageData.trueCoveredBranches * 100.0) / coverageData.trueTotalBranches : 0.0;

            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write("OVERALL COVERAGE (True Total - No Overlaps)\n");
            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write(String.format("Instructions: %d / %d (%.1f%%)\n",
                    coverageData.trueCoveredInstructions, coverageData.trueTotalInstructions, totalCoveragePct));
            writer.write(String.format("Branches:     %d / %d (%.1f%%)\n",
                    coverageData.trueCoveredBranches, coverageData.trueTotalBranches, branchCoveragePct));
            writer.write(String.format("Methods:      %d / %d\n",
                    coverageData.trueCoveredMethods, coverageData.trueTotalMethods));
            writer.write(String.format("Classes:      %d / %d\n\n",
                    coverageData.trueCoveredClasses, coverageData.trueTotalClasses));

            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write("COVERAGE ATTRIBUTION (Where coverage came from)\n");
            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write("Note: Attribution shows what each module covers.\n");
            writer.write("      Totals may exceed overall coverage due to overlaps.\n\n");

            List<Map.Entry<String, SourceAttribution>> sortedAttribution =
                    coverageData.attributionBySource.entrySet().stream()
                            .sorted((a, b) -> Integer.compare(b.getValue().instructions, a.getValue().instructions))
                            .collect(Collectors.toList());

            int totalAttributed = 0;
            for (Map.Entry<String, SourceAttribution> entry : sortedAttribution) {
                String sourceModule = entry.getKey();
                SourceAttribution attr = entry.getValue();

                if (attr.instructions == 0) continue;

                totalAttributed += attr.instructions;

                double attrPctOfTotal = (attr.instructions * 100.0) / coverageData.trueTotalInstructions;
                double attrPctOfCovered = (attr.instructions * 100.0) / coverageData.trueCoveredInstructions;

                String label = sourceModule.equals(moduleName) ? "Own tests" : sourceModule;
                String type = sourceModule.equals(moduleName) ? "[Self]" : "[Cross-module]";

                writer.write(String.format("%-30s %s\n", label + ":", type));
                writer.write(String.format("  Covers:       %d instructions (%.1f%% of total)\n",
                        attr.instructions, attrPctOfTotal));
                writer.write(String.format("  Contribution: %.1f%% of covered instructions\n", attrPctOfCovered));
                writer.write(String.format("  Classes:      %d\n\n", attr.classes.size()));
            }

            // Overlap detection
            int overlapAmount = totalAttributed - coverageData.trueCoveredInstructions;
            if (overlapAmount > 0) {
                writer.write("════════════════════════════════════════════════════════════\n");
                writer.write("OVERLAP DETECTION\n");
                writer.write("════════════════════════════════════════════════════════════\n");
                writer.write(String.format("Total attributed:     %d instructions\n", totalAttributed));
                writer.write(String.format("Actual coverage:      %d instructions\n", coverageData.trueCoveredInstructions));
                writer.write(String.format("Overlap amount:       %d instructions (%.1f%%)\n\n",
                        overlapAmount, (overlapAmount * 100.0) / coverageData.trueCoveredInstructions));
                writer.write("This means some instructions are covered by multiple modules.\n\n");
            }

            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write("COVERED CLASSES (" + coverageData.coveredClassNames.size() + " total)\n");
            writer.write("═══════════════════════════════════════════════════════════\n");

            List<String> sortedClasses = new ArrayList<>(coverageData.coveredClassNames);
            Collections.sort(sortedClasses);
            for (String className : sortedClasses) {
                writer.write("  • " + className + "\n");
            }
        }

        System.out.println("  ✓ Generated: " + reportFile.getFileName());
    }

    private void generateCrossModuleAttributionReport(ModuleCoverageData coverageData) throws IOException {
        Path reportFile = Paths.get(coverageDir, "cross-module-attribution.txt");

        try (FileWriter writer = new FileWriter(reportFile.toFile())) {
            writer.write("╔════════════════════════════════════════════════════════════╗\n");
            writer.write("║       CROSS-MODULE COVERAGE ATTRIBUTION                    ║\n");
            writer.write("╚════════════════════════════════════════════════════════════╝\n\n");
            writer.write("Target Module: " + moduleName + "\n");
            writer.write("Generated: " + new Date() + "\n\n");

            if (coverageData.trueTotalInstructions == 0) {
                writer.write("No coverage data available.\n");
                return;
            }

            double totalPct = (coverageData.trueCoveredInstructions * 100.0) / coverageData.trueTotalInstructions;

            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write(String.format("True Total Coverage: %.1f%% (%d / %d instructions)\n",
                    totalPct, coverageData.trueCoveredInstructions, coverageData.trueTotalInstructions));
            writer.write(String.format("Classes Covered: %d / %d\n",
                    coverageData.trueCoveredClasses, coverageData.trueTotalClasses));
            writer.write("════════════════════════════════════════════════════════════\n\n");

            writer.write("Coverage Attribution by Source Module:\n");
            writer.write("────────────────────────────────────────────────────────────\n\n");

            List<Map.Entry<String, SourceAttribution>> sortedAttribution =
                    coverageData.attributionBySource.entrySet().stream()
                            .sorted((a, b) -> Integer.compare(b.getValue().instructions, a.getValue().instructions))
                            .collect(Collectors.toList());

            for (Map.Entry<String, SourceAttribution> attrEntry : sortedAttribution) {
                String sourceModule = attrEntry.getKey();
                SourceAttribution attr = attrEntry.getValue();

                if (attr.instructions == 0) continue;

                double attrPct = (attr.instructions * 100.0) / coverageData.trueTotalInstructions;
                double contributionPct = (attr.instructions * 100.0) / coverageData.trueCoveredInstructions;

                String moduleType = sourceModule.equals(moduleName) ?
                        "Own tests (Self-coverage)" : "Cross-module tests";

                writer.write(String.format("Source: %s\n", sourceModule));
                writer.write(String.format("Type:   %s\n", moduleType));
                writer.write(String.format("Coverage:\n"));
                writer.write(String.format("  • Covers %d instructions (%.1f%% of total module)\n",
                        attr.instructions, attrPct));
                writer.write(String.format("  • Contributes %.1f%% to covered instructions\n", contributionPct));
                writer.write(String.format("  • Touches %d classes\n", attr.classes.size()));

                if (!attr.classes.isEmpty()) {
                    writer.write("  Classes covered:\n");
                    List<String> sortedClasses = new ArrayList<>(attr.classes);
                    Collections.sort(sortedClasses);
                    for (String className : sortedClasses) {
                        writer.write("    - " + className + "\n");
                    }
                }

                writer.write("\n");
            }

            // Calculate overlaps
            int totalAttributed = coverageData.attributionBySource.values().stream()
                    .mapToInt(a -> a.instructions)
                    .sum();
            int overlapAmount = totalAttributed - coverageData.trueCoveredInstructions;

            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write("SUMMARY\n");
            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write(String.format("True coverage:          %d instructions (%.1f%%)\n",
                    coverageData.trueCoveredInstructions, totalPct));
            writer.write(String.format("Total attributed:       %d instructions\n", totalAttributed));
            writer.write(String.format("Overlap amount:         %d instructions\n", overlapAmount));
            writer.write(String.format("Contributing modules:   %d\n", coverageData.attributionBySource.size()));

            if (overlapAmount > 0) {
                writer.write(String.format("\nOverlap ratio:          %.1f%% (some instructions covered by multiple modules)\n",
                        (overlapAmount * 100.0) / coverageData.trueCoveredInstructions));
            }
        }

        System.out.println("  ✓ Generated: " + reportFile.getFileName());
    }

    private void generateDetailedBreakdownReport(ModuleCoverageData coverageData) throws IOException {
        Path reportFile = Paths.get(coverageDir, "detailed-coverage-breakdown.txt");

        try (FileWriter writer = new FileWriter(reportFile.toFile())) {
            writer.write("       DETAILED COVERAGE BREAKDOWN                          \n");

            writer.write("Module: " + moduleName + "\n");
            writer.write("Generated: " + new Date() + "\n\n");

            if (coverageData.trueTotalInstructions == 0) {
                writer.write("No coverage data available.\n");
                return;
            }

            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write("OVERALL METRICS (True Coverage - No Duplicates)\n");
            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write(String.format("Instructions: %d covered / %d total (%.1f%%)\n",
                    coverageData.trueCoveredInstructions, coverageData.trueTotalInstructions,
                    (coverageData.trueCoveredInstructions * 100.0) / coverageData.trueTotalInstructions));
            writer.write(String.format("Branches:     %d covered / %d total (%.1f%%)\n",
                    coverageData.trueCoveredBranches, coverageData.trueTotalBranches,
                    coverageData.trueTotalBranches > 0 ? (coverageData.trueCoveredBranches * 100.0) / coverageData.trueTotalBranches : 0.0));
            writer.write(String.format("Methods:      %d covered / %d total (%.1f%%)\n",
                    coverageData.trueCoveredMethods, coverageData.trueTotalMethods,
                    coverageData.trueTotalMethods > 0 ? (coverageData.trueCoveredMethods * 100.0) / coverageData.trueTotalMethods : 0.0));
            writer.write(String.format("Classes:      %d covered / %d total (%.1f%%)\n\n",
                    coverageData.trueCoveredClasses, coverageData.trueTotalClasses,
                    coverageData.trueTotalClasses > 0 ? (coverageData.trueCoveredClasses * 100.0) / coverageData.trueTotalClasses : 0.0));

            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write("ATTRIBUTION ANALYSIS\n");
            writer.write("════════════════════════════════════════════════════════════\n\n");

            List<Map.Entry<String, SourceAttribution>> sortedAttribution =
                    coverageData.attributionBySource.entrySet().stream()
                            .sorted((a, b) -> Integer.compare(b.getValue().instructions, a.getValue().instructions))
                            .collect(Collectors.toList());

            int rank = 1;
            for (Map.Entry<String, SourceAttribution> entry : sortedAttribution) {
                String sourceModule = entry.getKey();
                SourceAttribution attr = entry.getValue();

                if (attr.instructions == 0) continue;

                double pctOfTotal = (attr.instructions * 100.0) / coverageData.trueTotalInstructions;
                double pctOfCovered = (attr.instructions * 100.0) / coverageData.trueCoveredInstructions;

                writer.write(String.format("#%d - %s\n", rank++, sourceModule));
                writer.write(String.format("     Instructions:  %d (%.1f%% of total, %.1f%% of covered)\n",
                        attr.instructions, pctOfTotal, pctOfCovered));
                writer.write(String.format("     Classes:       %d\n", attr.classes.size()));
                writer.write(String.format("     Type:          %s\n\n",
                        sourceModule.equals(moduleName) ? "Self-coverage" : "Cross-module"));
            }

            writer.write("════════════════════════════════════════════════════════════\n");
            writer.write("ALL COVERED CLASSES (" + coverageData.coveredClassNames.size() + " total)\n");
            writer.write("════════════════════════════════════════════════════════════\n");

            List<String> sortedClasses = new ArrayList<>(coverageData.coveredClassNames);
            Collections.sort(sortedClasses);

            int classNum = 1;
            for (String className : sortedClasses) {
                writer.write(String.format("%3d. %s\n", classNum++, className));
            }
        }

        System.out.println("  ✓ Generated: " + reportFile.getFileName());
    }

    private void generateModuleSummaryReportHtml(ModuleCoverageData coverageData,
                                                 Set<String> analyzedModules) throws IOException {
        Path reportFile = Paths.get(coverageDir, "module-coverage-summary.html");

        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(reportFile, StandardCharsets.UTF_8))) {
            writer.println("<!DOCTYPE html>");
            writer.println("<html><head>");
            writer.println("<meta charset='UTF-8'>");
            writer.println("<title>Module Coverage Summary - " + moduleName + "</title>");
            writer.println("<style>");
            writer.println("body { font-family: 'Segoe UI', Arial, sans-serif; margin: 20px; background: #f5f5f5; }");
            writer.println(".container { max-width: 1200px; margin: 0 auto; background: white; padding: 30px; border-radius: 8px; box-shadow: 0 2px 4px rgba(0,0,0,0.1); }");
            writer.println("h1 { color: #2c3e50; border-bottom: 3px solid #3498db; padding-bottom: 10px; }");
            writer.println("h2 { color: #34495e; margin-top: 30px; border-bottom: 2px solid #ecf0f1; padding-bottom: 8px; }");
            writer.println(".metric-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(250px, 1fr)); gap: 15px; margin: 20px 0; }");
            writer.println(".metric-card { background: #ecf0f1; padding: 15px; border-radius: 5px; border-left: 4px solid #3498db; }");
            writer.println(".metric-label { font-size: 0.9em; color: #7f8c8d; text-transform: uppercase; }");
            writer.println(".metric-value { font-size: 1.8em; font-weight: bold; color: #2c3e50; margin-top: 5px; }");
            writer.println(".progress-bar { width: 100%; height: 25px; background: #ecf0f1; border-radius: 12px; overflow: hidden; margin: 10px 0; }");
            writer.println(".progress-fill { height: 100%; background: linear-gradient(90deg, #3498db, #2ecc71); display: flex; align-items: center; justify-content: center; color: white; font-weight: bold; font-size: 0.9em; }");
            writer.println("table { border-collapse: collapse; width: 100%; margin-top: 15px; }");
            writer.println("th, td { border: 1px solid #ddd; padding: 12px; text-align: left; }");
            writer.println("th { background-color: #34495e; color: white; font-weight: 600; }");
            writer.println("tr:nth-child(even) { background-color: #f9f9f9; }");
            writer.println("tr:hover { background-color: #e8f4f8; }");
            writer.println(".badge { display: inline-block; padding: 4px 8px; border-radius: 3px; font-size: 0.85em; font-weight: 600; }");
            writer.println(".badge-self { background: #3498db; color: white; }");
            writer.println(".badge-cross { background: #e67e22; color: white; }");
            writer.println(".info-box { background: #e8f4f8; border-left: 4px solid #3498db; padding: 15px; margin: 20px 0; border-radius: 4px; }");
            writer.println(".warning-box { background: #fff3cd; border-left: 4px solid #ffc107; padding: 15px; margin: 20px 0; border-radius: 4px; }");
            writer.println(".class-list { columns: 2; column-gap: 20px; }");
            writer.println(".class-item { break-inside: avoid; padding: 5px 0; }");
            writer.println("</style></head><body>");

            writer.println("<div class='container'>");
            writer.println("<h1> Module Coverage Summary</h1>");

            writer.println("<div class='info-box'>");
            writer.println("<strong>Target Module:</strong> " + moduleName + "<br>");
            writer.println("<strong>Generated:</strong> " + new Date() + "<br>");
            writer.println("<strong>Analyzed Modules:</strong> " + analyzedModules.size() + " (relevant only)<br>");
            writer.println("<strong>Optimization:</strong> Skipped ~" + (allModules.size() - analyzedModules.size()) +
                    " unrelated modules");
            writer.println("</div>");

            if (coverageData.trueTotalInstructions == 0) {
                writer.println("<p>No coverage data available for this module.</p>");
            } else {
                double instructionPct = (coverageData.trueCoveredInstructions * 100.0) / coverageData.trueTotalInstructions;
                double branchPct = coverageData.trueTotalBranches > 0 ?
                        (coverageData.trueCoveredBranches * 100.0) / coverageData.trueTotalBranches : 0.0;
                double methodPct = coverageData.trueTotalMethods > 0 ?
                        (coverageData.trueCoveredMethods * 100.0) / coverageData.trueTotalMethods : 0.0;
                double classPct = coverageData.trueTotalClasses > 0 ?
                        (coverageData.trueCoveredClasses * 100.0) / coverageData.trueTotalClasses : 0.0;

                // Overall metrics
                writer.println("<h2>Overall Coverage (True Total - No Overlaps)</h2>");
                writer.println("<div class='metric-grid'>");

                writer.println("<div class='metric-card'>");
                writer.println("<div class='metric-label'>Instructions</div>");
                writer.println(String.format("<div class='metric-value'>%.1f%%</div>", instructionPct));
                writer.println(String.format("<div>%d / %d</div>", coverageData.trueCoveredInstructions, coverageData.trueTotalInstructions));
                writer.println("</div>");

                writer.println("<div class='metric-card'>");
                writer.println("<div class='metric-label'>Branches</div>");
                writer.println(String.format("<div class='metric-value'>%.1f%%</div>", branchPct));
                writer.println(String.format("<div>%d / %d</div>", coverageData.trueCoveredBranches, coverageData.trueTotalBranches));
                writer.println("</div>");

                writer.println("<div class='metric-card'>");
                writer.println("<div class='metric-label'>Methods</div>");
                writer.println(String.format("<div class='metric-value'>%.1f%%</div>", methodPct));
                writer.println(String.format("<div>%d / %d</div>", coverageData.trueCoveredMethods, coverageData.trueTotalMethods));
                writer.println("</div>");

                writer.println("<div class='metric-card'>");
                writer.println("<div class='metric-label'>Classes</div>");
                writer.println(String.format("<div class='metric-value'>%.1f%%</div>", classPct));
                writer.println(String.format("<div>%d / %d</div>", coverageData.trueCoveredClasses, coverageData.trueTotalClasses));
                writer.println("</div>");

                writer.println("</div>");

                // Progress bar
                writer.println("<div class='progress-bar'>");
                writer.println(String.format("<div class='progress-fill' style='width: %.1f%%'>%.1f%% Coverage</div>",
                        instructionPct, instructionPct));
                writer.println("</div>");

                // Attribution table
                writer.println("<h2>Coverage Attribution (Where Coverage Came From)</h2>");

                // Check for overlaps
                int totalAttributed = coverageData.attributionBySource.values().stream()
                        .mapToInt(a -> a.instructions)
                        .sum();
                int overlapAmount = totalAttributed - coverageData.trueCoveredInstructions;

                if (overlapAmount > 0) {
                    writer.println("<div class='warning-box'>");
                    writer.println("<strong>⚠️ Overlap Detected:</strong> Some instructions are covered by multiple modules.<br>");
                    writer.println(String.format("Total attributed: %d instructions | Actual coverage: %d instructions | Overlap: %d instructions (%.1f%%)",
                            totalAttributed, coverageData.trueCoveredInstructions, overlapAmount,
                            (overlapAmount * 100.0) / coverageData.trueCoveredInstructions));
                    writer.println("</div>");
                }

                writer.println("<table>");
                writer.println("<tr><th>Source Module</th><th>Type</th><th>Instructions</th><th>% of Total</th><th>% of Covered</th><th>Classes</th></tr>");

                List<Map.Entry<String, SourceAttribution>> sortedAttribution =
                        coverageData.attributionBySource.entrySet().stream()
                                .sorted((a, b) -> Integer.compare(b.getValue().instructions, a.getValue().instructions))
                                .collect(Collectors.toList());

                for (Map.Entry<String, SourceAttribution> entry : sortedAttribution) {
                    String sourceModule = entry.getKey();
                    SourceAttribution attr = entry.getValue();

                    if (attr.instructions == 0) continue;

                    double pctOfTotal = (attr.instructions * 100.0) / coverageData.trueTotalInstructions;
                    double pctOfCovered = (attr.instructions * 100.0) / coverageData.trueCoveredInstructions;

                    boolean isSelf = sourceModule.equals(moduleName);
                    String badge = isSelf ?
                            "<span class='badge badge-self'>Self</span>" :
                            "<span class='badge badge-cross'>Cross-Module</span>";

                    writer.println("<tr>");
                    writer.println("<td><strong>" + sourceModule + "</strong></td>");
                    writer.println("<td>" + badge + "</td>");
                    writer.println("<td>" + attr.instructions + "</td>");
                    writer.println(String.format("<td>%.1f%%</td>", pctOfTotal));
                    writer.println(String.format("<td>%.1f%%</td>", pctOfCovered));
                    writer.println("<td>" + attr.classes.size() + "</td>");
                    writer.println("</tr>");
                }

                writer.println("</table>");

                // Covered classes
                writer.println("<h2>Covered Classes (" + coverageData.coveredClassNames.size() + " total)</h2>");
                writer.println("<div class='class-list'>");

                List<String> sortedClasses = new ArrayList<>(coverageData.coveredClassNames);
                Collections.sort(sortedClasses);

                for (String className : sortedClasses) {
                    writer.println("<div class='class-item'>• " + className + "</div>");
                }

                writer.println("</div>");
            }

            writer.println("</div></body></html>");
        }

        System.out.println("  ✓ Generated: " + reportFile.getFileName());
    }

    private void discoverAllModules() {
        File root = new File(rootDir);
        if (!root.exists() || !root.isDirectory()) {
            System.err.println("Warning: Root directory not found: " + rootDir);
            return;
        }

        File[] moduleDirs = root.listFiles(File::isDirectory);
        if (moduleDirs == null) return;

        for (File moduleDir : moduleDirs) {
            String name = moduleDir.getName();
            if (name.startsWith(".") || name.equals("build") || name.equals("target") ||
                    name.equals("gradle") || name.equals(".gradle")) {
                continue;
            }

            ModuleInfo info = new ModuleInfo(name);

            // Main classes (Java + Kotlin)
            addClassDirIfExists(info, new File(moduleDir, "build/classes/java/main"));
            addClassDirIfExists(info, new File(moduleDir, "build/classes/kotlin/main"));
            addClassDirIfExists(info, new File(moduleDir, "target/classes"));

            // Test fixtures (Java + Kotlin)
            addClassDirIfExists(info, new File(moduleDir, "build/classes/java/testFixtures"));
            addClassDirIfExists(info, new File(moduleDir, "build/classes/kotlin/testFixtures"));

            if (!info.classDirs.isEmpty()) {
                allModules.put(name, info);
            }
        }
    }

    private void addClassDirIfExists(ModuleInfo info, File dir) {
        if (dir.exists() && dir.isDirectory()) {
            info.classDirs.add(dir);
        }
    }

    private void buildClassToModuleMapping() {
        for (Map.Entry<String, ModuleInfo> entry : allModules.entrySet()) {
            String moduleName = entry.getKey();
            ModuleInfo info = entry.getValue();

            for (File classDir : info.classDirs) {
                mapClassesInDirectory(classDir, "", moduleName);
            }
        }
    }

    private void mapClassesInDirectory(File dir, String packagePrefix, String moduleName) {
        File[] files = dir.listFiles();
        if (files == null) return;

        for (File file : files) {
            if (file.isDirectory()) {
                String newPrefix = packagePrefix.isEmpty() ?
                        file.getName() : packagePrefix + "." + file.getName();
                mapClassesInDirectory(file, newPrefix, moduleName);
            } else if (file.getName().endsWith(".class")) {
                String className = packagePrefix + "." +
                        file.getName().replace(".class", "");
                classToModuleMap.put(className, moduleName);
            }
        }
    }

    private boolean isTestClass(String className) {
        return className.contains(".test.") ||
                className.contains(".tests.") ||
                className.endsWith("Test") ||
                className.endsWith("Tests") ||
                className.contains("Test$") ||
                className.matches(".*Test\\$.*");
    }

    // Data structures
    private static class ModuleInfo {
        final String name;
        final List<File> classDirs = new ArrayList<>();

        ModuleInfo(String name) {
            this.name = name;
        }
    }

    private static class TrueCoverage {
        int totalInstructions = 0;
        int coveredInstructions = 0;
        int totalBranches = 0;
        int coveredBranches = 0;
        int totalMethods = 0;
        int coveredMethods = 0;
        boolean isCovered = false;
    }

    private static class ModuleCoverageData {
        final String sourceModule;
        final Map<String, SourceAttribution> attributionBySource = new HashMap<>();
        final Set<String> coveredClassNames = new HashSet<>();

        // True totals (from merged execution data - no overlaps)
        int trueTotalInstructions = 0;
        int trueCoveredInstructions = 0;
        int trueTotalBranches = 0;
        int trueCoveredBranches = 0;
        int trueTotalMethods = 0;
        int trueCoveredMethods = 0;
        int trueTotalClasses = 0;
        int trueCoveredClasses = 0;

        ModuleCoverageData(String sourceModule) {
            this.sourceModule = sourceModule;
        }

        void addAttribution(String sourceModule, String className,
                            int coveredInstr, int coveredBranch, int coveredMethods,
                            boolean classCovered) {

            SourceAttribution attr = attributionBySource.computeIfAbsent(
                    sourceModule, k -> new SourceAttribution());

            attr.instructions += coveredInstr;
            attr.branches += coveredBranch;
            attr.methods += coveredMethods;
            if (classCovered) {
                attr.classes.add(className);
                coveredClassNames.add(className);
            }
        }

        void setTrueTotals(Map<String, TrueCoverage> trueCoverageMap) {
            for (TrueCoverage tc : trueCoverageMap.values()) {
                this.trueTotalInstructions += tc.totalInstructions;
                this.trueCoveredInstructions += tc.coveredInstructions;
                this.trueTotalBranches += tc.totalBranches;
                this.trueCoveredBranches += tc.coveredBranches;
                this.trueTotalMethods += tc.totalMethods;
                this.trueCoveredMethods += tc.coveredMethods;
                this.trueTotalClasses++;
                if (tc.isCovered) {
                    this.trueCoveredClasses++;
                }
            }
        }
    }

    private static class SourceAttribution {
        int instructions = 0;
        int branches = 0;
        int methods = 0;
        final Set<String> classes = new HashSet<>();
    }

}