package citizen.model;

/** A complaint category together with the department that handles it. */
public class Category {
    private final int    id;
    private final String name;
    private final int    deptId;
    private final String deptName;

    public Category(int id, String name, int deptId, String deptName) {
        this.id = id; this.name = name; this.deptId = deptId; this.deptName = deptName;
    }
    public int    getId()       { return id; }
    public String getName()     { return name; }
    public int    getDeptId()   { return deptId; }
    public String getDeptName() { return deptName; }

    /** Used by JComboBox rendering. */
    @Override public String toString() { return name + "  (" + deptName + ")"; }
}
