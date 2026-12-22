package dev.atok.server;

import dev.atok.server.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MessagingIntegrationTest extends IntegrationTest {

    @Test
    void deliversMessagesIdempotentlyAndTracksReceipts() throws Exception {
        String sender = token("field.afad");
        String receiver = token("aym.operator");
        JsonNode conversation = postJson("/api/conversations/direct", sender, "{\"userId\":\"P900002\"}");
        String path = "/api/conversations/" + conversation.get("id").asString() + "/messages";
        assertThat(conversation.get("status").asString()).isEqualTo("ACTIVE");

        JsonNode first = postJson(path, sender, "{\"clientMessageId\":\"c-1\",\"kind\":\"TEXT\",\"body\":\"Merhaba\"}");
        JsonNode retry = postJson(path, sender, "{\"clientMessageId\":\"c-1\",\"kind\":\"TEXT\",\"body\":\"Merhaba\"}");
        assertThat(retry.get("id").asString()).isEqualTo(first.get("id").asString());
        assertThat(first.get("status").asString()).isEqualTo("SENT");

        String id = first.get("id").asString();
        postJson("/api/messages/receipts", receiver, "{\"messageIds\":[\"%s\"],\"status\":\"DELIVERED\"}".formatted(id));
        assertThat(lastStatus(path, sender)).isEqualTo("DELIVERED");
        postJson("/api/messages/receipts", receiver, "{\"messageIds\":[\"%s\"],\"status\":\"READ\"}".formatted(id));
        assertThat(lastStatus(path, sender)).isEqualTo("READ");
    }

    @Test
    void holdsConversationsAcrossInstitutionGroupsUntilAymApproves() throws Exception {
        String ngo = token("field.ngo");
        String admin = token("aym.admin");
        JsonNode conversation = postJson("/api/conversations/direct", ngo, "{\"userId\":\"P900005\"}");
        String id = conversation.get("id").asString();
        assertThat(conversation.get("status").asString()).isEqualTo("PENDING_APPROVAL");

        call(post("/api/conversations/" + id + "/messages").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientMessageId\":\"x-1\",\"body\":\"hello\"}"), ngo)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONVERSATION_PENDING_APPROVAL"));

        assertThat(getJson("/api/admin/conversations/pending", admin).findValuesAsString("id")).contains(id);
        postJson("/api/admin/conversations/" + id + "/approve", admin, "");

        assertThat(postJson("/api/conversations/" + id + "/messages", ngo,
                "{\"clientMessageId\":\"x-1\",\"body\":\"hello\"}").get("status").asString()).isEqualTo("SENT");
    }

    @Test
    void refusesMessagesFromNonMembers() throws Exception {
        String a = token("user00050");
        JsonNode conversation = postJson("/api/conversations/direct", a, "{\"userId\":\"P000051\"}");

        call(post("/api/conversations/" + conversation.get("id").asString() + "/messages")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"clientMessageId\":\"z\",\"body\":\"x\"}"),
                token("user00052"))
                .andExpect(status().isForbidden());
    }

    private String lastStatus(String path, String token) throws Exception {
        JsonNode list = getJson(path, token);
        return list.get(list.size() - 1).get("status").asString();
    }
}
