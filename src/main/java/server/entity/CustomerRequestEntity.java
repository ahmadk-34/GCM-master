package server.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Customer service request (question or complaint).
 */
@Entity
@Table(name = "customer_requests")
public class CustomerRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private CustomerEntity customer;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(nullable = false)
    private String status = "OPEN"; // OPEN, BOT_REPLIED, IN_PROGRESS, CLOSED

    @Column(columnDefinition = "TEXT")
    private String response;         // human response

    @Column(name = "bot_response", columnDefinition = "TEXT")
    private String botResponse;      // automatic bot response

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_employee_id")
    private UserEntity assignedEmployee;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public CustomerRequestEntity() {}

    // ── getters ──
    public Integer getId()                     { return id; }
    public CustomerEntity getCustomer()        { return customer; }
    public String getSubject()                 { return subject; }
    public String getMessage()                 { return message; }
    public String getStatus()                  { return status; }
    public String getResponse()                { return response; }
    public String getBotResponse()             { return botResponse; }
    public UserEntity getAssignedEmployee()    { return assignedEmployee; }
    public LocalDateTime getCreatedAt()        { return createdAt; }
    public LocalDateTime getUpdatedAt()        { return updatedAt; }

    // ── setters ──
    public void setId(Integer id)                               { this.id = id; }
    public void setCustomer(CustomerEntity customer)            { this.customer = customer; }
    public void setSubject(String subject)                      { this.subject = subject; }
    public void setMessage(String message)                      { this.message = message; }
    public void setStatus(String status)                        { this.status = status; }
    public void setResponse(String response)                    { this.response = response; }
    public void setBotResponse(String botResponse)              { this.botResponse = botResponse; }
    public void setAssignedEmployee(UserEntity assignedEmployee){ this.assignedEmployee = assignedEmployee; }
    public void setCreatedAt(LocalDateTime createdAt)           { this.createdAt = createdAt; }
    public void setUpdatedAt(LocalDateTime updatedAt)           { this.updatedAt = updatedAt; }
}
