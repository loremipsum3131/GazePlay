package net.gazeplay.sdk.mascot;

import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A parsed mascot SVG file: its view box and its named layers ({@code <g id="...">}) of shapes, immutable.
 * <p>
 * {@link #parse} reads only the subset used by the BlooBloop kit and refuses anything else with a
 * {@link MascotFormatException} naming the file and the reason, rather than drawing something different from the
 * file (JavaFX {@code SVGPath} reads path data only, never a whole SVG document):
 * <ul>
 *   <li>elements: {@code svg} (root, with a {@code viewBox}), {@code g} (children of the root, with a unique
 *       {@code id}), {@code path}, {@code ellipse}, {@code circle} (children of a {@code g});</li>
 *   <li>attributes: geometry, {@code fill}, {@code stroke}, {@code stroke-width}, {@code stroke-linecap},
 *       {@code stroke-linejoin}, {@code id}, {@code data-fill-role}, {@code data-stroke-role} (no {@code style},
 *       {@code transform}, {@code opacity}...);</li>
 *   <li>path commands: absolute {@code M}, {@code Q}, {@code C}, {@code L}, {@code Z}, with their exact number of
 *       coordinates;</li>
 *   <li>no DTD, no entity, no external resource: the XML parser of the JDK is configured to refuse them
 *       ({@link XMLConstants#FEATURE_SECURE_PROCESSING}, {@code disallow-doctype-decl}).</li>
 * </ul>
 */
record MascotSvg(String name, double viewX, double viewY, double viewWidth, double viewHeight,
                 Map<String, List<SvgShape>> layers) {

    static final String SVG_NAMESPACE = "http://www.w3.org/2000/svg";
    /** Mascot files are a few kilobytes: anything much larger is not one. */
    static final int MAX_BYTES = 256 * 1024;

    private static final Set<String> COMMON_ATTRIBUTES = Set.of("id", "fill", "stroke", "stroke-width",
        "stroke-linecap", "stroke-linejoin", "data-fill-role", "data-stroke-role");
    private static final Map<String, Set<String>> SHAPE_ATTRIBUTES = Map.of(
        "path", Set.of("d"),
        "ellipse", Set.of("cx", "cy", "rx", "ry"),
        "circle", Set.of("cx", "cy", "r"));

    MascotSvg {
        Map<String, List<SvgShape>> copy = new LinkedHashMap<>();
        layers.forEach((id, shapes) -> copy.put(id, List.copyOf(shapes)));
        layers = java.util.Collections.unmodifiableMap(copy);
    }

    /** The shapes of layer {@code id}, empty when the file has no such layer. */
    List<SvgShape> layer(String id) {
        return layers.getOrDefault(id, List.of());
    }

    /**
     * Parses a mascot SVG file.
     *
     * @param name named in error messages
     * @throws MascotFormatException when the file is not well-formed, too large or outside the supported subset
     */
    static MascotSvg parse(InputStream input, String name) {
        byte[] bytes;
        try {
            bytes = input.readNBytes(MAX_BYTES + 1);
        } catch (IOException e) {
            throw new MascotFormatException(name + ": cannot be read", e);
        }
        if (bytes.length > MAX_BYTES) {
            throw new MascotFormatException(name + ": larger than " + MAX_BYTES + " bytes");
        }
        Document document;
        try {
            DocumentBuilder builder = secureFactory().newDocumentBuilder();
            // Errors become the exception below; the default handler would also print them on the console.
            builder.setErrorHandler(new org.xml.sax.ErrorHandler() {
                @Override
                public void warning(org.xml.sax.SAXParseException exception) {
                    // A warning never changes what is read.
                }

                @Override
                public void error(org.xml.sax.SAXParseException exception) throws SAXException {
                    throw exception;
                }

                @Override
                public void fatalError(org.xml.sax.SAXParseException exception) throws SAXException {
                    throw exception;
                }
            });
            document = builder.parse(new ByteArrayInputStream(bytes));
        } catch (SAXException | IOException e) {
            throw new MascotFormatException(name + ": not a well-formed SVG file without DTD (" + e.getMessage() + ")",
                e);
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("XML parser of the JDK cannot be configured securely", e);
        }
        return read(document, name);
    }

    /** The XML parser of the JDK, refusing DTDs, entities, XInclude and every external access. */
    static DocumentBuilderFactory secureFactory() throws ParserConfigurationException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setNamespaceAware(true);
        factory.setValidating(false);
        return factory;
    }

    private static MascotSvg read(Document document, String name) {
        Element root = document.getDocumentElement();
        if (!"svg".equals(root.getLocalName()) || !SVG_NAMESPACE.equals(root.getNamespaceURI())) {
            throw new MascotFormatException(name + ": the root element must be <svg> in the SVG namespace");
        }
        checkAttributes(root, Set.of("viewBox", "width", "height"), name);
        double[] viewBox = numbers(root.getAttribute("viewBox"), name, "viewBox");
        if (viewBox.length != 4 || viewBox[2] <= 0 || viewBox[3] <= 0) {
            throw new MascotFormatException(name + ": viewBox must be 4 numbers with a positive size");
        }
        Map<String, List<SvgShape>> layers = new LinkedHashMap<>();
        for (Node child = root.getFirstChild(); child != null; child = child.getNextSibling()) {
            Element group = element(child, name);
            if (group == null) {
                continue;
            }
            if (!"g".equals(group.getLocalName())) {
                throw new MascotFormatException(name + ": unsupported element <" + group.getTagName()
                    + "> under <svg> (only <g> layers)");
            }
            checkAttributes(group, Set.of("id"), name);
            String id = group.getAttribute("id");
            if (id.isBlank() || layers.containsKey(id)) {
                throw new MascotFormatException(name + ": every <g> needs a unique id (\"" + id + "\")");
            }
            List<SvgShape> shapes = new ArrayList<>();
            for (Node node = group.getFirstChild(); node != null; node = node.getNextSibling()) {
                Element shape = element(node, name);
                if (shape != null) {
                    shapes.add(shape(shape, name));
                }
            }
            layers.put(id, shapes);
        }
        return new MascotSvg(name, viewBox[0], viewBox[1], viewBox[2], viewBox[3], layers);
    }

    /** The element {@code node} is, null for comments and blank text; anything else is refused. */
    private static Element element(Node node, String name) {
        return switch (node.getNodeType()) {
            case Node.ELEMENT_NODE -> {
                Element element = (Element) node;
                if (!SVG_NAMESPACE.equals(element.getNamespaceURI())) {
                    throw new MascotFormatException(name + ": element <" + element.getTagName()
                        + "> outside the SVG namespace");
                }
                yield element;
            }
            case Node.COMMENT_NODE -> null;
            case Node.TEXT_NODE -> {
                if (!node.getNodeValue().isBlank()) {
                    throw new MascotFormatException(name + ": unexpected text \"" + node.getNodeValue().strip() + "\"");
                }
                yield null;
            }
            default -> throw new MascotFormatException(name + ": unsupported XML content (" + node.getNodeName() + ")");
        };
    }

    private static SvgShape shape(Element element, String name) {
        String tag = element.getLocalName();
        Set<String> geometry = SHAPE_ATTRIBUTES.get(tag);
        if (geometry == null) {
            throw new MascotFormatException(name + ": unsupported element <" + element.getTagName()
                + "> (only path, ellipse and circle)");
        }
        Set<String> allowed = new java.util.HashSet<>(COMMON_ATTRIBUTES);
        allowed.addAll(geometry);
        checkAttributes(element, allowed, name);
        String id = element.hasAttribute("id") ? element.getAttribute("id") : null;
        String where = name + " <" + tag + (id == null ? "" : " id=\"" + id + "\"") + ">";
        // SVG defaults: black fill, no stroke, stroke width 1, butt caps, miter joins.
        Color fill = element.hasAttribute("fill") ? paint(element.getAttribute("fill"), where) : Color.BLACK;
        Color stroke = element.hasAttribute("stroke") ? paint(element.getAttribute("stroke"), where) : null;
        double strokeWidth = element.hasAttribute("stroke-width")
            ? nonNegative(element.getAttribute("stroke-width"), where, "stroke-width") : 1;
        StrokeLineCap cap = element.hasAttribute("stroke-linecap")
            ? lineCap(element.getAttribute("stroke-linecap"), where) : StrokeLineCap.BUTT;
        StrokeLineJoin join = element.hasAttribute("stroke-linejoin")
            ? lineJoin(element.getAttribute("stroke-linejoin"), where) : StrokeLineJoin.MITER;
        PaintRole fillRole = role(element, "data-fill-role", where);
        PaintRole strokeRole = role(element, "data-stroke-role", where);
        return switch (tag) {
            case "path" -> {
                String d = element.getAttribute("d");
                double[] box = PathData.bounds(d, where);
                yield new SvgShape(SvgShape.Kind.PATH, id, d.strip(), (box[0] + box[2]) / 2, (box[1] + box[3]) / 2,
                    (box[2] - box[0]) / 2, (box[3] - box[1]) / 2, fill, stroke, strokeWidth, cap, join, fillRole,
                    strokeRole);
            }
            case "ellipse" -> new SvgShape(SvgShape.Kind.ELLIPSE, id, null, number(element, "cx", where),
                number(element, "cy", where), nonNegative(required(element, "rx", where), where, "rx"),
                nonNegative(required(element, "ry", where), where, "ry"), fill, stroke, strokeWidth, cap, join,
                fillRole, strokeRole);
            default -> {
                double r = nonNegative(required(element, "r", where), where, "r");
                yield new SvgShape(SvgShape.Kind.CIRCLE, id, null, number(element, "cx", where),
                    number(element, "cy", where), r, r, fill, stroke, strokeWidth, cap, join, fillRole, strokeRole);
            }
        };
    }

    private static void checkAttributes(Element element, Set<String> allowed, String name) {
        NamedNodeMap attributes = element.getAttributes();
        for (int i = 0; i < attributes.getLength(); i++) {
            Node attribute = attributes.item(i);
            String attributeName = attribute.getNodeName();
            if (attributeName.equals("xmlns") || attributeName.startsWith("xmlns:")) {
                continue;
            }
            if (!allowed.contains(attributeName)) {
                throw new MascotFormatException(name + ": unsupported attribute " + attributeName + " on <"
                    + element.getTagName() + ">");
            }
        }
    }

    private static PaintRole role(Element element, String attribute, String where) {
        if (!element.hasAttribute(attribute)) {
            return null;
        }
        String value = element.getAttribute(attribute);
        return PaintRole.fromSvg(value).orElseThrow(() -> new MascotFormatException(where + ": unknown " + attribute
            + " \"" + value + "\""));
    }

    private static Color paint(String value, String where) {
        String v = value.strip();
        if (v.equals("none")) {
            return null;
        }
        // Hexadecimal colours and plain names only: no url(#...), currentColor or functions.
        if (!v.matches("#[0-9A-Fa-f]{3}|#[0-9A-Fa-f]{6}|[a-zA-Z]{3,20}")) {
            throw new MascotFormatException(where + ": unsupported paint \"" + value + "\"");
        }
        try {
            return Color.web(v);
        } catch (IllegalArgumentException e) {
            throw new MascotFormatException(where + ": unknown colour \"" + value + "\"", e);
        }
    }

    private static StrokeLineCap lineCap(String value, String where) {
        return switch (value.strip()) {
            case "butt" -> StrokeLineCap.BUTT;
            case "round" -> StrokeLineCap.ROUND;
            case "square" -> StrokeLineCap.SQUARE;
            default -> throw new MascotFormatException(where + ": unsupported stroke-linecap \"" + value + "\"");
        };
    }

    private static StrokeLineJoin lineJoin(String value, String where) {
        return switch (value.strip()) {
            case "miter" -> StrokeLineJoin.MITER;
            case "round" -> StrokeLineJoin.ROUND;
            case "bevel" -> StrokeLineJoin.BEVEL;
            default -> throw new MascotFormatException(where + ": unsupported stroke-linejoin \"" + value + "\"");
        };
    }

    private static String required(Element element, String attribute, String where) {
        if (!element.hasAttribute(attribute)) {
            throw new MascotFormatException(where + ": missing " + attribute);
        }
        return element.getAttribute(attribute);
    }

    /** An optional coordinate ({@code cx}, {@code cy}: 0 when missing, as in SVG). */
    private static double number(Element element, String attribute, String where) {
        return element.hasAttribute(attribute) ? parse(element.getAttribute(attribute), where, attribute) : 0;
    }

    private static double nonNegative(String value, String where, String attribute) {
        double parsed = parse(value, where, attribute);
        if (parsed < 0) {
            throw new MascotFormatException(where + ": negative " + attribute);
        }
        return parsed;
    }

    private static double parse(String value, String where, String attribute) {
        try {
            double parsed = Double.parseDouble(value.strip());
            if (!Double.isFinite(parsed) || !value.strip().matches("[-+]?[0-9.eE+-]+")) {
                throw new NumberFormatException(value);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new MascotFormatException(where + ": " + attribute + " is not a number: \"" + value + "\"", e);
        }
    }

    private static double[] numbers(String value, String where, String attribute) {
        if (value.isBlank()) {
            return new double[0];
        }
        List<String> parts = java.util.regex.Pattern.compile("[\\s,]+").splitAsStream(value.strip()).toList();
        double[] result = new double[parts.size()];
        for (int i = 0; i < parts.size(); i++) {
            result[i] = parse(parts.get(i), where, attribute);
        }
        return result;
    }

    /** Validation of path data. */
    static final class PathData {

        private PathData() {
        }

        /**
         * Checks {@code d} (absolute {@code M Q C L Z} only, each with whole groups of coordinates, starting with
         * {@code M}) and returns the box of its points: min x, min y, max x, max y.
         */
        static double[] bounds(String d, String where) {
            List<Character> commands = new ArrayList<>();
            List<List<Double>> arguments = new ArrayList<>();
            int i = 0;
            int length = d.length();
            while (i < length) {
                char c = d.charAt(i);
                if (Character.isWhitespace(c) || c == ',') {
                    i++;
                } else if (Character.isLetter(c) && c != 'e' && c != 'E') {
                    if ("MQCLZ".indexOf(c) < 0) {
                        throw new MascotFormatException(where + ": unsupported path command '" + c
                            + "' (only absolute M, Q, C, L, Z)");
                    }
                    commands.add(c);
                    arguments.add(new ArrayList<>());
                    i++;
                } else {
                    int start = i;
                    if (c == '-' || c == '+') {
                        i++;
                    }
                    while (i < length && (Character.isDigit(d.charAt(i)) || d.charAt(i) == '.')) {
                        i++;
                    }
                    if (i < length && (d.charAt(i) == 'e' || d.charAt(i) == 'E')) {
                        i++;
                        if (i < length && (d.charAt(i) == '-' || d.charAt(i) == '+')) {
                            i++;
                        }
                        while (i < length && Character.isDigit(d.charAt(i))) {
                            i++;
                        }
                    }
                    String token = d.substring(start, i);
                    if (token.isEmpty() || commands.isEmpty()) {
                        throw new MascotFormatException(where + ": invalid path data near \""
                            + d.substring(start, Math.min(length, start + 12)) + "\"");
                    }
                    try {
                        double value = Double.parseDouble(token);
                        if (!Double.isFinite(value)) {
                            throw new NumberFormatException(token);
                        }
                        arguments.get(arguments.size() - 1).add(value);
                    } catch (NumberFormatException e) {
                        throw new MascotFormatException(where + ": invalid number \"" + token + "\" in path data", e);
                    }
                }
            }
            if (commands.isEmpty() || commands.get(0) != 'M') {
                throw new MascotFormatException(where + ": path data must start with M");
            }
            double[] box = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
            for (int k = 0; k < commands.size(); k++) {
                char command = commands.get(k);
                List<Double> values = arguments.get(k);
                int group = switch (command) {
                    case 'M', 'L' -> 2;
                    case 'Q' -> 4;
                    case 'C' -> 6;
                    default -> 0;
                };
                boolean valid = group == 0 ? values.isEmpty() : !values.isEmpty() && values.size() % group == 0;
                if (!valid) {
                    throw new MascotFormatException(where + ": path command " + command + " with " + values.size()
                        + " coordinates");
                }
                for (int v = 0; v + 1 < values.size(); v += 2) {
                    box[0] = Math.min(box[0], values.get(v));
                    box[1] = Math.min(box[1], values.get(v + 1));
                    box[2] = Math.max(box[2], values.get(v));
                    box[3] = Math.max(box[3], values.get(v + 1));
                }
            }
            return box;
        }
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "MascotSvg[%s, %s]", name, layers.keySet());
    }
}
