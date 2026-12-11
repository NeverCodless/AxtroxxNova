import com.sun.source.tree.BindingPatternTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.BreakTree;
import com.sun.source.tree.CaseLabelTree;
import com.sun.source.tree.CaseTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ConstantCaseLabelTree;
import com.sun.source.tree.DefaultCaseLabelTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.PatternCaseLabelTree;
import com.sun.source.tree.PatternTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.SwitchTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

public final class PatternSwitchPorter {
    private static final class Edit {
        final int start;
        final int end;
        final String text;
        Edit(int start, int end, String text) {
            this.start = start;
            this.end = end;
            this.text = text;
        }
    }

    private static String text(String source, CompilationUnitTree unit, SourcePositions positions, Tree tree) {
        int start = (int) positions.getStartPosition(unit, tree);
        int end = (int) positions.getEndPosition(unit, tree);
        return source.substring(start, end);
    }

    private static String indent(String source, int position) {
        int lineStart = source.lastIndexOf('\n', position) + 1;
        StringBuilder result = new StringBuilder();
        for (int i = lineStart; i < position; i++) {
            char c = source.charAt(i);
            if (c != ' ' && c != '\t') break;
            result.append(c);
        }
        return result.toString();
    }

    private static String bodyText(String source, CompilationUnitTree unit, SourcePositions positions, StatementTree statement) {
        String body = text(source, unit, positions, statement);
        if (statement instanceof BlockTree) {
            body = body.replaceAll("\\bbreak;\\s*}", "}");
        }
        return body;
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args.length > 0 ? args[0] : "src/main/java");
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<JavaFileObject>();
        StandardJavaFileManager files = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8);
        List<Path> paths = new ArrayList<Path>();
        try (java.util.stream.Stream<Path> stream = Files.walk(root)) {
            stream.filter(path -> path.toString().endsWith(".java")).forEach(paths::add);
        }
        int changedFiles = 0;
        int changedSwitches = 0;
        int skipped = 0;
        for (Path path : paths) {
            String source = Files.readString(path, StandardCharsets.UTF_8);
            JavacTask task = (JavacTask) compiler.getTask(
                    null, files, diagnostics, Arrays.asList("-proc:none", "-source", "21"), null,
                    files.getJavaFileObjects(path.toFile()));
            CompilationUnitTree unit = task.parse().iterator().next();
            Trees trees = Trees.instance(task);
            SourcePositions positions = trees.getSourcePositions();
            List<Edit> edits = new ArrayList<Edit>();
            final int[] fileSwitches = {0};
            final boolean[] skipFile = {false};
            new TreePathScanner<Void, Void>() {
                @Override
                public Void visitSwitch(SwitchTree node, Void unused) {
                    boolean pattern = false;
                    for (CaseTree caseTree : node.getCases()) {
                        for (CaseLabelTree label : caseTree.getLabels()) {
                            if (label instanceof PatternCaseLabelTree
                                    && ((PatternCaseLabelTree) label).getPattern() instanceof BindingPatternTree) pattern = true;
                        }
                    }
                    if (!pattern) return super.visitSwitch(node, unused);
                    int start = (int) positions.getStartPosition(unit, node);
                    int end = (int) positions.getEndPosition(unit, node);
                    String indentation = indent(source, start);
                    String selector = text(source, unit, positions, node.getExpression());
                    String temp = "axtroxx$patternSwitch" + fileSwitches[0];
                    StringBuilder generated = new StringBuilder();
                    generated.append(indentation).append("Object ").append(temp).append(" = ").append(selector).append(";\n");
                    boolean first = true;
                    for (CaseTree caseTree : node.getCases()) {
                        if (caseTree.getGuard() != null) {
                            skipFile[0] = true;
                            return super.visitSwitch(node, unused);
                        }
                        List<? extends CaseLabelTree> labels = caseTree.getLabels();
                        BindingPatternTree binding = null;
                        boolean isDefault = false;
                        for (CaseLabelTree label : labels) {
                            if (label instanceof PatternCaseLabelTree) {
                                PatternTree labelPattern = ((PatternCaseLabelTree) label).getPattern();
                                if (!(labelPattern instanceof BindingPatternTree)) {
                                    skipFile[0] = true;
                                    return super.visitSwitch(node, unused);
                                }
                                binding = (BindingPatternTree) labelPattern;
                            } else if (label instanceof DefaultCaseLabelTree) isDefault = true;
                            else if (label instanceof ConstantCaseLabelTree) {
                                skipFile[0] = true;
                                return super.visitSwitch(node, unused);
                            }
                        }
                        generated.append(indentation);
                        if (first) {
                            generated.append("if (");
                            first = false;
                        } else {
                            generated.append("else if (");
                        }
                        if (isDefault) {
                            generated.append("false");
                        } else if (binding != null) {
                            String type = binding.getVariable().getType().toString();
                            generated.append(temp).append(" instanceof ").append(type);
                        } else {
                            skipFile[0] = true;
                            return super.visitSwitch(node, unused);
                        }
                        generated.append(") {\n");
                        if (binding != null) {
                            String type = binding.getVariable().getType().toString();
                            String variable = binding.getVariable().getName().toString();
                            generated.append(indentation).append("    ").append(type).append(' ').append(variable)
                                    .append(" = (").append(type).append(") ").append(temp).append(";\n");
                        }
                        List<? extends StatementTree> statements = caseTree.getStatements();
                        int count = statements.size();
                        if (count > 0 && statements.get(count - 1) instanceof BreakTree) count--;
                        for (int i = 0; i < count; i++) {
                            String body = bodyText(source, unit, positions, statements.get(i));
                            generated.append(indentation).append("    ").append(body).append('\n');
                        }
                        generated.append(indentation).append("}");
                    }
                    if (!first) generated.append("\n").append(indentation);
                    edits.add(new Edit(start, end, generated.toString()));
                    fileSwitches[0]++;
                    return super.visitSwitch(node, unused);
                }
            }.scan(unit, null);
            if (skipFile[0]) {
                skipped++;
                continue;
            }
            if (edits.isEmpty()) continue;
            edits.sort(Comparator.comparingInt((Edit edit) -> edit.start).reversed());
            StringBuilder output = new StringBuilder(source);
            int lastStart = source.length() + 1;
            for (Edit edit : edits) {
                if (edit.end > lastStart) continue;
                output.replace(edit.start, edit.end, edit.text);
                lastStart = edit.start;
            }
            Files.writeString(path, output.toString(), StandardCharsets.UTF_8);
            changedFiles++;
            changedSwitches += fileSwitches[0];
        }
        files.close();
        System.out.println("converted_switches=" + changedSwitches + " files=" + changedFiles + " skipped=" + skipped);
    }
}
