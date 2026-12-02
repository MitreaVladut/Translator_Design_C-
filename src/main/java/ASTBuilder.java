import java.util.List;

/**
 * Builds an Abstract Syntax Tree (AST) from the ANTLR4 parse tree.
 */
public class ASTBuilder extends CMinusBaseVisitor<ASTNode> {

    @Override
    public ASTNode visitProgram(CMinusParser.ProgramContext ctx) {
        ASTNode node = new ASTNode("Program");
        for (CMinusParser.DeclarationContext decl : ctx.declaration()) {
            node.addChild(visit(decl));
        }
        return node;
    }

    @Override
    public ASTNode visitVarDeclaration(CMinusParser.VarDeclarationContext ctx) {
        String type = ctx.typeSpecifier().getText();
        String name = ctx.ID().getText();
        String label = ctx.NUM() != null
                ? "VarDecl: " + type + " " + name + "[" + ctx.NUM().getText() + "]"
                : "VarDecl: " + type + " " + name;
        return new ASTNode(label);
    }

    @Override
    public ASTNode visitFunDeclaration(CMinusParser.FunDeclarationContext ctx) {
        String type = ctx.typeSpecifier().getText();
        String name = ctx.ID().getText();
        ASTNode node = new ASTNode("FunDecl: " + type + " " + name);
        node.addChild(visit(ctx.params()));
        node.addChild(visit(ctx.compoundStmt()));
        return node;
    }

    @Override
    public ASTNode visitParams(CMinusParser.ParamsContext ctx) {
        ASTNode node = new ASTNode("Params");
        if (ctx.paramList() != null) {
            for (CMinusParser.ParamContext param : ctx.paramList().param()) {
                node.addChild(visit(param));
            }
        } else {
            node.addChild(new ASTNode("void"));
        }
        return node;
    }

    @Override
    public ASTNode visitParam(CMinusParser.ParamContext ctx) {
        String type = ctx.typeSpecifier().getText();
        String name = ctx.ID().getText();
        String label = ctx.LBRACK() != null
                ? "Param: " + type + " " + name + "[]"
                : "Param: " + type + " " + name;
        return new ASTNode(label);
    }

    @Override
    public ASTNode visitCompoundStmt(CMinusParser.CompoundStmtContext ctx) {
        ASTNode node = new ASTNode("Block");
        for (CMinusParser.VarDeclarationContext local : ctx.localDeclarations().varDeclaration()) {
            node.addChild(visit(local));
        }
        for (CMinusParser.StatementContext stmt : ctx.statement()) {
            node.addChild(visit(stmt));
        }
        return node;
    }

    @Override
    public ASTNode visitExpressionStmt(CMinusParser.ExpressionStmtContext ctx) {
        if (ctx.expression() != null) {
            return visit(ctx.expression());
        }
        return new ASTNode("EmptyStmt");
    }

    @Override
    public ASTNode visitSelectionStmt(CMinusParser.SelectionStmtContext ctx) {
        ASTNode node = new ASTNode("If");
        node.addChild(visit(ctx.expression()));
        node.addChild(visit(ctx.statement(0)));
        if (ctx.ELSE() != null) {
            node.addChild(visit(ctx.statement(1)));
        }
        return node;
    }

    @Override
    public ASTNode visitIterationStmt(CMinusParser.IterationStmtContext ctx) {
        ASTNode node = new ASTNode("While");
        node.addChild(visit(ctx.expression()));
        node.addChild(visit(ctx.statement()));
        return node;
    }

    @Override
    public ASTNode visitReturnStmt(CMinusParser.ReturnStmtContext ctx) {
        ASTNode node = new ASTNode("Return");
        if (ctx.expression() != null) {
            node.addChild(visit(ctx.expression()));
        }
        return node;
    }

    @Override
    public ASTNode visitExpression(CMinusParser.ExpressionContext ctx) {
        if (ctx.ASSIGN() != null) {
            ASTNode node = new ASTNode("Assign (=)");
            node.addChild(visit(ctx.var()));
            node.addChild(visit(ctx.expression()));
            return node;
        }
        return visit(ctx.simpleExpression());
    }

    @Override
    public ASTNode visitVar(CMinusParser.VarContext ctx) {
        String name = ctx.ID().getText();
        if (ctx.expression() != null) {
            ASTNode node = new ASTNode("ArrayAccess: " + name);
            node.addChild(visit(ctx.expression()));
            return node;
        }
        return new ASTNode("Var: " + name);
    }

    @Override
    public ASTNode visitSimpleExpression(CMinusParser.SimpleExpressionContext ctx) {
        ASTNode left = visit(ctx.additiveExpression(0));
        if (ctx.relop() != null) {
            ASTNode node = new ASTNode("BinaryOp (" + ctx.relop().getText() + ")");
            node.addChild(left);
            node.addChild(visit(ctx.additiveExpression(1)));
            return node;
        }
        return left;
    }

    @Override
    public ASTNode visitAdditiveExpression(CMinusParser.AdditiveExpressionContext ctx) {
        List<CMinusParser.TermContext> terms = ctx.term();
        ASTNode current = visit(terms.get(0));
        for (int i = 1; i < terms.size(); i++) {
            ASTNode opNode = new ASTNode("BinaryOp (" + ctx.addop(i - 1).getText() + ")");
            opNode.addChild(current);
            opNode.addChild(visit(terms.get(i)));
            current = opNode;
        }
        return current;
    }

    @Override
    public ASTNode visitTerm(CMinusParser.TermContext ctx) {
        List<CMinusParser.FactorContext> factors = ctx.factor();
        ASTNode current = visit(factors.get(0));
        for (int i = 1; i < factors.size(); i++) {
            ASTNode opNode = new ASTNode("BinaryOp (" + ctx.mulop(i - 1).getText() + ")");
            opNode.addChild(current);
            opNode.addChild(visit(factors.get(i)));
            current = opNode;
        }
        return current;
    }

    @Override
    public ASTNode visitFactor(CMinusParser.FactorContext ctx) {
        if (ctx.expression() != null) {
            return visit(ctx.expression());
        }
        if (ctx.call() != null) {
            return visit(ctx.call());
        }
        if (ctx.var() != null) {
            return visit(ctx.var());
        }
        return new ASTNode("IntLiteral: " + ctx.NUM().getText());
    }

    @Override
    public ASTNode visitCall(CMinusParser.CallContext ctx) {
        ASTNode node = new ASTNode("Call: " + ctx.ID().getText());
        if (ctx.args() != null) {
            for (CMinusParser.ExpressionContext arg : ctx.args().expression()) {
                node.addChild(visit(arg));
            }
        }
        return node;
    }
}
