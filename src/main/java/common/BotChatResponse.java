package common;

import java.io.Serial;
import java.io.Serializable;

/** Reply from the interactive support bot (chat widget). */
public class BotChatResponse implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String reply;
    /** Hint for the client to send on the next message for better follow-up answers. */
    private String topic;
    /** True when the bot suggests opening a human ticket. */
    private boolean suggestHuman;

    public BotChatResponse() {}

    public BotChatResponse(String reply, String topic, boolean suggestHuman) {
        this.reply = reply;
        this.topic = topic;
        this.suggestHuman = suggestHuman;
    }

    public String getReply() { return reply; }
    public void setReply(String reply) { this.reply = reply; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public boolean isSuggestHuman() { return suggestHuman; }
    public void setSuggestHuman(boolean suggestHuman) { this.suggestHuman = suggestHuman; }
}
