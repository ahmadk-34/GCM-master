package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * DTO for customer information.
 */
public class Customer implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int id;
    private int userId;
    private String username;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String paymentTerms;
    private String registrationDate;

    public Customer() {}

    public Customer(int id, int userId, String username, String firstName,
                    String lastName, String email, String phone,
                    String paymentTerms, String registrationDate) {
        this.id = id;
        this.userId = userId;
        this.username = username;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.paymentTerms = paymentTerms;
        this.registrationDate = registrationDate;
    }

    public int getId()                  { return id; }
    public int getUserId()              { return userId; }
    public String getUsername()          { return username; }
    public String getFirstName()        { return firstName; }
    public String getLastName()         { return lastName; }
    public String getEmail()            { return email; }
    public String getPhone()            { return phone; }
    public String getPaymentTerms()     { return paymentTerms; }
    public String getRegistrationDate() { return registrationDate; }

    public void setId(int id)                           { this.id = id; }
    public void setUserId(int userId)                   { this.userId = userId; }
    public void setUsername(String username)             { this.username = username; }
    public void setFirstName(String firstName)          { this.firstName = firstName; }
    public void setLastName(String lastName)            { this.lastName = lastName; }
    public void setEmail(String email)                  { this.email = email; }
    public void setPhone(String phone)                  { this.phone = phone; }
    public void setPaymentTerms(String paymentTerms)    { this.paymentTerms = paymentTerms; }
    public void setRegistrationDate(String regDate)     { this.registrationDate = regDate; }
}
