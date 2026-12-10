package citizen.model;

import java.io.Serializable;
import java.time.LocalDate;

public class Citizen implements Serializable {
    private static final long serialVersionUID = 2L;

    private int       id;
    private String    cnic;
    private String    firstName;
    private String    lastName;
    private String    gender;
    private LocalDate dateOfBirth;
    private String    email;
    private String    phone;
    private String    address;
    private String    city;
    private String    province;
    private boolean   active;            // soft-delete flag (citizens.is_active)
    private String    passwordHash;      // SHA-256(salt + password)
    private String    salt;
    private String    registeredDate;

    public Citizen() { this.active = true; }

    // ── Getters / Setters ────────────────────────────────────────────────────
    public int       getId()              { return id; }
    public void      setId(int id)        { this.id = id; }
    public String    getCnic()            { return cnic; }
    public void      setCnic(String v)    { this.cnic = v; }
    public String    getFirstName()       { return firstName; }
    public void      setFirstName(String v){ this.firstName = v; }
    public String    getLastName()        { return lastName; }
    public void      setLastName(String v){ this.lastName = v; }
    public String    getFullName()        { return firstName + " " + lastName; }
    public String    getGender()          { return gender; }
    public void      setGender(String v)  { this.gender = v; }
    public LocalDate getDateOfBirth()     { return dateOfBirth; }
    public void      setDateOfBirth(LocalDate v){ this.dateOfBirth = v; }
    public int       getAge() {
        if (dateOfBirth == null) return 0;
        return LocalDate.now().getYear() - dateOfBirth.getYear();
    }
    public String    getEmail()           { return email; }
    public void      setEmail(String v)   { this.email = v; }
    public String    getPhone()           { return phone; }
    public void      setPhone(String v)   { this.phone = v; }
    public String    getAddress()         { return address; }
    public void      setAddress(String v) { this.address = v; }
    public String    getCity()            { return city; }
    public void      setCity(String v)    { this.city = v; }
    public String    getProvince()        { return province; }
    public void      setProvince(String v){ this.province = v; }
    public boolean   isActive()           { return active; }
    public void      setActive(boolean v) { this.active = v; }
    public String    getPasswordHash()    { return passwordHash; }
    public void      setPasswordHash(String v){ this.passwordHash = v; }
    public String    getSalt()            { return salt; }
    public void      setSalt(String v)    { this.salt = v; }
    public String    getRegisteredDate()  { return registeredDate; }
    public void      setRegisteredDate(String v){ this.registeredDate = v; }

    @Override
    public String toString() {
        return "Citizen{id=" + id + ", cnic='" + cnic + "', name='" + getFullName() + "'}";
    }
}
