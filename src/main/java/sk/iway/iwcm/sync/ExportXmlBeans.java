package sk.iway.iwcm.sync;

import java.awt.Dimension;
import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.beans.Transient;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.util.ClassUtils;

import sk.iway.iwcm.components.banner.BannerEditorFields;
import sk.iway.iwcm.components.banner.model.BannerBean;
import sk.iway.iwcm.components.banner.model.BannerWebDocBean;
import sk.iway.iwcm.components.banner.model.BannerWebGroupBean;
import sk.iway.iwcm.components.file_archiv.FileArchivatorBean;
import sk.iway.iwcm.components.monitoring.jpa.ExecutionEntry;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupEditorField;
import sk.iway.iwcm.doc.PerexGroupBean;
import sk.iway.iwcm.doc.TemplateDetailEditorFields;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.editor.DocNoteBean;
import sk.iway.iwcm.editor.rest.GroupSchedulerDto;
import sk.iway.iwcm.gallery.GalleryBean;
import sk.iway.iwcm.gallery.GalleryDimension;
import sk.iway.iwcm.inquiry.AnswerForm;
import sk.iway.iwcm.inquiry.InquiryBean;
import sk.iway.iwcm.sync.export.Content;
import sk.iway.iwcm.system.ConfDetails;
import sk.iway.iwcm.system.UpdateDBBean;
import sk.iway.iwcm.update.VersionBean;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.spirit.model.Media;
import sk.iway.spirit.model.MediaGroupBean;

/** The WebJET data beans and properties supported by the legacy XML export format. */
final class ExportXmlBeans {
    private static final Map<String, Class<?>> TYPES = new HashMap<>();
    private static final Map<Class<?>, Map<String, PropertyDescriptor>> PROPERTIES = new HashMap<>();

    static {
        for (Class<?> type : List.of(
                DocDetails.class, GroupDetails.class, TemplateDetails.class, PerexGroupBean.class,
                UserGroupDetails.class, DocNoteBean.class, Media.class, MediaGroupBean.class,
                GalleryBean.class, GalleryDimension.class, InquiryBean.class, AnswerForm.class,
                BannerBean.class, FileArchivatorBean.class, ConfDetails.class, TemplateDetailEditorFields.class,
                DocEditorFields.class, GroupEditorField.class, BannerEditorFields.class, BannerWebDocBean.class,
                BannerWebGroupBean.class, ExecutionEntry.class, Content.class, Content.File.class,
                Content.GalleryInfo.class, VersionBean.class, UpdateDBBean.class)) {
            TYPES.put(type.getName(), type);
        }
        for (Class<?> type : TYPES.values()) PROPERTIES.put(type, propertiesFor(type));

        TYPES.put("sk.iway.updater.VersionBean", VersionBean.class);
        TYPES.put("sk.iway.iwcm.system.monitoring.ExecutionEntry", ExecutionEntry.class);
    }

    private ExportXmlBeans() {}

    static Class<?> find(String className) {
        return TYPES.get(className);
    }

    static PropertyDescriptor property(Class<?> beanType, String propertyName) throws IOException {
        PropertyDescriptor property = PROPERTIES.getOrDefault(beanType, Map.of()).get(propertyName);
        if (property == null) throw new IOException("Unsupported XML property on " + beanType.getSimpleName());
        return property;
    }

    /** Discover paired JavaBeans accessors once, including inherited properties. */
    static Map<String, PropertyDescriptor> propertiesFor(Class<?> type) {
        try {
            var beanInfo = Introspector.getBeanInfo(type, Object.class, Introspector.IGNORE_ALL_BEANINFO);
            Map<String, PropertyDescriptor> properties = new HashMap<>();
            for (PropertyDescriptor property : beanInfo.getPropertyDescriptors()) {
                Method read = property.getReadMethod();
                Method write = property.getWriteMethod();
                if (read == null || write == null || Modifier.isStatic(write.getModifiers()) || ignored(write)) continue;
                if (!isDataType(write.getGenericParameterTypes()[0])) continue;

                String name = property.getName();
                if (type == GroupDetails.class && "defaultDocId".equals(name)) {
                    // The normal setter can consult DocDB and rewrite the archived navbar.
                    write = GroupDetails.class.getMethod("setDefaultDocIdNoNavbar", int.class);
                    if (ignored(write)) continue;
                }
                if (!canReadDefault(read.getReturnType()) || ignored(read)) read = null;
                properties.put(name, new PropertyDescriptor(name, read, write));
            }
            return Map.copyOf(properties);
        } catch (IntrospectionException | NoSuchMethodException e) {
            throw new IllegalStateException("Cannot inspect XML properties of " + type.getName(), e);
        }
    }

    private static boolean ignored(Method method) {
        Transient transientProperty = AnnotationUtils.findAnnotation(method, Transient.class);
        return (transientProperty != null && transientProperty.value())
                || AnnotationUtils.findAnnotation(method, XmlImportIgnore.class) != null;
    }

    /** Legacy id references read numeric, boolean, character or simple array defaults. */
    private static boolean canReadDefault(Class<?> type) {
        if (type.isArray()) {
            Class<?> component = type.getComponentType();
            return component == String.class || ClassUtils.isPrimitiveOrWrapper(component);
        }
        return ClassUtils.isPrimitiveOrWrapper(type);
    }

    /** Property types supported by the legacy XML reader. */
    private static boolean isDataType(Type type) {
        if (type instanceof Class<?> c) {
            if (c == Void.class) return false;
            if (c.isArray()) return isDataType(c.getComponentType());
            return ClassUtils.isPrimitiveOrWrapper(c) || c == String.class || c == Date.class
                    || c == Timestamp.class || c == Dimension.class || find(c.getName()) == c;
        }
        if (type instanceof ParameterizedType collection) {
            Type raw = collection.getRawType();
            Type[] args = collection.getActualTypeArguments();
            // Old folder exports include empty scheduler lists. Their entries are not export beans.
            if (raw == List.class && args[0] == GroupSchedulerDto.class) return true;
            if (raw == List.class || raw == Collection.class || raw == ArrayList.class) return isDataType(args[0]);
            if (raw == Map.class || raw == HashMap.class) {
                return (args[0] == String.class || args[0] == Integer.class) && isDataType(args[1]);
            }
        }
        return false;
    }
}
