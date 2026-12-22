package dev.atok.server.symbol;

import dev.atok.contracts.inbound.AydesSymbolSet;
import dev.atok.server.interop.AydesUnavailableException;
import dev.atok.server.interop.ReferenceDataService;
import dev.atok.server.shared.CurrentUser;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class SymbolController {

    private final SymbolService symbols;
    private final ReferenceDataService reference;

    public SymbolController(SymbolService symbols, ReferenceDataService reference) {
        this.symbols = symbols;
        this.reference = reference;
    }

    @GetMapping("/api/symbols/library")
    public AydesSymbolSet library() {
        return reference.symbolSet().orElseThrow(() -> new AydesUnavailableException("symbology", "no cached symbol set"));
    }

    @GetMapping("/api/symbols/placements")
    public List<Map<String, Object>> list() {
        return symbols.list();
    }

    @PostMapping("/api/symbols/placements")
    public Map<String, Object> create(CurrentUser user, @RequestBody SymbolService.PlacementRequest request) {
        return symbols.create(user, request);
    }

    @PutMapping("/api/symbols/placements/{id}")
    public Map<String, Object> update(CurrentUser user, @PathVariable String id,
                                      @RequestBody SymbolService.PlacementRequest request) {
        return symbols.update(user, id, request);
    }

    @DeleteMapping("/api/symbols/placements/{id}")
    public Map<String, Object> delete(CurrentUser user, @PathVariable String id) {
        return symbols.delete(user, id);
    }

    @GetMapping("/api/symbols/placements/{id}/history")
    public List<Map<String, Object>> history(@PathVariable String id) {
        return symbols.history(id);
    }
}
