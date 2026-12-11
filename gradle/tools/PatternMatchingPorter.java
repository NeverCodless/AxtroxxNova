import com.sun.source.tree.BlockTree;
import com.sun.source.tree.BindingPatternTree;
import com.sun.source.tree.BreakTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.ContinueTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.InstanceOfTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.ThrowTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.tree.YieldTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.TreeScanner;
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

public final class PatternMatchingPorter {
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
        if (statement == null) return false;
        if (statement instanceof ReturnTree || statement instanceof ThrowTree
                || statement instanceof BreakTree || statement instanceof ContinueTree
                || statement instanceof YieldTree) return true;
        if (statement instanceof BlockTree) {
            List<? extends StatementTree> statements = ((BlockTree) statement).getStatements();
            return !statements.isEmpty() && abrupt(statements.get(statements.size() - 1));
        }
        return false;
    }

    private static void addFollowingStatements(TreePath statementPath, List<Tree> scopes) {
        TreePath blockPath = statementPath.getParentPath();
        while (blockPath != null && !(blockPath.getLeaf() instanceof BlockTree)) {
            blockPath = blockPath.getParentPath();
        }
        if (blockPath == null) return;
        BlockTree block = (BlockTree) blockPath.getLeaf();
        boolean found = false;
        for (StatementTree statement : block.getStatements()) {
            if (found) scopes.add(statement);
            if (statement == statementPath.getLeaf()) found = true;
        }
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args.length > 0 ? args[0] : "src/main/java");
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<JavaFileObject>();
        StandardJavaFileManager files = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8);
        int changedFiles = 0;
        int changedPatterns = 0;
        List<Path> paths = new ArrayList<Path>();
        try (java.util.stream.Stream<Path> stream = Files.walk(root)) {
            stream.filter(path -> path.toString().endsWith(".java")).forEach(paths::add);
        }
        for (Path path : paths) {
            String source = Files.readString(path, StandardCharsets.UTF_8);
            JavacTask task = (JavacTask) compiler.getTask(
                    null, files, diagnostics, Arrays.asList("-proc:none", "-source", "21"), null,
                    files.getJavaFileObjects(path.toFile()));
            CompilationUnitTree unit = task.parse().iterator().next();
            Trees trees = Trees.instance(task);
            SourcePositions positions = trees.getSourcePositions();
            List<Edit> edits = new ArrayList<Edit>();
            final int[] filePatterns = {0};
            new TreePathScanner<Void, Void>() {
                @Override
                public Void visitInstanceOf(InstanceOfTree node, Void unused) {
                    if (!(node.getPattern() instanceof BindingPatternTree)) return super.visitInstanceOf(node, unused);
                    BindingPatternTree pattern = (BindingPatternTree) node.getPattern();
                    String variable = pattern.getVariable().getName().toString();
                    String type = pattern.getVariable().getType().toString();
                    String expression = source.substring(
                            (int) positions.getStartPosition(unit, node.getExpression()),
                            (int) positions.getEndPosition(unit, node.getExpression()));
                    int nodeStart = (int) positions.getStartPosition(unit, node);
                    int nodeEnd = (int) positions.getEndPosition(unit, node);
                    edits.add(new Edit(nodeStart, nodeEnd, expression + " instanceof " + type));

                    List<Tree> scopes = new ArrayList<Tree>();
                    TreePath parent = getCurrentPath().getParentPath();
                    while (parent != null) {
                        Tree leaf = parent.getLeaf();
                        if (leaf instanceof IfTree) {
                            IfTree tree = (IfTree) leaf;
                            scopes.add(tree.getCondition());
                            scopes.add(tree.getThenStatement());
                            scopes.add(tree.getElseStatement());
                            if (abrupt(tree.getThenStatement())) addFollowingStatements(parent, scopes);
                            break;
                        }
                        if (leaf instanceof WhileLoopTree) {
                            WhileLoopTree tree = (WhileLoopTree) leaf;
                            scopes.add(tree.getCondition());
                            scopes.add(tree.getStatement());
                            break;
                        }
                        if (leaf instanceof ForLoopTree) {
                            ForLoopTree tree = (ForLoopTree) leaf;
                            scopes.add(tree.getCondition());
                            scopes.add(tree.getStatement());
                            break;
                        }
                        if (leaf instanceof ReturnTree) {
                            scopes.add(((ReturnTree) leaf).getExpression());
                            break;
                        }
                        if (leaf instanceof VariableTree) {
                            scopes.add(((VariableTree) leaf).getInitializer());
                            break;
                        }
                        if (leaf instanceof ConditionalExpressionTree) {
                            ConditionalExpressionTree tree = (ConditionalExpressionTree) leaf;
                            scopes.add(tree.getTrueExpression());
                            break;
                        }
                        parent = parent.getParentPath();
                    }
                    for (Tree scope : scopes) {
                        if (scope == null) continue;
                        new TreeScanner<Void, Void>() {
                            @Override
                            public Void visitIdentifier(IdentifierTree identifier, Void ignored) {
                                if (!identifier.getName().contentEquals(variable)) return super.visitIdentifier(identifier, ignored);
                                int start = (int) positions.getStartPosition(unit, identifier);
                                int end = (int) positions.getEndPosition(unit, identifier);
                                if (start >= nodeStart && end <= nodeEnd) return super.visitIdentifier(identifier, ignored);
                                edits.add(new Edit(start, end, "((" + type + ") (" + expression + "))"));
                                return super.visitIdentifier(identifier, ignored);
                            }
                        }.scan(scope, null);
                    }
                    filePatterns[0]++;
                    return super.visitInstanceOf(node, unused);
                }
            }.scan(unit, null);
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
            changedPatterns += filePatterns[0];
        }
        files.close();
        System.out.println("converted=" + changedPatterns + " files=" + changedFiles);
    }
}
