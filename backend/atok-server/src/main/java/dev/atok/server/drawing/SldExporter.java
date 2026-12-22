package dev.atok.server.drawing;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Writes a drawing style as OGC SLD 1.1 / SE 1.1 so AYDES GeoServer can render it (EK-1 C.7). Supports the
 * style subset ATOK exposes: stroke colour/width/dash, fill colour/opacity and text labels.
 */
public final class SldExporter {

    private SldExporter() {
    }

    public static String export(String name, String kind, Map<String, Object> style) {
        String stroke = str(style.get("strokeColor"), "#D32F2F");
        double width = num(style.get("strokeWidth"), 2);
        String fill = str(style.get("fillColor"), stroke);
        double opacity = num(style.get("fillOpacity"), 0.2);
        String dash = style.get("strokeDash") instanceof List<?> l && !l.isEmpty()
                ? String.join(" ", l.stream().map(String::valueOf).toList()) : null;
        String symbolizer = switch (kind == null ? "POLYGON" : kind) {
            case "POINT" -> """
                    <se:PointSymbolizer><se:Graphic><se:Mark><se:WellKnownName>circle</se:WellKnownName>
                    %s%s</se:Mark><se:Size>12</se:Size></se:Graphic></se:PointSymbolizer>""".formatted(fill(fill, 1), stroke(stroke, width, dash));
            case "LINE", "ARROW", "FREEHAND" -> "<se:LineSymbolizer>" + stroke(stroke, width, dash) + "</se:LineSymbolizer>";
            case "TEXT" -> """
                    <se:TextSymbolizer><se:Label>%s</se:Label><se:Font><se:SvgParameter name="font-size">%s</se:SvgParameter></se:Font>%s</se:TextSymbolizer>"""
                    .formatted(escape(str(style.get("text"), name)), fmt(num(style.get("fontSize"), 14)), fill(stroke, 1));
            default -> "<se:PolygonSymbolizer>" + fill(fill, opacity) + stroke(stroke, width, dash) + "</se:PolygonSymbolizer>";
        };
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <StyledLayerDescriptor version="1.1.0" xmlns="http://www.opengis.net/sld" xmlns:se="http://www.opengis.net/se"
                    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                    xsi:schemaLocation="http://www.opengis.net/sld http://schemas.opengis.net/sld/1.1.0/StyledLayerDescriptor.xsd">
                  <NamedLayer><se:Name>%s</se:Name><UserStyle><se:Name>%s</se:Name>
                    <se:FeatureTypeStyle><se:Rule>%s</se:Rule></se:FeatureTypeStyle>
                  </UserStyle></NamedLayer>
                </StyledLayerDescriptor>
                """.formatted(escape(name), escape(name), symbolizer);
    }

    private static String stroke(String color, double width, String dash) {
        return "<se:Stroke><se:SvgParameter name=\"stroke\">" + color + "</se:SvgParameter>"
                + "<se:SvgParameter name=\"stroke-width\">" + fmt(width) + "</se:SvgParameter>"
                + (dash == null ? "" : "<se:SvgParameter name=\"stroke-dasharray\">" + dash + "</se:SvgParameter>")
                + "</se:Stroke>";
    }

    private static String fill(String color, double opacity) {
        return "<se:Fill><se:SvgParameter name=\"fill\">" + color + "</se:SvgParameter>"
                + "<se:SvgParameter name=\"fill-opacity\">" + fmt(opacity) + "</se:SvgParameter></se:Fill>";
    }

    private static String str(Object o, String def) {
        return o instanceof String s && !s.isBlank() ? s : def;
    }

    private static double num(Object o, double def) {
        return o instanceof Number n ? n.doubleValue() : def;
    }

    private static String fmt(double d) {
        return String.format(Locale.ROOT, "%s", d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d));
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
