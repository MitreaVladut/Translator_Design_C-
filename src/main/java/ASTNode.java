import java.util.ArrayList;
import java.util.List;

/**
 * Represents a node in the Abstract Syntax Tree (AST) for C-Minus.
 */
public class ASTNode {
    private final String label;
    private final List<ASTNode> children = new ArrayList<>();

    public ASTNode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public List<ASTNode> getChildren() {
        return children;
    }

    public void addChild(ASTNode child) {
        if (child != null) {
            children.add(child);
        }
    }

    public void print() {
        print("");
    }

    private void print(String indent) {
        System.out.println(indent + label);
        for (ASTNode child : children) {
            child.print(indent + "  ");
        }
    }
}
