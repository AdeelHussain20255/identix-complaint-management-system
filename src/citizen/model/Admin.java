package citizen.model;

import java.io.Serializable;

public class Admin implements Serializable {
    private static final long serialVersionUID = 2L;

    public static final String ROLE_SUPER = "SUPER_ADMIN";
    public static final String ROLE_DEPT  = "DEPT_OFFICER";

    private int     id;
    private String  username;
    private String  passwordHash;
    private String  salt;
    private String  fullName;
    private String  email;
    private String  role = ROLE_DEPT;
    private Integer deptId;          // null for SUPER_ADMIN
    private String  deptName;
    private boolean active = true;

    public Admin() {}

    public int     getId()                   { return id; }
    public void    setId(int v)              { this.id = v; }
    public String  getUsername()             { return username; }
    public void    setUsername(String v)     { this.username = v; }
    public String  getPasswordHash()         { return passwordHash; }
    public void    setPasswordHash(String v) { this.passwordHash = v; }
    public String  getSalt()                 { return salt; }
    public void    setSalt(String v)         { this.salt = v; }
    public String  getFullName()             { return fullName; }
    public void    setFullName(String v)     { this.fullName = v; }
    public String  getEmail()                { return email; }
    public void    setEmail(String v)        { this.email = v; }
    public String  getRole()                 { return role; }
    public void    setRole(String v)         { this.role = v; }
    public Integer getDeptId()               { return deptId; }
    public void    setDeptId(Integer v)      { this.deptId = v; }
    public String  getDeptName()             { return deptName; }
    public void    setDeptName(String v)     { this.deptName = v; }
    public boolean isActive()                { return active; }
    public void    setActive(boolean v)      { this.active = v; }

    public boolean isSuperAdmin() { return ROLE_SUPER.equals(role); }

    /** Text shown in window titles / headers. */
    public String getRoleLabel() {
        return isSuperAdmin() ? "Super Admin" : "Officer – " + (deptName != null ? deptName : "?");
    }
}
