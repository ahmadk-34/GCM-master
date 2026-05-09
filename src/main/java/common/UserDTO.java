package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * DTO for user data (employees and customers).
 */
public class UserDTO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int id;
    private String username;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String role;
    private String employeeId;  // null for customers

    public UserDTO() {}

    public UserDTO(int id, String username, String firstName, String lastName,
                   String email, String phone, String role, String employeeId) {
        this.id = id;
        this.username = username;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.employeeId = employeeId;
    }

    public int getId()              { return id; }
    public String getUsername()     { return username; }
    public String getFirstName()   { return firstName; }
    public String getLastName()    { return lastName; }
    public String getEmail()       { return email; }
    public String getPhone()       { return phone; }
    public String getRole()        { return role; }
    public String getEmployeeId()  { return employeeId; }

    public void setId(int id)                      { this.id = id; }
    public void setUsername(String username)        { this.username = username; }
    public void setFirstName(String firstName)     { this.firstName = firstName; }
    public void setLastName(String lastName)        { this.lastName = lastName; }
    public void setEmail(String email)             { this.email = email; }
    public void setPhone(String phone)             { this.phone = phone; }
    public void setRole(String role)               { this.role = role; }
    public void setEmployeeId(String employeeId)   { this.employeeId = employeeId; }

    public String getFullName() { return firstName + " " + lastName; }
}
