package dev.atok.server.messaging;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public final class MessagingRepositories {

    private MessagingRepositories() {
    }

    public interface ConversationRepository extends JpaRepository<Conversation, String> {

        Optional<Conversation> findByDirectKey(String directKey);

        @Query("select c from Conversation c join c.members m where m = :userId order by c.lastMessageAt desc")
        List<Conversation> findForMember(String userId, Pageable pageable);

        List<Conversation> findByStatus(Conversation.Status status);
    }

    public interface MessageRepository extends JpaRepository<Message, String> {

        Optional<Message> findBySenderIdAndClientMessageId(String senderId, String clientMessageId);

        @Query("select m from Message m where m.conversationId = :conversationId and m.createdAt > :after order by m.createdAt asc")
        List<Message> findAfter(String conversationId, Instant after, Pageable pageable);

        @Query("select m from Message m where m.conversationId = :conversationId order by m.createdAt desc")
        List<Message> findLatest(String conversationId, Pageable pageable);
    }

    public interface ReceiptRepository extends JpaRepository<MessageReceipt, String> {

        List<MessageReceipt> findByUserIdAndMessageIdIn(String userId, Collection<String> messageIds);
    }
}
