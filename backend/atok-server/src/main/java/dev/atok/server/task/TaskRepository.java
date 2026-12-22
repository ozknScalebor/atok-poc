package dev.atok.server.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<TaskItem, String> {

    Optional<TaskItem> findBySourceSystemAndSourceId(String sourceSystem, String sourceId);

    @Query("select t from TaskItem t where t.assigneePersonnelId = :personnelId or t.assigneeTeamId = :teamId order by t.updatedAt desc")
    List<TaskItem> findMine(String personnelId, String teamId);

    List<TaskItem> findAllByOrderByUpdatedAtDesc();

    @Query("select t.status, count(t) from TaskItem t group by t.status")
    List<Object[]> countByStatus();
}
