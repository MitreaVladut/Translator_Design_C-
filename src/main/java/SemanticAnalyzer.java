import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Performs semantic analysis on the C-Minus AST:
 * - Symbol table with nested scopes
 * - Declaration & redeclaration checks
 * - Type checking for expressions, assignments, conditions, calls, and returns
 */
public class SemanticAnalyzer {

    private static class Symbol {
        final String name;
        final String type; // "int" or "void"
        final boolean isArray;
        final boolean isFunction;
        final List<Symbol> params;

        Symbol(String name, String type, boolean isArray) {
            this.name = name;
            this.type = type;
            this.isArray = isArray;
            this.isFunction = false;
            this.params = null;
        }

        Symbol(String name, String returnType, List<Symbol> params) {
            this.name = name;
            this.type = returnType;
            this.isArray = false;
            this.isFunction = true;
            this.params = params;
        }
    }

    private final Deque<Map<String, Symbol>> scopes = new ArrayDeque<>();
    private final List<String> errors = new ArrayList<>();
    private String currentFunctionReturnType = null;
    private String currentFunctionName = null;

    public List<String> analyze(ASTNode root) {
        errors.clear();
        scopes.clear();

        // Global scope
        enterScope();

        // define(new Symbol("input", "int", List.of()));
        // define(new Symbol("output", "void", List.of(new Symbol("x", "int", false))));

        if (root != null) {
            visitProgram(root);
        }

        Symbol mainSym = lookup("main");
        if (mainSym == null || !mainSym.isFunction || !"void".equals(mainSym.type) || !mainSym.params.isEmpty()) {
            errors.add("Semantic error: program must define 'void main(void)'.");
        }

        exitScope();
        return errors;
    }

    private void enterScope() {
        scopes.push(new HashMap<>());
    }

    private void exitScope() {
        scopes.pop();
    }

    private boolean define(Symbol symbol) {
        Map<String, Symbol> current = scopes.peek();
        if (current.containsKey(symbol.name)) {
            return false;
        }
        current.put(symbol.name, symbol);
        return true;
    }

    private Symbol lookup(String name) {
        for (Map<String, Symbol> scope : scopes) {
            Symbol sym = scope.get(name);
            if (sym != null) {
                return sym;
            }
        }
        return null;
    }

    private void visitProgram(ASTNode program) {
        for (ASTNode decl : program.getChildren()) {
            String label = decl.getLabel();
            if (label.startsWith("VarDecl: ")) {
                visitVarDecl(decl);
            } else if (label.startsWith("FunDecl: ")) {
                visitFunDecl(decl);
            }
        }
    }

    private Symbol parseVarDecl(String prefix, String label) {
        String rest = label.substring(prefix.length()); // "<type> <name>" or "<type> <name>[...]"
        String[] parts = rest.split(" ", 2);
        String type = parts[0];
        String namePart = parts[1];
        boolean isArray = namePart.contains("[");
        String name = isArray ? namePart.substring(0, namePart.indexOf('[')) : namePart;
        return new Symbol(name, type, isArray);
    }

    private void visitVarDecl(ASTNode node) {
        Symbol sym = parseVarDecl("VarDecl: ", node.getLabel());
        if ("void".equals(sym.type)) {
            errors.add("Semantic error: variable '" + sym.name + "' cannot have type 'void'.");
        }
        if (!define(sym)) {
            errors.add("Semantic error: redeclaration of variable '" + sym.name + "' in the same scope.");
        }
    }

    private void visitFunDecl(ASTNode node) {
        String rest = node.getLabel().substring("FunDecl: ".length());
        String[] parts = rest.split(" ", 2);
        String returnType = parts[0];
        String name = parts[1];

        ASTNode paramsNode = node.getChildren().get(0);
        List<Symbol> paramSymbols = new ArrayList<>();
        for (ASTNode paramChild : paramsNode.getChildren()) {
            String pLabel = paramChild.getLabel();
            if ("void".equals(pLabel)) {
                continue;
            }
            Symbol pSym = parseVarDecl("Param: ", pLabel);
            if ("void".equals(pSym.type)) {
                errors.add("Semantic error: parameter '" + pSym.name + "' in function '" + name + "' cannot have type 'void'.");
            }
            paramSymbols.add(pSym);
        }

        Symbol fnSymbol = new Symbol(name, returnType, paramSymbols);
        if (!define(fnSymbol)) {
            errors.add("Semantic error: redeclaration of function '" + name + "'.");
        }

        currentFunctionReturnType = returnType;
        currentFunctionName = name;
        enterScope();
        for (Symbol p : paramSymbols) {
            if (!define(p)) {
                errors.add("Semantic error: duplicate parameter '" + p.name + "' in function '" + name + "'.");
            }
        }
        visitBlock(node.getChildren().get(1), false);
        exitScope();
        currentFunctionReturnType = null;
        currentFunctionName = null;
    }

    private void visitBlock(ASTNode block, boolean createScope) {
        if (createScope) {
            enterScope();
        }
        for (ASTNode child : block.getChildren()) {
            visitStatement(child);
        }
        if (createScope) {
            exitScope();
        }
    }

    private void visitStatement(ASTNode node) {
        String label = node.getLabel();
        if (label.startsWith("VarDecl: ")) {
            visitVarDecl(node);
        } else if ("Block".equals(label)) {
            visitBlock(node, true);
        } else if ("If".equals(label)) {
            String condType = visitExpression(node.getChildren().get(0));
            if (!"int".equals(condType)) {
                errors.add("Semantic error: 'if' condition must evaluate to 'int'.");
            }
            visitStatement(node.getChildren().get(1));
            if (node.getChildren().size() > 2) {
                visitStatement(node.getChildren().get(2));
            }
        } else if ("While".equals(label)) {
            String condType = visitExpression(node.getChildren().get(0));
            if (!"int".equals(condType)) {
                errors.add("Semantic error: 'while' condition must evaluate to 'int'.");
            }
            visitStatement(node.getChildren().get(1));
        } else if ("Return".equals(label)) {
            boolean hasExpr = !node.getChildren().isEmpty();
            if ("void".equals(currentFunctionReturnType) && hasExpr) {
                errors.add("Semantic error: void function '" + currentFunctionName + "' should not return a value.");
            } else if ("int".equals(currentFunctionReturnType)) {
                if (!hasExpr) {
                    errors.add("Semantic error: function '" + currentFunctionName + "' must return an 'int' value.");
                } else {
                    String retType = visitExpression(node.getChildren().get(0));
                    if (!"int".equals(retType)) {
                        errors.add("Semantic error: return expression in '" + currentFunctionName + "' must be 'int'.");
                    }
                }
            }
        } else if (!"EmptyStmt".equals(label)) {
            visitExpression(node);
        }
    }

    private String visitExpression(ASTNode node) {
        String label = node.getLabel();

        if ("Assign (=)".equals(label)) {
            ASTNode lhs = node.getChildren().get(0);
            ASTNode rhs = node.getChildren().get(1);
            String lhsType = visitLValue(lhs);
            String rhsType = visitExpression(rhs);
            if (!"int".equals(lhsType) || !"int".equals(rhsType)) {
                errors.add("Semantic error: assignment requires 'int' operands.");
                return "error";
            }
            return "int";
        }

        if (label.startsWith("BinaryOp ")) {
            String leftType = visitExpression(node.getChildren().get(0));
            String rightType = visitExpression(node.getChildren().get(1));
            if (!"int".equals(leftType) || !"int".equals(rightType)) {
                errors.add("Semantic error: operator '" + label + "' requires 'int' operands.");
                return "error";
            }
            return "int";
        }

        if (label.startsWith("Call: ")) {
            return visitCall(node);
        }

        if (label.startsWith("Var: ")) {
            String name = label.substring("Var: ".length());
            Symbol sym = lookup(name);
            if (sym == null) {
                errors.add("Semantic error: undeclared variable '" + name + "'.");
                return "error";
            }
            if (sym.isFunction) {
                errors.add("Semantic error: '" + name + "' is a function, not a variable.");
                return "error";
            }
            return sym.isArray ? "int[]" : sym.type;
        }

        if (label.startsWith("ArrayAccess: ")) {
            return visitArrayAccess(node);
        }

        if (label.startsWith("IntLiteral: ")) {
            return "int";
        }

        return "error";
    }

    private String visitLValue(ASTNode lhs) {
        String label = lhs.getLabel();
        if (label.startsWith("Var: ")) {
            String name = label.substring("Var: ".length());
            Symbol sym = lookup(name);
            if (sym == null) {
                errors.add("Semantic error: undeclared variable '" + name + "'.");
                return "error";
            }
            if (sym.isFunction) {
                errors.add("Semantic error: cannot assign to function '" + name + "'.");
                return "error";
            }
            if (sym.isArray) {
                errors.add("Semantic error: cannot assign directly to array '" + name + "'.");
                return "error";
            }
            return sym.type;
        }
        if (label.startsWith("ArrayAccess: ")) {
            return visitArrayAccess(lhs);
        }
        return "error";
    }

    private String visitArrayAccess(ASTNode node) {
        String name = node.getLabel().substring("ArrayAccess: ".length());
        Symbol sym = lookup(name);
        if (sym == null) {
            errors.add("Semantic error: undeclared array '" + name + "'.");
            return "error";
        }
        if (sym.isFunction || !sym.isArray) {
            errors.add("Semantic error: '" + name + "' is not an array.");
            return "error";
        }
        String indexType = visitExpression(node.getChildren().get(0));
        if (!"int".equals(indexType)) {
            errors.add("Semantic error: array index for '" + name + "' must be 'int'.");
        }
        return sym.type;
    }

    private String visitCall(ASTNode node) {
        String name = node.getLabel().substring("Call: ".length());
        Symbol sym = lookup(name);
        if (sym == null) {
            errors.add("Semantic error: undeclared function '" + name + "'.");
            return "error";
        }
        if (!sym.isFunction) {
            errors.add("Semantic error: '" + name + "' is not a function.");
            return "error";
        }

        List<ASTNode> args = node.getChildren();
        if (args.size() != sym.params.size()) {
            errors.add("Semantic error: function '" + name + "' expects "
                    + sym.params.size() + " argument(s), got " + args.size() + ".");
        } else {
            for (int i = 0; i < args.size(); i++) {
                String expected = sym.params.get(i).isArray ? "int[]" : sym.params.get(i).type;
                String actual = visitExpression(args.get(i));
                if (!expected.equals(actual) && !"error".equals(actual)) {
                    errors.add("Semantic error: argument " + (i + 1) + " of '" + name
                            + "' expects '" + expected + "', got '" + actual + "'.");
                }
            }
        }
        return sym.type;
    }
}
