package dev.atok.server.drawing;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SldExporterTest {

    @ParameterizedTest(name = "{0} drawings export {1}")
    @CsvSource({"POLYGON,PolygonSymbolizer", "CIRCLE,PolygonSymbolizer", "LINE,LineSymbolizer", "ARROW,LineSymbolizer",
        "POINT,PointSymbolizer", "TEXT,TextSymbolizer"})
    void writesWellFormedSldForEveryKind(String kind, String symbolizer) throws Exception {
        String sld = SldExporter.export("Sector <A> & B", kind,
                Map.of("strokeColor", "#123456", "strokeWidth", 2.5, "strokeDash", List.of(4, 2), "text", "Label"));

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        var doc = factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(sld.getBytes(StandardCharsets.UTF_8)));

        assertThat(doc.getDocumentElement().getLocalName()).isEqualTo("StyledLayerDescriptor");
        assertThat(sld).contains(symbolizer).contains("Sector &lt;A&gt; &amp; B");
    }
}
