
import org.antlr.v4.runtime.tree.*;

public class CMinusVisitorImpl extends CMinusBaseVisitor<Void> {

    @Override
    public Void visitProgram(CMinusParser.ProgramContext ctx) {
        System.out.println("[Visitor] Processing program");
        return visitChildren(ctx);
    }

    @Override
    public Void visitVarDeclaration(CMinusParser.VarDeclarationContext ctx) {
        System.out.println(
                "[Visitor] Processing variable declaration: " + ctx.ID().getText()
        );
        return visitChildren(ctx);
    }

    @Override
    public Void visitFunDeclaration(CMinusParser.FunDeclarationContext ctx) {
        System.out.println(
                "[Visitor] Processing function: " + ctx.ID().getText()
        );
        return visitChildren(ctx);
    }

    @Override
    public Void visitCompoundStmt(CMinusParser.CompoundStmtContext ctx) {
        System.out.println("[Visitor] Processing compound statement");
        return visitChildren(ctx);
    }

    @Override
    public Void visitSelectionStmt(CMinusParser.SelectionStmtContext ctx) {
        System.out.println("[Visitor] Processing if statement");
        return visitChildren(ctx);
    }

    @Override
    public Void visitIterationStmt(CMinusParser.IterationStmtContext ctx) {
        System.out.println("[Visitor] Processing while statement");
        return visitChildren(ctx);
    }

    @Override
    public Void visitReturnStmt(CMinusParser.ReturnStmtContext ctx) {
        System.out.println("[Visitor] Processing return statement");
        return visitChildren(ctx);
    }
}
