package common;

import java.io.Serial;
import java.io.Serializable;
import java.util.Comparator;

/**
 * DTO for customer service requests (questions/complaints).
 */
public class CustomerRequestDTO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int id;
    private int customerId;
    private String customerName;
    private String subject;
    private String message;
    private String status;       // "OPEN", "BOT_REPLIED", "IN_PROGRESS", "CLOSED"
    private String response;
    private String botResponse;
    private Integer assignedEmployeeId;
    private String createdAt;
    private String updatedAt;

    public CustomerRequestDTO() {}

    public CustomerRequestDTO(int id, int customerId, String customerName,
                              String subject, String message, String status,
                              String response, String botResponse,
                              Integer assignedEmployeeId,
                              String createdAt, String updatedAt) {
        this.id = id;
        this.customerId = customerId;
        this.customerName = customerName;
        this.subject = subject;
        this.message = message;
        this.status = status;
        this.response = response;
        this.botResponse = botResponse;
        this.assignedEmployeeId = assignedEmployeeId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public int getId()                        { return id; }
    public int getCustomerId()                { return customerId; }
    public String getCustomerName()           { return customerName; }
    public String getSubject()                { return subject; }
    public String getMessage()                { return message; }
    public String getStatus()                 { return status; }
    public String getResponse()               { return response; }
    public String getBotResponse()            { return botResponse; }
    public Integer getAssignedEmployeeId()    { return assignedEmployeeId; }
    public String getCreatedAt()              { return createdAt; }
    public String getUpdatedAt()              { return updatedAt; }

    public void setId(int id)                              { this.id = id; }
    public void setCustomerId(int customerId)              { this.customerId = customerId; }
    public void setCustomerName(String customerName)       { this.customerName = customerName; }
    public void setSubject(String subject)                 { this.subject = subject; }
    public void setMessage(String message)                 { this.message = message; }
    public void setStatus(String status)                   { this.status = status; }
    public void setResponse(String response)               { this.response = response; }
    public void setBotResponse(String botResponse)         { this.botResponse = botResponse; }
    public void setAssignedEmployeeId(Integer id2)         { this.assignedEmployeeId = id2; }
    public void setCreatedAt(String createdAt)             { this.createdAt = createdAt; }
    public void setUpdatedAt(String updatedAt)             { this.updatedAt = updatedAt; }

    /**
     * Sort key for inbox / “My requests”: {@code OPEN} first, then {@code IN_PROGRESS},
     * then {@code BOT_REPLIED} / other, then {@code CLOSED}; newest {@code createdAt} within each group.
     */
    public static Comparator<CustomerRequestDTO> openFirstNewestFirstComparator() {
        Comparator<String> byCreatedDesc = Comparator.nullsLast(Comparator.reverseOrder());
        return Comparator
                .comparingInt(CustomerRequestDTO::inboxSortRank)
                .thenComparing(CustomerRequestDTO::getCreatedAt, byCreatedDesc);
    }

    /** Lower rank = shown earlier in inbox lists. */
    private static int inboxSortRank(CustomerRequestDTO r) {
        if (r == null) return 99;
        return switch (r.getStatus() == null ? "" : r.getStatus()) {
            case "OPEN" -> 0;
            case "IN_PROGRESS" -> 1;
            case "BOT_REPLIED" -> 2;
            case "CLOSED" -> 3;
            default -> 4;
        };
    }
}
