package dev.atok.server.drawing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface DrawingRepository extends JpaRepository<Drawing, String> {

    @Query("select d from Drawing d where d.status = 'ACTIVE' and (d.shared = true or d.createdBy = :userId) order by d.updatedAt")
    List<Drawing> findVisible(String userId);

    List<Drawing> findByStatusAndSharedTrue(String status);
}
