package dev.atok.server.symbol;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public final class SymbolRepositories {

    private SymbolRepositories() {
    }

    public interface SymbolPlacementRepository extends JpaRepository<SymbolPlacement, String> {
        List<SymbolPlacement> findByStatus(String status);
    }

    public interface SymbolHistoryRepository extends JpaRepository<SymbolHistory, String> {
        List<SymbolHistory> findByPlacementIdOrderByVersionAsc(String placementId);
    }
}
