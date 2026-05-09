package server.control;

import common.BotChatResponse;
import common.CustomerRequestDTO;
import common.ServiceRequestResult;
import server.CustomerRequestRepository;
import server.CustomerSupportBot;
import server.SupportKnowledge;

import java.util.List;

/**
 * Support tickets: combines {@link SupportKnowledge} (catalog-grounded snippets) and {@link CustomerSupportBot}
 * for conversational replies; persists threads in {@link CustomerRequestRepository} for staff inbox handling.
 */
public class CustomerServiceController {

    private final CustomerRequestRepository repo = new CustomerRequestRepository();

    public BotChatResponse chat(int userId, String message, String lastTopic) {
        String catalog = SupportKnowledge.lookup("", message == null ? "" : message);
        BotChatResponse reply = catalog != null
                ? new BotChatResponse(catalog, CustomerSupportBot.topicHintFromRaw(message), false)
                : CustomerSupportBot.evaluateChat(message, lastTopic);
        String cleanMsg = message == null ? "" : message.trim();
        String cleanReply = reply.getReply() == null ? "" : reply.getReply().trim();
        if (!cleanMsg.isEmpty()) {
            if (reply.isSuggestHuman()) {
                repo.submitRequest(
                        userId,
                        "Auto-escalated from chatbot",
                        cleanMsg,
                        cleanReply,
                        "OPEN"
                );
            } else {
                repo.submitRequest(
                        userId,
                        "Bot answered from chatbot",
                        cleanMsg,
                        cleanReply,
                        "CLOSED"
                );
            }
        }
        return reply;
    }

    public ServiceRequestResult submitCustomerRequest(int userId, String subject, String message) {
        return repo.submitRequestWithResult(userId, subject, message);
    }

    public List<CustomerRequestDTO> getMyRequests(int userId) {
        return repo.getByCustomer(userId);
    }

    public List<CustomerRequestDTO> getAllRequests() {
        return repo.getAll();
    }

    public void respondToRequest(int requestId, String response, int employeeId) {
        repo.respondToRequest(requestId, response, employeeId);
    }

    public long countOpenRequests() {
        return repo.countOpenRequests();
    }
}
