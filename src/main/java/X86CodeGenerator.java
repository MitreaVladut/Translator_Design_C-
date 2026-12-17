import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates 32-bit x86 (NASM-style) assembly code from the C-Minus AST.
 */
public class X86CodeGenerator {

    private static class VarLocation {
        final boolean isGlobal;
        final int offset; // EBP offset for locals/params; 0 for globals

        VarLocation(boolean isGlobal, int offset) {
            this.isGlobal = isGlobal;
            this.offset = offset;
        }

        String address() {
            if (isGlobal) {
                return null; // handled by variable name
            }
            return offset < 0 ? "[ebp" + offset + "]" : "[ebp+" + offset + "]";
        }
    }

    private final StringBuilder asm = new StringBuilder();
    private final Deque<Map<String, VarLocation>> scopes = new ArrayDeque<>();
    private int currentStackOffset = 0;
    private int labelCounter = 0;

    private String newLabel(String prefix) {
        return prefix + "_" + (labelCounter++);
    }

    private void emit(String instruction) {
        asm.append("    ").append(instruction).append("\n");
    }

    private void emitLabel(String label) {
        asm.append(label).append(":\n");
    }

    private void enterScope() {
        scopes.push(new HashMap<>());
    }

    private void exitScope() {
        scopes.pop();
    }

    private void defineVar(String name, VarLocation loc) {
        scopes.peek().put(name, loc);
    }

    private VarLocation lookupVar(String name) {
        for (Map<String, VarLocation> scope : scopes) {
            VarLocation loc = scope.get(name);
            if (loc != null) {
                return loc;
            }
        }
        return null;
    }

    public String generate(ASTNode root) {
        asm.setLength(0);
        scopes.clear();
        labelCounter = 0;

        if (root == null) {
            return "";
        }

        enterScope(); // global scope

        List<ASTNode> globalVars = new ArrayList<>();
        List<ASTNode> functions = new ArrayList<>();
        for (ASTNode decl : root.getChildren()) {
            if (decl.getLabel().startsWith("VarDecl: ")) {
                globalVars.add(decl);
            } else if (decl.getLabel().startsWith("FunDecl: ")) {
                functions.add(decl);
            }
        }

        if (!globalVars.isEmpty()) {
            asm.append("section .bss\n");
            for (ASTNode varDecl : globalVars) {
                String[] info = parseDecl(varDecl.getLabel(), "VarDecl: ");
                String name = info[0];
                int size = info[1] != null ? Integer.parseInt(info[1]) : 1;
                defineVar(name, new VarLocation(true, 0));
                asm.append("    ").append(name).append(" resd ").append(size).append("\n");
            }
            asm.append("\n");
        }

        asm.append("section .text\n");
        asm.append("    global main\n\n");

        for (ASTNode fn : functions) {
            visitFunDecl(fn);
        }

        exitScope();
        return asm.toString();
    }

    private String[] parseDecl(String label, String prefix) {
        String rest = label.substring(prefix.length()); // "<type> <name>" or "<type> <name>[N]"
        String namePart = rest.split(" ", 2)[1];
        if (namePart.contains("[")) {
            int idx = namePart.indexOf('[');
            String name = namePart.substring(0, idx);
            String size = namePart.substring(idx + 1, namePart.indexOf(']'));
            return new String[]{name, size.isEmpty() ? "1" : size};
        }
        return new String[]{namePart, null};
    }

    private void visitFunDecl(ASTNode node) {
        String rest = node.getLabel().substring("FunDecl: ".length());
        String funcName = rest.split(" ", 2)[1];
        String labelName = "main".equals(funcName) ? "main" : "_" + funcName;

        emitLabel(labelName);
        emit("push ebp");
        emit("mov ebp, esp");

        enterScope();
        // Parameters sit at [ebp+8], [ebp+12], ...
        currentStackOffset = 4;
        ASTNode paramsNode = node.getChildren().get(0);
        for (ASTNode param : paramsNode.getChildren()) {
            if (!"void".equals(param.getLabel())) {
                String paramName = parseDecl(param.getLabel(), "Param: ")[0];
                currentStackOffset += 4;
                defineVar(paramName, new VarLocation(false, currentStackOffset));
            }
        }

        currentStackOffset = 0;
        visitBlock(node.getChildren().get(1), false);

        emit("mov esp, ebp");
        emit("pop ebp");
        emit("ret");
        asm.append("\n");

        exitScope();
    }

    private void visitBlock(ASTNode block, boolean createScope) {
        if (createScope) {
            enterScope();
        }

        int localBytes = 0;
        List<ASTNode> statements = new ArrayList<>();
        for (ASTNode child : block.getChildren()) {
            if (child.getLabel().startsWith("VarDecl: ")) {
                String[] info = parseDecl(child.getLabel(), "VarDecl: ");
                String name = info[0];
                int count = info[1] != null ? Integer.parseInt(info[1]) : 1;
                currentStackOffset -= count * 4;
                localBytes += count * 4;
                defineVar(name, new VarLocation(false, currentStackOffset));
            } else {
                statements.add(child);
            }
        }

        if (localBytes > 0) {
            emit("sub esp, " + localBytes);
        }

        for (ASTNode stmt : statements) {
            visitStatement(stmt);
        }

        if (createScope) {
            exitScope();
        }
    }

    private void visitStatement(ASTNode node) {
        String label = node.getLabel();
        if ("Block".equals(label)) {
            visitBlock(node, true);
        } else if ("If".equals(label)) {
            String labelElse = newLabel(".L_else");
            String labelEnd = newLabel(".L_end");

            visitExpression(node.getChildren().get(0));
            emit("cmp eax, 0");
            emit("je " + labelElse);

            visitStatement(node.getChildren().get(1));
            emit("jmp " + labelEnd);

            emitLabel(labelElse);
            if (node.getChildren().size() > 2) {
                visitStatement(node.getChildren().get(2));
            }
            emitLabel(labelEnd);
        } else if ("While".equals(label)) {
            String labelStart = newLabel(".L_start");
            String labelEnd = newLabel(".L_end");

            emitLabel(labelStart);
            visitExpression(node.getChildren().get(0));
            emit("cmp eax, 0");
            emit("je " + labelEnd);

            visitStatement(node.getChildren().get(1));
            emit("jmp " + labelStart);
            emitLabel(labelEnd);
        } else if ("Return".equals(label)) {
            if (!node.getChildren().isEmpty()) {
                visitExpression(node.getChildren().get(0));
            }
            emit("mov esp, ebp");
            emit("pop ebp");
            emit("ret");
        } else if (!"EmptyStmt".equals(label)) {
            visitExpression(node);
        }
    }

    private void visitExpression(ASTNode node) {
        String label = node.getLabel();

        if ("Assign (=)".equals(label)) {
            ASTNode lhs = node.getChildren().get(0);
            ASTNode rhs = node.getChildren().get(1);
            visitExpression(rhs);

            String lhsLabel = lhs.getLabel();
            if (lhsLabel.startsWith("Var: ")) {
                String name = lhsLabel.substring("Var: ".length());
                VarLocation loc = lookupVar(name);
                if (loc == null) {
                    emit("; Error: undeclared variable " + name);
                } else if (loc.isGlobal) {
                    emit("mov [" + name + "], eax");
                } else {
                    emit("mov " + loc.address() + ", eax");
                }
            } else if (lhsLabel.startsWith("ArrayAccess: ")) {
                String name = lhsLabel.substring("ArrayAccess: ".length());
                emit("push eax"); // save RHS value
                visitExpression(lhs.getChildren().get(0)); // index in EAX
                emit("mov ecx, eax");
                emit("pop eax");
                VarLocation loc = lookupVar(name);
                if (loc == null) {
                    emit("; Error: undeclared array " + name);
                } else if (loc.isGlobal) {
                    emit("mov [" + name + " + ecx * 4], eax");
                } else {
                    emit("mov [ebp + ecx * 4 + " + loc.offset + "], eax");
                }
            }
            return;
        }

        if (label.startsWith("BinaryOp ")) {
            String op = label.substring("BinaryOp (".length(), label.length() - 1);
            visitExpression(node.getChildren().get(0));
            emit("push eax");
            visitExpression(node.getChildren().get(1));
            emit("pop ebx"); // left in EBX, right in EAX

            switch (op) {
                case "+":
                    emit("add eax, ebx");
                    break;
                case "-":
                    emit("sub ebx, eax");
                    emit("mov eax, ebx");
                    break;
                case "*":
                    emit("imul ebx");
                    break;
                case "/":
                    emit("xchg eax, ebx");
                    emit("cdq");
                    emit("idiv ebx");
                    break;
                case "<":
                    emit("cmp ebx, eax");
                    emit("setl al");
                    emit("movzx eax, al");
                    break;
                case "<=":
                    emit("cmp ebx, eax");
                    emit("setle al");
                    emit("movzx eax, al");
                    break;
                case ">":
                    emit("cmp ebx, eax");
                    emit("setg al");
                    emit("movzx eax, al");
                    break;
                case ">=":
                    emit("cmp ebx, eax");
                    emit("setge al");
                    emit("movzx eax, al");
                    break;
                case "==":
                    emit("cmp ebx, eax");
                    emit("sete al");
                    emit("movzx eax, al");
                    break;
                case "!=":
                    emit("cmp ebx, eax");
                    emit("setne al");
                    emit("movzx eax, al");
                    break;
            }
            return;
        }

        if (label.startsWith("IntLiteral: ")) {
            emit("mov eax, " + label.substring("IntLiteral: ".length()));
            return;
        }

        if (label.startsWith("Var: ")) {
            String name = label.substring("Var: ".length());
            VarLocation loc = lookupVar(name);
            if (loc == null) {
                emit("; Error: undeclared variable " + name);
            } else if (loc.isGlobal) {
                emit("mov eax, [" + name + "]");
            } else {
                emit("mov eax, " + loc.address());
            }
            return;
        }

        if (label.startsWith("ArrayAccess: ")) {
            String name = label.substring("ArrayAccess: ".length());
            visitExpression(node.getChildren().get(0)); // index in EAX
            emit("mov ecx, eax");
            VarLocation loc = lookupVar(name);
            if (loc == null) {
                emit("; Error: undeclared array " + name);
            } else if (loc.isGlobal) {
                emit("mov eax, [" + name + " + ecx * 4]");
            } else {
                emit("mov eax, [ebp + ecx * 4 + " + loc.offset + "]");
            }
            return;
        }

        if (label.startsWith("Call: ")) {
            String name = label.substring("Call: ".length());
            List<ASTNode> args = node.getChildren();
            for (int i = args.size() - 1; i >= 0; i--) {
                visitExpression(args.get(i));
                emit("push eax");
            }
            String target = "main".equals(name) ? "main" : "_" + name;
            emit("call " + target);
            if (!args.isEmpty()) {
                emit("add esp, " + (args.size() * 4));
            }
        }
    }
}
