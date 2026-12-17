
import org.antlr.v4.runtime.*;
import java.nio.file.*;
import org.antlr.v4.runtime.tree.ParseTreeWalker;

public class Main {

    public static void main(String[] args) throws Exception {

        String fileName;

        if (args.length > 0) {
            fileName = args[0];
        } else {
            System.out.println("Usage: java Main <file.cm>");
            return;
        }

        CharStream input = CharStreams.fromFileName(fileName);

        // Lexical analysis
        CMinusLexer lexer = new CMinusLexer(input);
        lexer.removeErrorListeners();
        lexer.addErrorListener(ConsoleErrorListener.INSTANCE);

        CommonTokenStream tokens = new CommonTokenStream(lexer);

        tokens.fill();

        /*Vocabulary vocabulary = lexer.getVocabulary();

        for (Token token : tokens.getTokens()) {
            System.out.printf(
                    "Type: %-20s Text: %-15s Line: %d Column: %d%n",
                    vocabulary.getSymbolicName(token.getType()),
                    token.getText(),
                    token.getLine(),
                    token.getCharPositionInLine()
            );
        }*/

        // Syntax analys    is
        CMinusParser parser = new CMinusParser(tokens);
        parser.removeErrorListeners();

        parser.addErrorListener(new BaseErrorListener() {
            @Override
            public void syntaxError(
                    Recognizer<?, ?> recognizer,
                    Object offendingSymbol,
                    int line,
                    int charPositionInLine,
                    String msg,
                    RecognitionException e) {

                System.err.println(
                        "Syntax error at line " + line +
                                ", column " + charPositionInLine +
                                ": " + msg
                );
            }
        });

        parser.setBuildParseTree(true);
        CMinusParser.ProgramContext tree = parser.program();


        if (parser.getNumberOfSyntaxErrors() == 0) {

            System.out.println("Parsing completed successfully!");

            // AST generation
            System.out.println("\n========== ABSTRACT SYNTAX TREE ==========");
            ASTBuilder astBuilder = new ASTBuilder();
            ASTNode ast = astBuilder.visit(tree);
            ast.print();

            // Semantic analysis
            System.out.println("\n========== SEMANTIC ANALYSIS ==========");
            SemanticAnalyzer semanticAnalyzer = new SemanticAnalyzer();
            java.util.List<String> semanticErrors = semanticAnalyzer.analyze(ast);
            if (semanticErrors.isEmpty()) {
                System.out.println("Semantic analysis passed with no errors.");

                // Code generation
                System.out.println("\n========== CODE GENERATION (x86) ==========");
                X86CodeGenerator codeGenerator = new X86CodeGenerator();
                System.out.println(codeGenerator.generate(ast));
            } else {
                for (String err : semanticErrors) {
                    System.err.println(err);
                }
            }

            /*// Visitor
            System.out.println("\n========== VISITOR ==========");
            CMinusVisitorImpl visitor = new CMinusVisitorImpl();
            visitor.visit(tree);

            // Listener
            System.out.println("\n========== LISTENER ==========");
            CMinusListenerImpl listener = new CMinusListenerImpl();
            ParseTreeWalker.DEFAULT.walk(listener, tree);*/

        } else {
            System.out.println("Parsing failed.");
        }

        System.out.println("Parse tree:");
        System.out.println(tree.toStringTree(parser));

        if (parser.getNumberOfSyntaxErrors() == 0) {
            System.out.println("Parsing completed successfully!");
        } else {
            System.out.println("Parsing failed.");
        }
    }
}
