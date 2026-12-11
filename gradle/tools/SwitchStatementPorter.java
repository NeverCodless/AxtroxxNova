import com.sun.source.tree.BlockTree;
import com.sun.source.tree.BreakTree;
import com.sun.source.tree.CaseTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ContinueTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.SwitchExpressionTree;
import com.sun.source.tree.SwitchTree;
import com.sun.source.tree.ThrowTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.YieldTree;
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

public final class SwitchStatementPorter {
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

    private static boolean abrupt(StatementTree statement) {
        if (statement == null) return true;
        if (statement instanceof ReturnTree || statement instanceof ThrowTree
                || statement instanceof BreakTree || statement instanceof ContinueTree
                || statement instanceof YieldTree) return true;
        if (statement instanceof BlockTree) {
            List<? extends StatementTree> statements = ((BlockTree) statement).getStatements();
            return !statements.isEmpty() && abrupt(statements.get(statements.size() - 1));
        }
        return false;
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
        int changedCases = 0;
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
            final int[] fileCases = {0};
            final boolean[] skipFile = {false};
            new TreePathScanner<Void, Void>() {
                @Override
                public Void visitSwitchExpression(SwitchExpressionTree node, Void unused) {
                    return unused;
                }

                @Override
                public Void visitSwitch(SwitchTree node, Void unused) {
                    boolean hasArrow = false;
                    for (CaseTree caseTree : node.getCases()) {
                        if (caseTree.getBody() != null) {
                            hasArrow = true;
                            break;
                        }
                    }
                    if (!hasArrow) return super.visitSwitch(node, unused);
                    for (CaseTree caseTree : node.getCases()) {
                        if (caseTree.getBody() == null) {
                            skipFile[0] = true;
                            return super.visitSwitch(node, unused);
                        }
                        List<? extends ExpressionTree> labels = caseTree.getExpressions();
                        StringBuilder header = new StringBuilder();
                        if (labels.isEmpty()) {
                            header.append("default: ");
                        } else {
                            for (ExpressionTree label : labels) {
                                int start = (int) positions.getStartPosition(unit, label);
                                int end = (int) positions.getEndPosition(unit, label);
                                String text = source.substring(start, end);
                                String withoutStrings = text.replaceAll("\"(?:\\\\.|[^\"\\\\])*\"", "\"\"");
                                if (text.equals("null") || withoutStrings.matches(".*\\s+.*")) {
                                    skipFile[0] = true;
                                    return super.visitSwitch(node, unused);
                                }
                                header.append("case ").append(text).append(": ");
                            }
                        }
                        Tree bodyTree = caseTree.getBody();
                        if (!(bodyTree instanceof StatementTree)) {
                            skipFile[0] = true;
                            return super.visitSwitch(node, unused);
                        }
                        StatementTree body = (StatementTree) bodyTree;
                        int caseStart = (int) positions.getStartPosition(unit, caseTree);
                        int bodyStart = (int) positions.getStartPosition(unit, body);
                        int bodyEnd = (int) positions.getEndPosition(unit, body);
                        edits.add(new Edit(caseStart, bodyStart, header.toString()));
                        if (!abrupt(body)) {
                            if (body instanceof BlockTree) {
                                int close = source.lastIndexOf('}', bodyEnd);
                                if (close >= bodyStart) {
                                    int lineStart = source.lastIndexOf('\n', caseStart) + 1;
                                    String indent = source.substring(lineStart, caseStart).replaceAll("[^ \\t].*$", "");
                                    edits.add(new Edit(close, close, "\n" + indent + "    break;\n" + indent));
                                }
                            } else {
                                edits.add(new Edit(bodyEnd, bodyEnd, " break;"));
                            }
                        }
                        fileCases[0]++;
                    }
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
            changedCases += fileCases[0];
        }
        files.close();
        System.out.println("converted_cases=" + changedCases + " files=" + changedFiles + " skipped_files=" + skipped);
    }
}
