package dev.atok.contracts.inbound;

import java.util.List;

/** Emergency symbol library provided by AFAD and managed by AYM. */
public record AydesSymbolSet(String setId, String version, List<AydesSymbol> symbols) {

    public record AydesSymbol(
            String code, String nameTr, String nameEn, String category, String color, String shape, String glyph) {
    }
}
