import com.sun.source.tree.BlockTree;
import com.sun.source.tree.CaseTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.SwitchExpressionTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreePath;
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

public final class SwitchExpressionPorter {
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

    private static String indentation(String source, int position) {
        int lineStart = source.lastIndexOf('\n', position) + 1;
        StringBuilder indent = new StringBuilder();
        for (int i = lineStart; i < position; i++) {
            char c = source.charAt(i);
            if (c != ' ' && c != '\t') break;
            indent.append(c);
        }
        return indent.toString();
    }

    private static boolean abrupt(StatementTree statement) {
        return statement instanceof com.sun.source.tree.ReturnTree
                || statement instanceof com.sun.source.tree.ThrowTree
                || statement instanceof com.sun.source.tree.BreakTree
                || statement instanceof com.sun.source.tree.ContinueTree
                || statement instanceof com.sun.source.tree.YieldTree;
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
        int changedExpressions = 0;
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
            final int[] fileExpressions = {0};
            final int[] fileSkipped = {0};
            final int[] counter = {0};
            new TreePathScanner<Void, Void>() {
                @Override
                public Void visitSwitchExpression(SwitchExpressionTree node, Void unused) {
                    TreePath parent = getCurrentPath().getParentPath();
                    Tree statement = null;
                    String targetType = null;
                    while (parent != null) {
                        Tree leaf = parent.getLeaf();
                        if (leaf instanceof VariableTree && ((VariableTree) leaf).getInitializer() == node) {
                            VariableTree variable = (VariableTree) leaf;
                            statement = variable;
                            targetType = variable.getType().toString();
                            break;
                        }
                        if (leaf instanceof ReturnTree && ((ReturnTree) leaf).getExpression() == node) {
                            statement = leaf;
                            TreePath methodPath = parent.getParentPath();
                            while (methodPath != null && !(methodPath.getLeaf() instanceof MethodTree)) {
                                methodPath = methodPath.getParentPath();
                            }
                            if (methodPath != null) {
                                targetType = ((MethodTree) methodPath.getLeaf()).getReturnType().toString();
                            }
                            break;
                        }
                        parent = parent.getParentPath();
                    }
                    if (statement == null || targetType == null) {
                        fileSkipped[0]++;
                        return super.visitSwitchExpression(node, unused);
                    }
                    int statementStart = (int) positions.getStartPosition(unit, statement);
                    int nodeStart = (int) positions.getStartPosition(unit, node);
                    int nodeEnd = (int) positions.getEndPosition(unit, node);
                    String indent = indentation(source, statementStart);
                    String temp = "axtroxx$switch" + counter[0]++;
                    StringBuilder generated = new StringBuilder();
                    generated.append(indent).append(targetType).append(' ').append(temp).append(";\n");
                    generated.append(indent).append("switch (")
                            .append(text(source, unit, positions, node.getExpression())).append(") {\n");
                    for (CaseTree caseTree : node.getCases()) {
                        List<? extends ExpressionTree> labels = caseTree.getExpressions();
                        if (labels.isEmpty()) {
                            generated.append(indent).append("    default:\n");
                        } else {
                            for (ExpressionTree label : labels) {
                                generated.append(indent).append("    case ")
                                        .append(text(source, unit, positions, label)).append(":\n");
                            }
                        }
                        Tree bodyTree = caseTree.getBody();
                        if (bodyTree == null) {
                            fileSkipped[0]++;
                            return super.visitSwitchExpression(node, unused);
                        }
                        if (bodyTree instanceof BlockTree) {
                            String body = text(source, unit, positions, bodyTree);
                            boolean yields = body.matches("(?s).*\\byield\\s+.*");
                            body = body.replaceAll("\\byield\\s+", java.util.regex.Matcher.quoteReplacement(temp + " = "));
                            if (yields) {
                                int close = body.lastIndexOf('}');
                                body = body.substring(0, close) + indent + "        break;\n" + indent + "    " + body.substring(close);
                            }
                            generated.append(indent).append("    ").append(body).append('\n');
                        } else if (bodyTree instanceof ExpressionTree) {
                            generated.append(indent).append("        ").append(temp).append(" = ")
                                    .append(text(source, unit, positions, bodyTree)).append(";\n");
                            generated.append(indent).append("        break;\n");
                        } else if (bodyTree instanceof StatementTree) {
                            StatementTree body = (StatementTree) bodyTree;
                            generated.append(indent).append("        ")
                                    .append(text(source, unit, positions, body)).append('\n');
                            if (!abrupt(body)) generated.append(indent).append("        break;\n");
                        }
                    }
                    generated.append(indent).append("}\n");
                    edits.add(new Edit(statementStart, statementStart, generated.toString()));
                    edits.add(new Edit(nodeStart, nodeEnd, temp));
                    fileExpressions[0]++;
                    return super.visitSwitchExpression(node, unused);
                }
            }.scan(unit, null);
            if (edits.isEmpty()) {
                skipped += fileSkipped[0];
                continue;
            }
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
            changedExpressions += fileExpressions[0];
            skipped += fileSkipped[0];
        }
        files.close();
        System.out.println("converted_expressions=" + changedExpressions + " files=" + changedFiles + " skipped=" + skipped);
    }
}
