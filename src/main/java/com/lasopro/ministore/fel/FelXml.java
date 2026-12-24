package com.lasopro.ministore.fel;

import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** Lee del XML certificado los datos que se imprimen y se verifican. */
public class FelXml {

    public record Item(String descripcion, BigDecimal cantidad) {
    }

    private final Document doc;

    public FelXml(String xml) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setExpandEntityReferences(false);
            doc = f.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        } catch (Exception e) {
            throw new IllegalArgumentException("El XML de la factura no se pudo leer", e);
        }
    }

    /** Según la operación, el API entrega el XML tal cual o en base64. */
    static String decodificar(String xml) {
        String x = xml == null ? "" : xml.trim();
        if (x.isEmpty() || x.startsWith("<")) {
            return x;
        }
        try {
            return new String(Base64.getMimeDecoder().decode(x), StandardCharsets.UTF_8).replaceFirst("^\uFEFF", "");
        } catch (IllegalArgumentException e) {
            return x;
        }
    }

    private Element elemento(String nombre) {
        NodeList l = doc.getElementsByTagNameNS("*", nombre);
        return l.getLength() == 0 ? null : (Element) l.item(0);
    }

    public String texto(String nombre) {
        Element e = elemento(nombre);
        return e == null ? "" : e.getTextContent().trim();
    }

    public String atributo(String nombre, String atributo) {
        Element e = elemento(nombre);
        return e == null ? "" : e.getAttribute(atributo).trim();
    }

    /** Solo la dirección, sin código postal ni municipio repetidos. */
    public String direccionEmisor() {
        Element e = elemento("DireccionEmisor");
        return e == null ? "" : hijo(e, "Direccion").replaceAll("\\s+", " ").replace(" ,", ",");
    }

    public BigDecimal granTotal() {
        return numero(texto("GranTotal"));
    }

    /** null si el documento no detalla IVA. */
    public BigDecimal iva() {
        NodeList l = doc.getElementsByTagNameNS("*", "TotalImpuesto");
        for (int i = 0; i < l.getLength(); i++) {
            Element e = (Element) l.item(i);
            if ("IVA".equals(e.getAttribute("NombreCorto"))) {
                return numero(e.getAttribute("TotalMontoImpuesto"));
            }
        }
        return null;
    }

    public List<Item> items() {
        List<Item> r = new ArrayList<>();
        NodeList l = doc.getElementsByTagNameNS("*", "Item");
        for (int i = 0; i < l.getLength(); i++) {
            Element e = (Element) l.item(i);
            r.add(new Item(hijo(e, "Descripcion"), numero(hijo(e, "Cantidad"))));
        }
        return r;
    }

    private static String hijo(Element e, String nombre) {
        NodeList l = e.getElementsByTagNameNS("*", nombre);
        return l.getLength() == 0 ? "" : l.item(0).getTextContent().trim();
    }

    public List<String> frases() {
        List<String> r = new ArrayList<>();
        NodeList l = doc.getElementsByTagNameNS("*", "Frase");
        for (int i = 0; i < l.getLength(); i++) {
            Element e = (Element) l.item(i);
            String codigo = e.getAttribute("TipoFrase") + "-" + e.getAttribute("CodigoEscenario");
            r.add(switch (codigo) {
                case "1-1" -> "Sujeto a pagos trimestrales ISR";
                case "1-2" -> "Sujeto a retención definitiva ISR";
                case "2-1" -> "Agente de Retención del IVA";
                case "3-1" -> "No genera derecho a crédito fiscal";
                default -> "Frase " + codigo;
            });
        }
        return r;
    }

    public String tipo() {
        String t = atributo("DatosGenerales", "Tipo");
        return switch (t) {
            case "FACT" -> "FACTURA";
            case "FPEQ" -> "FACTURA PEQUEÑO CONTRIBUYENTE";
            default -> t;
        };
    }

    private static BigDecimal numero(String s) {
        return s == null || s.isBlank() ? BigDecimal.ZERO : new BigDecimal(s.trim());
    }
}
