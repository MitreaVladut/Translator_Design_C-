
public class CMinusListenerImpl extends CMinusBaseListener {

    @Override
    public void enterProgram(CMinusParser.ProgramContext ctx) {
        System.out.println("[Listener] Entering program");
    }

    @Override
    public void exitProgram(CMinusParser.ProgramContext ctx) {
        System.out.println("[Listener] Exiting program");
    }

    @Override
    public void enterVarDeclaration(CMinusParser.VarDeclarationContext ctx) {
        System.out.println(
                "[Listener] Entering variable declaration: "
                        + ctx.ID().getText()
        );
    }

    @Override
    public void exitVarDeclaration(CMinusParser.VarDeclarationContext ctx) {
        System.out.println(
                "[Listener] Exiting variable declaration: "
                        + ctx.ID().getText()
        );
    }

    @Override
    public void enterFunDeclaration(CMinusParser.FunDeclarationContext ctx) {
        System.out.println(
                "[Listener] Entering function: "
                        + ctx.ID().getText()
        );
    }

    @Override
    public void exitFunDeclaration(CMinusParser.FunDeclarationContext ctx) {
        System.out.println(
                "[Listener] Exiting function: "
                        + ctx.ID().getText()
        );
    }

    @Override
    public void enterCompoundStmt(CMinusParser.CompoundStmtContext ctx) {
        System.out.println("[Listener] Entering compound statement");
    }

    @Override
    public void exitCompoundStmt(CMinusParser.CompoundStmtContext ctx) {
        System.out.println("[Listener] Exiting compound statement");
    }

    @Override
    public void enterSelectionStmt(CMinusParser.SelectionStmtContext ctx) {
        System.out.println("[Listener] Entering if statement");
    }

    @Override
    public void enterIterationStmt(CMinusParser.IterationStmtContext ctx) {
        System.out.println("[Listener] Entering while statement");
    }

    @Override
    public void enterReturnStmt(CMinusParser.ReturnStmtContext ctx) {
        System.out.println("[Listener] Processing return statement");
    }
}
