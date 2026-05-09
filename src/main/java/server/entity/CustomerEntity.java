package server.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

/**
 * Customer profile (linked to a User via one-to-one).
 */
@Entity
@Table(name = "customers")
public class CustomerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserEntity user;

    @Column(name = "payment_terms", columnDefinition = "TEXT")
    private String paymentTerms;

    @Column(name = "registration_date", nullable = false)
    private LocalDate registrationDate = LocalDate.now();

    public CustomerEntity() {}

    public Integer getId()              { return id; }
    public UserEntity getUser()         { return user; }
    public String getPaymentTerms()     { return paymentTerms; }
    public LocalDate getRegistrationDate() { return registrationDate; }

    public void setId(Integer id)                         { this.id = id; }
    public void setUser(UserEntity user)                  { this.user = user; }
    public void setPaymentTerms(String paymentTerms)      { this.paymentTerms = paymentTerms; }
    public void setRegistrationDate(LocalDate date)       { this.registrationDate = date; }
}
