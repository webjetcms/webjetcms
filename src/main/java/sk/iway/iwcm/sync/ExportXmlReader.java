package sk.iway.iwcm.sync;

import java.awt.Dimension;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Array;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.apache.commons.io.input.BoundedInputStream;
import org.springframework.core.ResolvableType;
import org.springframework.util.ClassUtils;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.components.banner.model.BannerBean;
import sk.iway.spirit.model.Media;

/**
 * Reads data written by WebJET's XMLEncoder exports. The caller supplies the expected type,
 * including the element type of a list. Class and method attributes in the XML are matched to
 * fixed data representations. The caller owns the input stream.
 */
public final class ExportXmlReader {
    private static final int MAX_ARRAY_SLOTS = 1_000_000;

    /** Indicates that one XML document exceeded the configured import size. */
    public static final class SizeLimitExceededException extends IOException {
        private static final long serialVersionUID = 1L;
        private final int limitMiB;

        private SizeLimitExceededException(int limitMiB, SAXException cause) {
            super("Export XML exceeds the xmlImportMaxSizeMB limit of " + limitMiB + " MiB", cause);
            this.limitMiB = limitMiB;
        }

        public int getLimitMiB() {
            return limitMiB;
        }
    }

    private record Reference(ResolvableType type, Object value) {}
    private final Map<String, Reference> references = new HashMap<>();
    private int remainingArraySlots = MAX_ARRAY_SLOTS;

    private ExportXmlReader() {}

    /** Reads a single export object, such as the manifest in content.xml. */
    public static <T> T read(InputStream input, Class<T> type) throws IOException {
        return type.cast(readDocument(input, ResolvableType.forClass(type), false, null));
    }

    /** Reads a list and checks the type of every entry before returning it. */
    public static <T> List<T> readList(InputStream input, Class<T> elementType) throws IOException {
        return readList(input, elementType, null);
    }

    /** Reads a list using the transport charset when supplied, or XML encoding detection otherwise. */
    @SuppressWarnings("unchecked")
    public static <T> List<T> readList(InputStream input, Class<T> elementType, String encoding) throws IOException {
        return (List<T>) readDocument(input, ResolvableType.forClassWithGenerics(List.class, elementType), false, encoding);
    }

    /** Reads media.xml, returning null for the legacy empty-list encoding used after a failed media query. */
    @SuppressWarnings("unchecked")
    public static List<Media> readMediaManifest(InputStream input) throws IOException {
        return (List<Media>) readDocument(input, ResolvableType.forClassWithGenerics(List.class, Media.class), true, null);
    }

    /** Reads the string-to-string map used for update module metadata. */
    public static Map<String, String> readStringMap(InputStream input) throws IOException {
        return readStringMap(input, null);
    }

    /** Reads a module map using the transport charset when supplied, or XML encoding detection otherwise. */
    @SuppressWarnings("unchecked")
    public static Map<String, String> readStringMap(InputStream input, String encoding) throws IOException {
        return (Map<String, String>) readDocument(input, ResolvableType.forClassWithGenerics(Map.class, String.class, String.class), false, encoding);
    }

    private static Object readDocument(InputStream input, ResolvableType type, boolean skipLegacyEmptyList, String encoding) throws IOException {
        int limitMiB = Math.max(1, Constants.getInt("xmlImportMaxSizeMB", 64));
        long maxBytes = limitMiB * 1024L * 1024;
        BoundedInputStream bounded = BoundedInputStream.builder().setInputStream(input)
                .setMaxCount(maxBytes + 1).setPropagateClose(false).get();
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newDefaultInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setAttribute("jdk.xml.maxElementDepth", 64);
            factory.setIgnoringComments(true);
            InputSource source = new InputSource(bounded);
            source.setEncoding(encoding);
            Element root = factory.newDocumentBuilder().parse(source).getDocumentElement();
            if (bounded.getCount() > maxBytes) throw new SizeLimitExceededException(limitMiB, null);
            element(root, "java", "version", "class");
            require("java.beans.XMLDecoder".equals(root.getAttribute("class")));
            Element value = onlyChild(root);
            require(!"null".equals(value.getTagName()));
            Object result = new ExportXmlReader().readValue(value, type);
            if (skipLegacyEmptyList && "java.util.Collections".equals(value.getAttribute("class"))) return null;
            if (result instanceof List<?> records) require(!records.contains(null));
            return result;
        } catch (SAXException e) {
            // The input limit can truncate a valid document before the parser returns.
            if (bounded.getCount() > maxBytes) throw new SizeLimitExceededException(limitMiB, e);
            throw new IOException("Invalid WebJET export XML", e);
        } catch (ParserConfigurationException | ReflectiveOperationException | IllegalArgumentException e) {
            throw new IOException("Invalid WebJET export XML", e);
        }
    }

    private Object readValue(Element node, ResolvableType type) throws IOException, ReflectiveOperationException {
        Class<?> expected = type.toClass();
        Object value;
        switch (node.getTagName()) {
            case "null" -> {
                element(node, "null");
                require(!expected.isPrimitive() && children(node).isEmpty());
                return null;
            }
            case "object" -> {
                if (node.hasAttribute("idref")) {
                    element(node, "object", "idref");
                    Reference ref = references.get(node.getAttribute("idref"));
                    require(ref != null && type.isAssignableFrom(ref.type()) && children(node).isEmpty());
                    require(ref.value() != null || !expected.isPrimitive());
                    return ref.value();
                }
                if ("java.util.Collections".equals(node.getAttribute("class"))) {
                    // Some exporters return Collections.emptyList() for an empty result.
                    element(node, "object", "class", "method", "id");
                    require("emptyList".equals(node.getAttribute("method")) && children(node).isEmpty()
                            && Collection.class.isAssignableFrom(expected));
                    value = new ArrayList<>();
                    break;
                }
                element(node, "object", "class", "id");
                if (expected == ExportXmlBeans.find(node.getAttribute("class"))) return readBean(node, type);
                value = readObject(node, type);
            }
            case "array" -> {
                element(node, "array", "class", "length", "id");
                require(expected.isArray() && expected.getComponentType().getName().equals(node.getAttribute("class")));
                value = readArray(children(node), expected, Integer.parseInt(node.getAttribute("length")));
            }
            default -> value = scalar(node);
        }
        // Older exports use int for several identifiers whose setters now take Long.
        if (value instanceof Integer n && (expected == Long.class || expected == long.class)) value = n.longValue();
        require(ClassUtils.resolvePrimitiveIfNecessary(expected).isInstance(value));
        remember(node, type, value);
        return value;
    }

    private Object readObject(Element node, ResolvableType type) throws IOException, ReflectiveOperationException {
        String name = node.getAttribute("class");
        Class<?> expected = type.toClass();
        List<Element> values = children(node);
        switch (name) {
            case "java.util.ArrayList", "java.util.Vector", "org.eclipse.persistence.indirection.IndirectList" -> {
                require(Collection.class.isAssignableFrom(expected));
                return readList(values, type);
            }
            case "java.util.HashMap", "java.util.Hashtable" -> {
                require(Map.class.isAssignableFrom(expected));
                return readMap(values, type);
            }
            case "java.util.Date", "java.sql.Timestamp" -> {
                require(Date.class.isAssignableFrom(expected));
                require(!values.isEmpty() && values.size() <= 2);
                long millis = (Long) readValue(values.get(0), ResolvableType.forClass(long.class));
                if (name.equals("java.util.Date")) {
                    require(values.size() == 1);
                    return new Date(millis);
                }
                Timestamp timestamp = new Timestamp(millis);
                if (values.size() == 2) {
                    Element nanos = values.get(1);
                    element(nanos, "void", "property");
                    require("nanos".equals(nanos.getAttribute("property")));
                    timestamp.setNanos((Integer) readValue(onlyChild(nanos), ResolvableType.forClass(int.class)));
                }
                return timestamp;
            }
            case "java.awt.Dimension" -> {
                require(expected == Dimension.class);
                return readDimension(node, values);
            }
            default -> throw invalid();
        }
    }

    private Object readBean(Element node, ResolvableType type) throws IOException, ReflectiveOperationException {
        Object bean = type.toClass().getConstructor().newInstance();
        // Banner page and folder assignments can refer back to their enclosing banner.
        boolean hasBackReferences = bean instanceof BannerBean;
        if (hasBackReferences) remember(node, type, bean);
        for (Element property : children(node)) readProperty(property, bean);
        if (!hasBackReferences) remember(node, type, bean);
        return bean;
    }

    private void readProperty(Element node, Object bean) throws IOException, ReflectiveOperationException {
        if (node.hasAttribute("method")) {
            // XMLEncoder can name a boolean getter when it reuses its value by ID.
            element(node, "void", "id", "method");
            require(!node.getAttribute("id").isEmpty() && children(node).isEmpty());
            String methodName = node.getAttribute("method");
            require(methodName.startsWith("is") && methodName.length() > 2);
            String propertyName = Introspector.decapitalize(methodName.substring(2));
            var getter = ExportXmlBeans.property(bean.getClass(), propertyName).getReadMethod();
            require(getter != null && getter.getReturnType() == boolean.class && getter.getName().equals(methodName));
            remember(node, ResolvableType.forClass(boolean.class), getter.invoke(bean));
            return;
        }
        element(node, "void", "property", "id");
        PropertyDescriptor property = ExportXmlBeans.property(bean.getClass(), node.getAttribute("property"));
        ResolvableType type = ResolvableType.forMethodParameter(property.getWriteMethod(), 0);
        List<Element> values = children(node);
        Object value;
        if (values.size() == 1 && !"void".equals(values.get(0).getTagName())) {
            require(!node.hasAttribute("id"));
            value = readValue(values.get(0), type);
        } else if (values.isEmpty() && node.hasAttribute("id") && property.getReadMethod() != null) {
            remember(node, type, property.getReadMethod().invoke(bean));
            return;
        } else {
            // XMLEncoder also populates a default collection via its getter. Build it locally:
            // some WebJET getters retrieve live objects from the database.
            Class<?> expected = type.toClass();
            if (Map.class.isAssignableFrom(expected)) value = readMap(values, type);
            else if (Collection.class.isAssignableFrom(expected)) value = readList(values, type);
            else if (expected.isArray() && values.isEmpty()) value = readArray(values, expected, 0);
            else {
                require(ExportXmlBeans.find(expected.getName()) == expected);
                value = expected.getConstructor().newInstance();
                for (Element child : values) readProperty(child, value);
            }
            remember(node, type, value);
        }
        property.getWriteMethod().invoke(bean, value);
    }

    private List<Object> readList(List<Element> entries, ResolvableType type) throws IOException, ReflectiveOperationException {
        ResolvableType itemType = type.as(Collection.class).getGeneric(0);
        require(itemType.resolve() != null && itemType.toClass() != Object.class);
        List<Object> list = new ArrayList<>(entries.size());
        for (Element entry : entries) {
            operation(entry, "add");
            list.add(readValue(onlyChild(entry), itemType));
        }
        return list;
    }

    private Map<Object, Object> readMap(List<Element> entries, ResolvableType type) throws IOException, ReflectiveOperationException {
        ResolvableType keyType = type.getGeneric(0);
        ResolvableType valueType = type.getGeneric(1);
        require(keyType.toClass() == String.class || keyType.toClass() == Integer.class);
        require(valueType.resolve() != null && valueType.toClass() != Object.class);
        Map<Object, Object> map = new HashMap<>();
        for (Element entry : entries) {
            operation(entry, "put");
            List<Element> pair = children(entry);
            require(pair.size() == 2);
            map.put(readValue(pair.get(0), keyType), readValue(pair.get(1), valueType));
        }
        return map;
    }

    private Object readArray(List<Element> entries, Class<?> type, int length) throws IOException, ReflectiveOperationException {
        require(length >= 0 && length <= remainingArraySlots);
        remainingArraySlots -= length;
        Object array = Array.newInstance(type.getComponentType(), length);
        ResolvableType itemType = ResolvableType.forClass(type.getComponentType());
        for (Element entry : entries) {
            element(entry, "void", "index");
            int index = Integer.parseInt(entry.getAttribute("index"));
            require(index >= 0 && index < length);
            Array.set(array, index, readValue(onlyChild(entry), itemType));
        }
        return array;
    }

    /** XMLEncoder writes public Dimension fields using this specific getField/set spelling. */
    private Dimension readDimension(Element node, List<Element> fields) throws IOException, ReflectiveOperationException {
        Dimension size = new Dimension();
        for (Element field : fields) {
            element(field, "void", "class", "method");
            require("java.awt.Dimension".equals(field.getAttribute("class")) && "getField".equals(field.getAttribute("method")));
            List<Element> args = children(field);
            require(args.size() == 2);
            String fieldName = (String) readValue(args.get(0), ResolvableType.forClass(String.class));
            require(fieldName != null);
            operation(args.get(1), "set");
            List<Element> assignment = children(args.get(1));
            require(assignment.size() == 2);
            Element target = assignment.get(0);
            element(target, "object", "idref");
            require(node.hasAttribute("id") && node.getAttribute("id").equals(target.getAttribute("idref")) && children(target).isEmpty());
            int pixels = (Integer) readValue(assignment.get(1), ResolvableType.forClass(int.class));
            switch (fieldName) {
                case "width" -> size.width = pixels;
                case "height" -> size.height = pixels;
                default -> throw invalid();
            }
        }
        return size;
    }

    private static Object scalar(Element node) throws IOException {
        String tag = node.getTagName();
        if (tag.equals("char")) return character(node);
        element(node, tag, "id");
        StringBuilder text = new StringBuilder();
        for (Node part = node.getFirstChild(); part != null; part = part.getNextSibling()) {
            if (part.getNodeType() == Node.TEXT_NODE || part.getNodeType() == Node.CDATA_SECTION_NODE) text.append(part.getNodeValue());
            else if (tag.equals("string") && part instanceof Element child) text.append(character(child));
            else throw invalid();
        }
        String literal = text.toString();
        return switch (tag) {
            case "string" -> literal;
            case "boolean" -> {
                require(literal.equals("true") || literal.equals("false"));
                yield Boolean.valueOf(literal);
            }
            case "byte" -> Byte.valueOf(literal);
            case "short" -> Short.valueOf(literal);
            case "int" -> Integer.valueOf(literal);
            case "long" -> Long.valueOf(literal);
            case "float" -> Float.valueOf(literal);
            case "double" -> Double.valueOf(literal);
            default -> throw invalid();
        };
    }

    private static char character(Element node) throws IOException {
        element(node, "char", "code");
        if (node.hasAttribute("code")) {
            require(!node.hasChildNodes());
            int code = Integer.decode(node.getAttribute("code"));
            require(code >= Character.MIN_VALUE && code <= Character.MAX_VALUE);
            return (char) code;
        }
        Node text = node.getFirstChild();
        require(text != null && text.getNodeType() == Node.TEXT_NODE && text.getNextSibling() == null && text.getNodeValue().length() == 1);
        return text.getNodeValue().charAt(0);
    }

    private void remember(Element node, ResolvableType type, Object value) throws IOException {
        if (node.hasAttribute("id")) {
            String id = node.getAttribute("id");
            require(!id.isEmpty() && references.putIfAbsent(id, new Reference(type, value)) == null);
        }
    }

    private static void operation(Element node, String name) throws IOException {
        element(node, "void", "method");
        require(name.equals(node.getAttribute("method")));
    }

    private static void element(Element node, String tag, String... attributes) throws IOException {
        require(tag.equals(node.getTagName()));
        List<String> allowed = List.of(attributes);
        for (int i = 0; i < node.getAttributes().getLength(); i++) {
            require(allowed.contains(node.getAttributes().item(i).getNodeName()));
        }
    }

    private static List<Element> children(Element parent) throws IOException {
        List<Element> result = new ArrayList<>();
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) result.add(element);
            else require(child.getNodeType() == Node.TEXT_NODE && child.getNodeValue().isBlank());
        }
        return result;
    }

    private static Element onlyChild(Element parent) throws IOException {
        List<Element> children = children(parent);
        require(children.size() == 1);
        return children.get(0);
    }

    private static IOException invalid() {
        return new IOException("Unsupported WebJET export XML");
    }

    private static void require(boolean valid) throws IOException {
        if (!valid) throw invalid();
    }
}
