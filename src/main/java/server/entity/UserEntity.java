package server.entity;

import jakarta.persistence.*;

/**
 * Unified user entity for both employees and customers.
 */
@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private String role;     // CUSTOMER, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    @Column
    private String phone;

    @Column(name = "employee_id")
    private String employeeId;   // null for customers

    public UserEntity() {}

    // ── getters ──
    public Integer getId()        { return id; }
    public String getUsername()   { return username; }
    public String getEmail()     { return email; }
    public String getPassword()  { return password; }
    public String getRole()      { return role; }
    public String getFirstName() { return firstName; }
    public String getLastName()  { return lastName; }
    public String getPhone()     { return phone; }
    public String getEmployeeId(){ return employeeId; }

    // ── setters ──
    public void setId(Integer id)              { this.id = id; }
    public void setUsername(String username)    { this.username = username; }
    public void setEmail(String email)         { this.email = email; }
    public void setPassword(String password)   { this.password = password; }
    public void setRole(String role)           { this.role = role; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public void setLastName(String lastName)   { this.lastName = lastName; }
    public void setPhone(String phone)         { this.phone = phone; }
    public void setEmployeeId(String eid)      { this.employeeId = eid; }
}
