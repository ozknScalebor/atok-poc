package dev.atok.server.interop;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface OutboundProductRepository extends JpaRepository<OutboundProduct, String> {

    List<OutboundProduct> findByStatusOrderByCreatedAtAsc(OutboundProduct.Status status, Pageable pageable);

    @Query("select p from OutboundProduct p where (:type is null or p.productType = :type) "
            + "and (:status is null or p.status = :status) order by p.createdAt desc")
    Page<OutboundProduct> search(String type, OutboundProduct.Status status, Pageable pageable);

    @Query("select p.productType, p.status, count(p) from OutboundProduct p group by p.productType, p.status")
    List<Object[]> counts();

    @Modifying
    @Query("update OutboundProduct p set p.status = dev.atok.server.interop.OutboundProduct.Status.PREPARED "
            + "where p.status = dev.atok.server.interop.OutboundProduct.Status.HELD_DRY_RUN")
    int releaseHeld();
}
