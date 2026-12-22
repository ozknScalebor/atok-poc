package dev.atok.server.messaging;

import dev.atok.server.identity.UserDirectory;
import dev.atok.server.interop.ReferenceDataService;
import dev.atok.server.messaging.MessagingRepositories.ConversationRepository;
import dev.atok.server.messaging.MessagingRepositories.MessageRepository;
import dev.atok.server.messaging.MessagingRepositories.ReceiptRepository;
import dev.atok.server.notify.PushGateway;
import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.CurrentUser;
import dev.atok.server.shared.Ids;
import dev.atok.server.shared.realtime.RealtimeHub;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

@Service
public class MessagingService {

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final ReceiptRepository receipts;
    private final UserDirectory directory;
    private final ReferenceDataService reference;
    private final RealtimeHub hub;
    private final PushGateway push;
    private final Clock clock;

    public MessagingService(ConversationRepository conversations, MessageRepository messages, ReceiptRepository receipts,
                            UserDirectory directory, ReferenceDataService reference, RealtimeHub hub, PushGateway push,
                            Clock clock) {
        this.conversations = conversations;
        this.messages = messages;
        this.receipts = receipts;
        this.directory = directory;
        this.reference = reference;
        this.hub = hub;
        this.push = push;
        this.clock = clock;
    }

    public record SendRequest(String clientMessageId, Message.Kind kind, String body, String mediaId, Double lat, Double lon) {
    }

    @Transactional
    public Map<String, Object> direct(CurrentUser me, String otherId) {
        if (me.id().equals(otherId)) {
            throw ApiException.badRequest("SELF_CONVERSATION", "Cannot start a conversation with yourself");
        }
        UserDirectory.Person other = directory.find(otherId).orElseThrow(() -> ApiException.notFound("Person"));
        List<String> pair = Stream.of(me.id(), otherId).sorted().toList();
        String key = String.join("|", pair);
        Conversation c = conversations.findByDirectKey(key).orElseGet(() -> {
            boolean sameGroup = reference.groupOf(me.institutionId()).equals(reference.groupOf(other.institutionId()));
            Conversation.Status status = sameGroup || me.isOperator() ? Conversation.Status.ACTIVE
                    : Conversation.Status.PENDING_APPROVAL;
            Conversation created = conversations.save(new Conversation(Ids.newId("cnv"), Conversation.Type.DIRECT, status,
                    null, key, Set.copyOf(pair), me.id(), clock.instant()));
            if (status == Conversation.Status.PENDING_APPROVAL) {
                hub.toOps("approval", Map.of("kind", "CONVERSATION", "id", created.getId()));
            }
            return created;
        });
        Map<String, Object> view = view(c, me.id());
        hub.toUser(otherId, "conversation", view(c, otherId));
        return view;
    }

    @Transactional
    public Map<String, Object> group(CurrentUser me, String title, List<String> memberIds) {
        if (!me.isOperator()) {
            throw ApiException.forbidden("OPERATOR_ONLY", "Only AYM operators create group conversations");
        }
        Set<String> members = new HashSet<>(memberIds);
        members.add(me.id());
        Conversation c = conversations.save(new Conversation(Ids.newId("cnv"), Conversation.Type.GROUP,
                Conversation.Status.ACTIVE, title, null, members, me.id(), clock.instant()));
        members.forEach(m -> hub.toUser(m, "conversation", view(c, m)));
        return view(c, me.id());
    }

    public List<Map<String, Object>> list(CurrentUser me) {
        return conversations.findForMember(me.id(), PageRequest.of(0, 200)).stream().map(c -> view(c, me.id())).toList();
    }

    public List<Map<String, Object>> messages(CurrentUser me, String conversationId, Instant after, int limit) {
        Conversation c = member(me, conversationId);
        int n = Math.clamp(limit, 1, 500);
        List<Message> list;
        if (after == null) {
            list = new ArrayList<>(messages.findLatest(c.getId(), PageRequest.of(0, n)));
            Collections.reverse(list);
        } else {
            list = messages.findAfter(c.getId(), after, PageRequest.of(0, n));
        }
        return list.stream().map(MessagingService::view).toList();
    }

    @Transactional
    public Map<String, Object> send(CurrentUser me, String conversationId, SendRequest req) {
        Conversation c = member(me, conversationId);
        if (c.getStatus() != Conversation.Status.ACTIVE) {
            throw ApiException.conflict("CONVERSATION_" + c.getStatus().name(), "Conversation is not active");
        }
        if (req.clientMessageId() == null || req.clientMessageId().isBlank()) {
            throw ApiException.badRequest("CLIENT_MESSAGE_ID_REQUIRED", "clientMessageId is required for idempotency");
        }
        var existing = messages.findBySenderIdAndClientMessageId(me.id(), req.clientMessageId());
        if (existing.isPresent()) {
            return view(existing.get());
        }
        Message.Kind kind = req.kind() == null ? Message.Kind.TEXT : req.kind();
        if (kind == Message.Kind.TEXT && (req.body() == null || req.body().isBlank())) {
            throw ApiException.badRequest("BODY_REQUIRED", "Text messages need a body");
        }
        Instant now = clock.instant();
        Message m;
        try {
            m = messages.saveAndFlush(new Message(Ids.newId("msg"), c.getId(), me.id(), me.name(), req.clientMessageId(), kind,
                    req.body(), req.mediaId(), req.lat(), req.lon(), now, c.getMembers().size() - 1));
        } catch (DataIntegrityViolationException race) {
            return messages.findBySenderIdAndClientMessageId(me.id(), req.clientMessageId()).map(MessagingService::view)
                    .orElseThrow(() -> race);
        }
        c.setLastMessageAt(now);
        Map<String, Object> view = view(m);
        for (String member : c.getMembers()) {
            hub.toUser(member, "message", view);
            if (!member.equals(me.id())) {
                push.send(member, Map.of("type", "MESSAGE", "id", m.getId()));
            }
        }
        return view;
    }

    /** Recipients report DELIVERED when the message reaches the device and READ when shown. */
    @Transactional
    public void receipts(CurrentUser me, List<String> messageIds, String status) {
        boolean read = "READ".equals(status);
        Instant now = clock.instant();
        Map<String, MessageReceipt> existing = new LinkedHashMap<>();
        receipts.findByUserIdAndMessageIdIn(me.id(), messageIds).forEach(r -> existing.put(r.getMessageId(), r));
        for (Message m : messages.findAllById(messageIds)) {
            if (m.getSenderId().equals(me.id())) {
                continue;
            }
            Conversation c = conversations.findById(m.getConversationId()).orElse(null);
            if (c == null || !c.getMembers().contains(me.id())) {
                continue;
            }
            String before = m.status();
            MessageReceipt r = existing.computeIfAbsent(m.getId(),
                    id -> receipts.save(new MessageReceipt(Ids.newId("rcp"), id, me.id())));
            if (r.getDeliveredAt() == null) {
                r.setDeliveredAt(now);
                m.incDelivered();
            }
            if (read && r.getReadAt() == null) {
                r.setReadAt(now);
                m.incRead();
            }
            if (!before.equals(m.status())) {
                hub.toUser(m.getSenderId(), "receipt", Map.of("messageId", m.getId(),
                        "conversationId", m.getConversationId(), "status", m.status()));
            }
        }
    }

    public List<Map<String, Object>> pendingApprovals() {
        return conversations.findByStatus(Conversation.Status.PENDING_APPROVAL).stream()
                .map(c -> view(c, c.getCreatedBy())).toList();
    }

    @Transactional
    public Map<String, Object> decide(String conversationId, boolean approve) {
        Conversation c = conversations.findById(conversationId).orElseThrow(() -> ApiException.notFound("Conversation"));
        c.setStatus(approve ? Conversation.Status.ACTIVE : Conversation.Status.REJECTED);
        c.getMembers().forEach(m -> hub.toUser(m, "conversation", view(c, m)));
        return view(c, c.getCreatedBy());
    }

    private Conversation member(CurrentUser me, String conversationId) {
        Conversation c = conversations.findById(conversationId).orElseThrow(() -> ApiException.notFound("Conversation"));
        if (!c.getMembers().contains(me.id())) {
            throw ApiException.forbidden("NOT_A_MEMBER", "You are not in this conversation");
        }
        return c;
    }

    private Map<String, Object> view(Conversation c, String viewerId) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", c.getId());
        v.put("type", c.getType().name());
        v.put("status", c.getStatus().name());
        String title = c.getTitle();
        if (c.getType() == Conversation.Type.DIRECT) {
            String other = c.getMembers().stream().filter(m -> !m.equals(viewerId)).findFirst().orElse(viewerId);
            v.put("peerId", other);
            title = directory.find(other).map(p -> p.displayName() + (p.callSign() == null ? "" : " (" + p.callSign() + ")"))
                    .orElse(other);
        }
        v.put("title", title);
        v.put("members", c.getMembers());
        v.put("lastMessageAt", c.getLastMessageAt().toString());
        return v;
    }

    static Map<String, Object> view(Message m) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", m.getId());
        v.put("conversationId", m.getConversationId());
        v.put("senderId", m.getSenderId());
        v.put("senderName", m.getSenderName());
        v.put("clientMessageId", m.getClientMessageId());
        v.put("kind", m.getKind());
        v.put("body", m.getBody());
        v.put("mediaId", m.getMediaId());
        v.put("lat", m.getLat());
        v.put("lon", m.getLon());
        v.put("createdAt", m.getCreatedAt().toString());
        v.put("status", m.status());
        return v;
    }
}
