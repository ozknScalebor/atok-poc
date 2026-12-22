package dev.atok.aydes.sim.api;

import dev.atok.aydes.sim.data.SimDataStore;
import dev.atok.contracts.inbound.AydesSymbolSet;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Simulated AYDES symbology service: AFAD emergency symbol set and styles. */
@RestController
@RequestMapping("/symbology/v1")
public class SymbologyController {

    private final SimDataStore store;

    public SymbologyController(SimDataStore store) {
        this.store = store;
    }

    @GetMapping("/symbol-sets/default")
    public AydesSymbolSet defaultSet() {
        return store.symbolSet();
    }
}
