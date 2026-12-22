package dev.atok.server;

import dev.atok.server.support.IntegrationTest;
import dev.atok.server.task.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskIntegrationTest extends IntegrationTest {

    @Autowired
    TaskService tasks;

    @Test
    void operatorAssignsAtokTaskAndTeamUpdatesIt() throws Exception {
        String operator = token("aym.operator");
        String field = token("field.afad");

        JsonNode task = postJson("/api/tasks", operator, """
                {"taskType":"SEARCH_RESCUE","title":"Search block C","assigneeTeamId":"TEAM-AFAD-06-1","lat":39.92,"lon":32.85}""");
        assertThat(task.get("status").asString()).isEqualTo("ASSIGNED");
        assertThat(getJson("/api/tasks?mine=true", field).findValuesAsString("id")).contains(task.get("id").asString());

        JsonNode updated = patchJson("/api/tasks/" + task.get("id").asString() + "/status", field, "{\"status\":\"IN_PROGRESS\"}");

        assertThat(updated.get("version").asLong()).isEqualTo(2);
        assertThat(getJson("/api/interop/outbox?type=TASK", operator).get("items").findValuesAsString("productId"))
                .contains(task.get("id").asString());
    }

    @Test
    void refusesToCreateTaskTypesMasteredByAydes() throws Exception {
        call(post("/api/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taskType\":\"DAMAGE_ASSESSMENT\",\"title\":\"x\"}"), token("aym.operator"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_TYPE_MASTERED_BY_AYDES"));
    }

    @Test
    void importsAydesTasksOnceAndDoesNotEchoThemBack() throws Exception {
        String operator = token("aym.operator");
        long taskProductsBefore = getJson("/api/interop/outbox?type=TASK", operator).get("total").asLong();

        tasks.sync();
        tasks.sync();
        aydes.store.churnTask(Instant.now().plusSeconds(1));
        tasks.sync();

        JsonNode all = getJson("/api/tasks", operator);
        long fromAydes = 0;
        for (JsonNode t : all) {
            if (t.get("sourceSystem").asString().equals("AYDES")) {
                fromAydes++;
            }
        }
        assertThat(fromAydes).isEqualTo(30);
        assertThat(getJson("/api/interop/outbox?type=TASK", operator).get("total").asLong()).isEqualTo(taskProductsBefore);
    }
}
